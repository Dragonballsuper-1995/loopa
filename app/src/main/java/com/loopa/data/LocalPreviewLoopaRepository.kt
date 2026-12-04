package com.loopa.data

import com.loopa.model.AiSearchMatch
import com.loopa.model.ArtworkKey
import com.loopa.model.CastMember
import com.loopa.model.CustomCollection
import com.loopa.model.Episode
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.Season
import com.loopa.model.SyncQueueState
import com.loopa.model.ThemePreferences
import com.loopa.model.WatchStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Interactive local frontend preview implementation of Loopa's backend gateways.
 * Powers every screen, episode log, AI vibe query, custom collections, and LWW offline queue
 * transition out of the box while remaining 100% swappable with Supabase + Cloudflare Worker.
 */
class LocalPreviewLoopaRepository :
    MediaCatalogGateway,
    WatchlistSyncRepository,
    AiDiscoveryGateway {

    private val _catalog = MutableStateFlow(seedCuratedCatalog())
    override val catalog: StateFlow<List<MediaItem>> = _catalog.asStateFlow()

    private val _syncState = MutableStateFlow(SyncQueueState())
    override val syncState: StateFlow<SyncQueueState> = _syncState.asStateFlow()

    private val _customCollections = MutableStateFlow(ThemePreferencesStore.defaultStarterCollections())
    override val customCollections: StateFlow<List<CustomCollection>> = _customCollections.asStateFlow()

    private val _authEmail = MutableStateFlow<String?>(null)
    override val authEmail: StateFlow<String?> = _authEmail.asStateFlow()

    override fun getById(id: String): MediaItem? = _catalog.value.firstOrNull { it.id == id }

    override fun searchFast(query: String, typeFilter: MediaType?): List<MediaItem> {
        val q = query.trim().lowercase()
        return _catalog.value.filter { item ->
            val typeOk = typeFilter == null || item.mediaType == typeFilter
            val queryOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.creator.lowercase().contains(q) ||
                item.genres.any { it.lowercase().contains(q) } ||
                item.releaseYear.toString().contains(q)
            typeOk && queryOk
        }
    }

    override suspend fun searchFastLive(query: String, typeFilter: MediaType?): List<MediaItem> {
        if (query.isBlank()) return emptyList()
        return searchFast(query, typeFilter)
    }

    override suspend fun fetchMediaDetails(media: MediaItem): MediaItem {
        return getById(media.id) ?: media
    }

    override suspend fun semanticVibeSearch(prompt: String, typeFilter: MediaType?): List<AiSearchMatch> {
        delay(650) // Showcase expressive morphing polygon loader smoothly
        val tokens = prompt.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }

        val candidates = _catalog.value.filter { typeFilter == null || it.mediaType == typeFilter }
        if (tokens.isEmpty()) {
            return candidates.sortedByDescending { it.aiMatchPercent }.map {
                AiSearchMatch(it, it.aiMatchPercent, it.aiReasoning)
            }
        }

        val scored = candidates.map { item ->
            val corpus = buildString {
                append(item.title).append(' ')
                append(item.synopsis).append(' ')
                append(item.aiReasoning).append(' ')
                append(item.genres.joinToString(" ")).append(' ')
                append(item.vibeTags.joinToString(" "))
            }.lowercase()

            val hits = tokens.count { token -> corpus.contains(token) }
            val boost = (hits * 11).coerceAtMost(24)
            val computedScore = (74 + boost + (item.aiMatchPercent % 7)).coerceIn(72, 99)
            val reason = if (hits > 0) {
                "Strong resonance with \"$prompt\" — ${item.aiReasoning}"
            } else {
                item.aiReasoning
            }
            Triple(hits, computedScore, AiSearchMatch(item, computedScore, reason))
        }

        val matching = scored.filter { it.first > 0 }.sortedByDescending { it.second }.map { it.third }
        return if (matching.isNotEmpty()) matching
        else scored.sortedByDescending { it.second }.take(4).map { it.third }
    }

    override suspend fun getPersonalizedRecommendations(
        history: List<MediaItem>,
        likedTitles: List<String>,
        dislikedTitles: List<String>,
    ): List<MediaItem> {
        val dislikedSet = dislikedTitles.map { it.lowercase() }.toSet()
        return _catalog.value
            .filter { it.title.lowercase() !in dislikedSet }
            .sortedByDescending {
                val likedBoost = if (likedTitles.any { l -> l.equals(it.title, ignoreCase = true) }) 10 else 0
                val unstartedBoost = if (it.watchStatus == WatchStatus.NONE || it.watchStatus == WatchStatus.PLAN_TO_WATCH) 5 else 0
                it.aiMatchPercent + likedBoost + unstartedBoost
            }
            .take(4)
    }

    override fun suggestedVibePrompts(): List<String> = listOf(
        "Dystopian neon city with synthwave rain",
        "Whimsical floating skies & bittersweet journey",
        "Mind-bending sci-fi mystery thriller",
        "Grand terracotta desert epic with haunting score",
        "Midnight cyberpunk noir detective series",
    )

    override suspend fun updateWatchStatus(mediaId: String, status: WatchStatus) {
        val now = System.currentTimeMillis()
        _catalog.update { list ->
            list.map { item ->
                if (item.id != mediaId) item
                else {
                    val updatedSeasons = if (status == WatchStatus.COMPLETED) {
                        item.seasons.map { s ->
                            s.copy(episodes = s.episodes.map { it.copy(watched = true, watchedAtMillis = it.watchedAtMillis ?: now) })
                        }
                    } else item.seasons
                    item.copy(
                        watchStatus = status,
                        seasons = updatedSeasons,
                        watchedDateMillis = if (status == WatchStatus.COMPLETED) item.watchedDateMillis ?: now else item.watchedDateMillis,
                        updatedAtMillis = now,
                    )
                }
            }
        }
        recordMutation()
    }

    override suspend fun incrementEpisode(mediaId: String): Pair<Int, String>? {
        val now = System.currentTimeMillis()
        var loggedResult: Pair<Int, String>? = null
        _catalog.update { list ->
            list.map { item ->
                if (item.id != mediaId) return@map item
                if (item.mediaType == MediaType.MOVIE) {
                    loggedResult = 1 to item.title
                    return@map item.copy(
                        watchStatus = WatchStatus.COMPLETED,
                        watchedDateMillis = item.watchedDateMillis ?: now,
                        updatedAtMillis = now,
                    )
                }
                var incremented = false
                val newSeasons = item.seasons.map { season ->
                    season.copy(
                        episodes = season.episodes.map { ep ->
                            if (!incremented && !ep.watched) {
                                incremented = true
                                loggedResult = ep.episodeNumber to item.title
                                ep.copy(watched = true, watchedAtMillis = now)
                            } else ep
                        }
                    )
                }
                val allWatched = newSeasons.isNotEmpty() && newSeasons.all { s -> s.episodes.all { it.watched } }
                val nextStatus = when {
                    allWatched -> WatchStatus.COMPLETED
                    item.watchStatus == WatchStatus.NONE || item.watchStatus == WatchStatus.PLAN_TO_WATCH -> WatchStatus.WATCHING
                    else -> item.watchStatus
                }
                item.copy(
                    seasons = newSeasons,
                    watchStatus = nextStatus,
                    watchedDateMillis = if (allWatched) item.watchedDateMillis ?: now else item.watchedDateMillis,
                    updatedAtMillis = now,
                )
            }
        }
        if (loggedResult != null) recordMutation()
        return loggedResult
    }

    override suspend fun decrementEpisode(mediaId: String): Pair<Int, String>? {
        val now = System.currentTimeMillis()
        var rewoundResult: Pair<Int, String>? = null
        _catalog.update { list ->
            list.map { item ->
                if (item.id != mediaId) return@map item
                if (item.mediaType == MediaType.MOVIE) {
                    rewoundResult = 0 to item.title
                    return@map item.copy(watchStatus = WatchStatus.WATCHING, updatedAtMillis = now)
                }
                var decremented = false
                val reversedSeasons = item.seasons.reversed().map { season ->
                    season.copy(
                        episodes = season.episodes.reversed().map { ep ->
                            if (!decremented && ep.watched) {
                                decremented = true
                                rewoundResult = ep.episodeNumber to item.title
                                ep.copy(watched = false, watchedAtMillis = null)
                            } else ep
                        }.reversed()
                    )
                }.reversed()
                val nextStatus = if (item.watchStatus == WatchStatus.COMPLETED && decremented) {
                    WatchStatus.WATCHING
                } else item.watchStatus
                item.copy(seasons = reversedSeasons, watchStatus = nextStatus, updatedAtMillis = now)
            }
        }
        if (rewoundResult != null) recordMutation()
        return rewoundResult
    }

    override suspend fun toggleEpisodeWatched(mediaId: String, seasonNumber: Int, episodeNumber: Int) {
        val now = System.currentTimeMillis()
        _catalog.update { list ->
            list.map { item ->
                if (item.id != mediaId) return@map item
                val newSeasons = item.seasons.map { season ->
                    if (season.seasonNumber != seasonNumber) season
                    else season.copy(
                        episodes = season.episodes.map { ep ->
                            if (ep.episodeNumber != episodeNumber) ep
                            else ep.copy(
                                watched = !ep.watched,
                                watchedAtMillis = if (!ep.watched) now else null,
                            )
                        }
                    )
                }
                val watchedAny = newSeasons.any { s -> s.episodes.any { it.watched } }
                val allWatched = newSeasons.isNotEmpty() && newSeasons.all { s -> s.episodes.all { it.watched } }
                val status = when {
                    allWatched -> WatchStatus.COMPLETED
                    watchedAny && item.watchStatus == WatchStatus.NONE -> WatchStatus.WATCHING
                    watchedAny && item.watchStatus == WatchStatus.PLAN_TO_WATCH -> WatchStatus.WATCHING
                    else -> item.watchStatus
                }
                item.copy(
                    seasons = newSeasons,
                    watchStatus = status,
                    watchedDateMillis = if (allWatched) item.watchedDateMillis ?: now else item.watchedDateMillis,
                    updatedAtMillis = now,
                )
            }
        }
        recordMutation()
    }

    override suspend fun markSeasonWatched(mediaId: String, seasonNumber: Int) {
        val now = System.currentTimeMillis()
        _catalog.update { list ->
            list.map { item ->
                if (item.id != mediaId) return@map item
                val newSeasons = item.seasons.map { season ->
                    if (season.seasonNumber != seasonNumber) season
                    else season.copy(episodes = season.episodes.map { it.copy(watched = true, watchedAtMillis = it.watchedAtMillis ?: now) })
                }
                val allWatched = newSeasons.isNotEmpty() && newSeasons.all { s -> s.episodes.all { it.watched } }
                item.copy(
                    seasons = newSeasons,
                    watchStatus = if (allWatched) WatchStatus.COMPLETED else WatchStatus.WATCHING,
                    watchedDateMillis = if (allWatched) item.watchedDateMillis ?: now else item.watchedDateMillis,
                    updatedAtMillis = now,
                )
            }
        }
        recordMutation()
    }

    override suspend fun updateUserRating(mediaId: String, rating: Int?) {
        val now = System.currentTimeMillis()
        _catalog.update { list ->
            list.map { if (it.id == mediaId) it.copy(userRating = rating, updatedAtMillis = now) else it }
        }
        recordMutation()
    }

    override suspend fun updatePersonalNotes(mediaId: String, notes: String) {
        val now = System.currentTimeMillis()
        _catalog.update { list ->
            list.map { if (it.id == mediaId) it.copy(personalNotes = notes, updatedAtMillis = now) else it }
        }
        recordMutation()
    }

    override suspend fun updateWatchedDate(mediaId: String, watchedDateMillis: Long?) {
        val now = System.currentTimeMillis()
        _catalog.update { list ->
            list.map { if (it.id == mediaId) it.copy(watchedDateMillis = watchedDateMillis, updatedAtMillis = now) else it }
        }
        recordMutation()
    }

    override suspend fun addCustomMedia(
        title: String,
        mediaType: MediaType,
        year: Int,
        totalEpisodes: Int,
        status: WatchStatus,
    ): MediaItem {
        val now = System.currentTimeMillis()
        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        val epCount = if (mediaType == MediaType.MOVIE) 0 else totalEpisodes.coerceIn(1, 24)
        val seasons = if (epCount == 0) emptyList() else listOf(
            Season(
                seasonNumber = 1,
                episodes = (1..epCount).map { num ->
                    Episode(
                        id = "${id}_s1e$num",
                        seasonNumber = 1,
                        episodeNumber = num,
                        title = "Episode $num",
                        runtimeMinutes = if (mediaType == MediaType.ANIME) 24 else 48,
                        synopsis = "Tracked episode ready for live backend sync.",
                        watched = status == WatchStatus.COMPLETED,
                        watchedAtMillis = if (status == WatchStatus.COMPLETED) now else null,
                    )
                }
            )
        )
        val artwork = when (mediaType) {
            MediaType.ANIME -> ArtworkKey.POSTER_ANIME
            MediaType.TV -> ArtworkKey.POSTER_THRILLER
            MediaType.MOVIE -> ArtworkKey.POSTER_ODYSSEY
        }
        val item = MediaItem(
            id = id,
            title = title.trim(),
            mediaType = mediaType,
            releaseYear = year,
            creator = "Custom Entry",
            genres = listOf(mediaType.name.lowercase().replaceFirstChar { it.uppercase() }, "Personal"),
            synopsis = "Logged manually in Loopa. Ready for automatic TMDB & Jikan metadata enrichment upon sync.",
            runtimeMinutes = if (mediaType == MediaType.MOVIE) 124 else if (mediaType == MediaType.ANIME) 24 else 48,
            communityScore = 8.5,
            watchStatus = status,
            seasons = seasons,
            artworkKey = artwork,
            aiMatchPercent = 91,
            aiReasoning = "Hand-picked directly by you.",
            vibeTags = listOf("Curated", "Personal Log"),
            watchedDateMillis = if (status == WatchStatus.COMPLETED) now else null,
            totalSeasons = seasons.size,
        )
        _catalog.update { listOf(item) + it }
        recordMutation()
        return item
    }

    override suspend fun addExternalMediaToLibrary(
        media: MediaItem,
        status: WatchStatus,
        collectionId: String?,
    ): MediaItem {
        val now = System.currentTimeMillis()
        val updatedSeasons = if (status == WatchStatus.COMPLETED && media.seasons.isNotEmpty()) {
            media.seasons.map { s ->
                s.copy(episodes = s.episodes.map { it.copy(watched = true, watchedAtMillis = it.watchedAtMillis ?: now) })
            }
        } else {
            media.seasons
        }
        val persisted = media.copy(
            watchStatus = status,
            seasons = updatedSeasons,
            watchedDateMillis = if (status == WatchStatus.COMPLETED) media.watchedDateMillis ?: now else media.watchedDateMillis,
            updatedAtMillis = now,
        )
        _catalog.update { list -> listOf(persisted) + list.filterNot { it.id == persisted.id } }
        if (collectionId != null) {
            _customCollections.update { cols ->
                cols.map { c ->
                    if (c.id == collectionId && persisted.id !in c.mediaIds) {
                        c.copy(mediaIds = c.mediaIds + persisted.id, updatedAtMillis = now)
                    } else c
                }
            }
        }
        recordMutation()
        return persisted
    }

    override suspend fun removeMediaFromLibrary(mediaId: String) {
        val now = System.currentTimeMillis()
        _catalog.update { list -> list.filterNot { it.id == mediaId } }
        _customCollections.update { cols ->
            cols.map { col ->
                if (mediaId in col.mediaIds) {
                    col.copy(mediaIds = col.mediaIds - mediaId, updatedAtMillis = now)
                } else col
            }
        }
        recordMutation()
    }

    override suspend fun mergeImportedItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        _catalog.update { current ->
            val existingTitles = current.map { it.title.lowercase() }.toSet()
            val fresh = items.filter { it.title.lowercase() !in existingTitles }
            fresh + current
        }
        recordMutation(count = items.size)
    }

    override suspend fun createCollection(name: String, emoji: String, accentIndex: Int): CustomCollection {
        val cleanName = name.trim().ifEmpty { "Untitled Collection" }
        val collection = CustomCollection(
            id = "col_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            emoji = emoji.trim().ifEmpty { "clapper" },
            accentIndex = accentIndex,
            mediaIds = emptyList(),
            updatedAtMillis = System.currentTimeMillis(),
        )
        _customCollections.update { listOf(collection) + it }
        recordMutation()
        return collection
    }

    override suspend fun toggleMediaInCollection(collectionId: String, mediaId: String) {
        val now = System.currentTimeMillis()
        _customCollections.update { cols ->
            cols.map { col ->
                if (col.id != collectionId) col
                else {
                    val nextIds = if (mediaId in col.mediaIds) col.mediaIds - mediaId else col.mediaIds + mediaId
                    col.copy(mediaIds = nextIds, updatedAtMillis = now)
                }
            }
        }
        recordMutation()
    }

    override suspend fun deleteCollection(collectionId: String) {
        _customCollections.update { cols -> cols.filterNot { it.id == collectionId } }
        recordMutation()
    }

    override suspend fun setOfflineSimulation(offline: Boolean) {
        _syncState.update { it.copy(isOfflineSimulated = offline) }
    }

    override suspend fun flushPendingOperations(): Int {
        val pending = _syncState.value.pendingOperationsCount
        _syncState.update { it.copy(isSyncing = true) }
        delay(250)
        _syncState.update {
            it.copy(
                isSyncing = false,
                pendingOperationsCount = 0,
                isOfflineSimulated = false,
                lastSyncedAtMillis = System.currentTimeMillis(),
            )
        }
        return pending
    }

    override suspend fun signIn(email: String, password: String): Result<String?> {
        val trimmed = email.trim()
        return if (trimmed.isNotEmpty() && password.isNotEmpty()) {
            _authEmail.value = trimmed
            Result.success(trimmed)
        } else {
            Result.failure(IllegalArgumentException("Email and password are required."))
        }
    }

    override suspend fun signUp(email: String, password: String): Result<String?> {
        val trimmed = email.trim()
        return if (trimmed.isNotEmpty() && password.length >= 6) {
            _authEmail.value = trimmed
            Result.success(trimmed)
        } else {
            Result.failure(IllegalArgumentException("Enter a valid email and 6+ char password."))
        }
    }

    override suspend fun signOut() {
        _authEmail.value = null
    }

    override suspend fun syncNow(): Result<Int> {
        val flushed = flushPendingOperations()
        return Result.success(flushed)
    }

    override suspend fun syncUserPreferences(preferences: ThemePreferences) {
        // Preview repository keeps preferences local only
    }

    private fun recordMutation(count: Int = 1) {
        _syncState.update { state ->
            if (state.isOfflineSimulated) {
                state.copy(pendingOperationsCount = state.pendingOperationsCount + count)
            } else {
                state.copy(lastSyncedAtMillis = System.currentTimeMillis())
            }
        }
    }

    companion object {
        fun seedCuratedCatalog(): List<MediaItem> = listOf(
            MediaItem(
                id = "mov_blade_runner_2049",
                title = "Blade Runner 2049",
                mediaType = MediaType.MOVIE,
                releaseYear = 2017,
                creator = "Denis Villeneuve",
                genres = listOf("Sci-Fi", "Neo-Noir", "Thriller"),
                synopsis = "Young Blade Runner K's discovery of a long-buried secret leads him to track down former Blade Runner Rick Deckard across a rain-drenched, neon-lit dystopian wasteland.",
                runtimeMinutes = 164,
                communityScore = 8.7,
                userRating = 10,
                watchStatus = WatchStatus.WATCHING,
                personalNotes = "Roger Deakins cinematography + Hans Zimmer synthwave score is unmatched.",
                artworkKey = ArtworkKey.HERO_SYNTHWAVE,
                aiMatchPercent = 98,
                aiReasoning = "Dystopian neon rain, contemplative sci-fi mystery, and thunderous analog synthwave soundscapes.",
                vibeTags = listOf("Synthwave", "Rainy Neon", "Dystopian", "Atmospheric", "Sci-Fi Noir"),
                accentTintIndex = 0,
                cast = listOf(
                    CastMember("Ryan Gosling", "Officer K"),
                    CastMember("Harrison Ford", "Rick Deckard"),
                    CastMember("Ana de Armas", "Joi"),
                    CastMember("Jared Leto", "Niander Wallace"),
                ),
            ),
            MediaItem(
                id = "ani_frieren",
                title = "Frieren: Beyond Journey's End",
                mediaType = MediaType.ANIME,
                releaseYear = 2023,
                creator = "Madhouse · Keiichiro Saito",
                genres = listOf("Fantasy", "Adventure", "Drama"),
                synopsis = "After a ten-year quest to defeat the Demon King, elven mage Frieren begins an introspective new journey across floating skies and quiet towns to understand human mortality.",
                runtimeMinutes = 24,
                communityScore = 9.4,
                userRating = 10,
                watchStatus = WatchStatus.WATCHING,
                seasons = listOf(
                    Season(
                        seasonNumber = 1,
                        episodes = listOf(
                            Episode("fr_1", 1, 1, "The Journey's End", 24, "The Hero's Party returns triumphant, yet fifty years pass in a blink for Frieren.", true),
                            Episode("fr_2", 1, 2, "It Didn't Have to Be Magic", 24, "Heiter entrusts young apprentice Fern to Frieren before his farewell.", true),
                            Episode("fr_3", 1, 3, "Killing Magic", 24, "Zoltraak reawakens after eighty years, testing modern defensive magic.", true),
                            Episode("fr_4", 1, 4, "The Land Where Souls Rest", 24, "Frieren learns of Aureole in the far north where souls gather.", true),
                            Episode("fr_5", 1, 5, "Phantoms of the Dead", 24, "An eerie village mist conjures illusions of cherished memories.", true),
                            Episode("fr_6", 1, 6, "The Hero of the Village", 24, "Stark confronts a scarlet dragon blocking the mountain pass.", false),
                            Episode("fr_7", 1, 7, "Like a Fairy Tale", 24, "Granat's city prepares for peace talks with deceptive demon envoys.", false),
                            Episode("fr_8", 1, 8, "Frieren the Slayer", 24, "Aura the Guillotine reveals her scales of obedience.", false),
                        )
                    )
                ),
                personalNotes = "Evan Call's orchestral score gives me chills every single episode.",
                artworkKey = ArtworkKey.POSTER_ANIME,
                aiMatchPercent = 97,
                aiReasoning = "Bittersweet nostalgic fantasy with breathtaking painterly skies and gentle philosophical pacing.",
                vibeTags = listOf("Cozy Fantasy", "Bittersweet", "Floating Skies", "Orchestral", "Adventure"),
                accentTintIndex = 1,
            ),
            MediaItem(
                id = "tv_tokyo_vice",
                title = "Midnight Protocol: Shibuya",
                mediaType = MediaType.TV,
                releaseYear = 2024,
                creator = "Aoi Takahashi",
                genres = listOf("Crime", "Mystery", "Cyber-Noir"),
                synopsis = "Under Tokyo's elevated midnight train tracks, an investigative journalist and an off-the-books detective untangle a high-stakes syndicate laundering memories across neon backstreets.",
                runtimeMinutes = 52,
                communityScore = 8.9,
                userRating = 9,
                watchStatus = WatchStatus.WATCHING,
                seasons = listOf(
                    Season(
                        seasonNumber = 1,
                        episodes = listOf(
                            Episode("mp_s1e1", 1, 1, "Rain on Track Four", 54, "A cryptic encrypted cassette washes up near Yurakucho Station.", true),
                            Episode("mp_s1e2", 1, 2, "Amber Neon", 51, "The syndicate's quiet broker surfaces in a Golden Gai jazz bar.", true),
                            Episode("mp_s1e3", 1, 3, "Ghost Frequency", 49, "Intercepted subway relays point to an abandoned broadcast tower.", true),
                            Episode("mp_s1e4", 1, 4, "Zero Hour in Shibuya", 55, "A blackout forces an uneasy alliance across rival districts.", false),
                            Episode("mp_s1e5", 1, 5, "Paper Lanterns", 50, "A key witness disappears before the morning express.", false),
                            Episode("mp_s1e6", 1, 6, "Last Train South", 58, "Season finale showdown aboard the midnight Yamanote loop.", false),
                        )
                    ),
                    Season(
                        seasonNumber = 2,
                        episodes = listOf(
                            Episode("mp_s2e1", 2, 1, "Afterglow", 53, "Six months later, a new signal echoes across Yokohama harbor.", false),
                            Episode("mp_s2e2", 2, 2, "Glass Harbor", 52, "Old alliances fracture as the investigation goes global.", false),
                        )
                    )
                ),
                personalNotes = "Midnight rain atmosphere is pure cinema.",
                artworkKey = ArtworkKey.POSTER_THRILLER,
                aiMatchPercent = 96,
                aiReasoning = "Midnight Tokyo rain noir with razor-sharp detective intrigue and glowing cyan-coral palette.",
                vibeTags = listOf("Tokyo Noir", "Midnight Rain", "Detective", "Thriller", "Mystery"),
                accentTintIndex = 2,
            ),
            MediaItem(
                id = "mov_dune_part_two",
                title = "Dune: Part Two",
                mediaType = MediaType.MOVIE,
                releaseYear = 2024,
                creator = "Denis Villeneuve",
                genres = listOf("Sci-Fi", "Epic", "Adventure"),
                synopsis = "Paul Atreides unites with Chani and the Fremen across colossal terracotta desert dunes while walking a razor's edge between destiny, vengeance, and a foreseen galactic war.",
                runtimeMinutes = 166,
                communityScore = 9.0,
                userRating = 9,
                watchStatus = WatchStatus.COMPLETED,
                personalNotes = "IMAX sandworm ride sequence was unforgettable.",
                artworkKey = ArtworkKey.POSTER_ODYSSEY,
                aiMatchPercent = 95,
                aiReasoning = "Monumental terracotta desert sci-fi scale, monolithic visual design, and haunting percussion.",
                vibeTags = listOf("Desert Epic", "Monolith", "Grand Sci-Fi", "Haunting Score"),
                accentTintIndex = 3,
                watchedDateMillis = 1_710_000_000_000L,
            ),
            MediaItem(
                id = "tv_severance",
                title = "Severance",
                mediaType = MediaType.TV,
                releaseYear = 2022,
                creator = "Dan Erickson · Ben Stiller",
                genres = listOf("Sci-Fi", "Mystery", "Psychological"),
                synopsis = "Mark leads a team of office workers whose memories have been surgically divided between their work and personal lives—until an impossible anomaly cracks the pristine hallways.",
                runtimeMinutes = 47,
                communityScore = 9.1,
                userRating = 10,
                watchStatus = WatchStatus.COMPLETED,
                seasons = listOf(
                    Season(
                        seasonNumber = 1,
                        episodes = listOf(
                            Episode("sev_1", 1, 1, "Good News About Hell", 57, "Helly awakens on a conference table with zero memory of how she arrived.", true),
                            Episode("sev_2", 1, 2, "Half Loop", 55, "The Macrodata Refinement team welcomes Helly to Lumon.", true),
                            Episode("sev_3", 1, 3, "In Perpetuity", 56, "Mark takes the team to the eerie Perpetuity Wing.", true),
                            Episode("sev_4", 1, 4, "The You You Are", 46, "Irving discovers an intriguing book hidden in the office.", true),
                            Episode("sev_5", 1, 5, "Defiant Jazz", 49, "A surreal Music Dance Experience escalates tensions.", true),
                            Episode("sev_6", 1, 6, "The We We Are", 40, "The overtime contingency flips everything upside down.", true),
                        )
                    )
                ),
                artworkKey = ArtworkKey.POSTER_THRILLER,
                aiMatchPercent = 94,
                aiReasoning = "Mind-bending sci-fi mystery with razor-clean retro-futurist architecture and escalating suspense.",
                vibeTags = listOf("Mind-Bending", "Psychological", "Mystery", "Retro-Futurist"),
                accentTintIndex = 0,
                watchedDateMillis = 1_708_000_000_000L,
            ),
            MediaItem(
                id = "ani_laputa_skies",
                title = "Aether Drift: Skyward",
                mediaType = MediaType.ANIME,
                releaseYear = 2025,
                creator = "Studio Sora",
                genres = listOf("Anime", "Sci-Fi", "Adventure"),
                synopsis = "Aboard a crimson solar airship, a young cartographer charts mythic floating archipelagos before an eternal eclipse redraws the horizon.",
                runtimeMinutes = 25,
                communityScore = 8.8,
                watchStatus = WatchStatus.PLAN_TO_WATCH,
                seasons = listOf(
                    Season(
                        seasonNumber = 1,
                        episodes = listOf(
                            Episode("ae_1", 1, 1, "Compass of Clouds", 25, "The crimson keel lifts off from Horizon Dock.", false),
                            Episode("ae_2", 1, 2, "Emerald Cataract", 24, "Waterfalls pour into open starlight above the cloud sea.", false),
                            Episode("ae_3", 1, 3, "Crescent Harbor", 24, "Sky pirates offer an unexpected truce under a turquoise moon.", false),
                            Episode("ae_4", 1, 4, "Wind Chime Citadel", 25, "Ancient ruins hum with forgotten weather engines.", false),
                        )
                    )
                ),
                artworkKey = ArtworkKey.POSTER_ANIME,
                aiMatchPercent = 93,
                aiReasoning = "Lush hand-painted anime sky islands, airships, and soaring golden-hour wonder.",
                vibeTags = listOf("Floating Skies", "Airship", "Whimsical", "Adventure", "Golden Hour"),
                accentTintIndex = 1,
            ),
            MediaItem(
                id = "mov_monolith_horizon",
                title = "Arrival",
                mediaType = MediaType.MOVIE,
                releaseYear = 2016,
                creator = "Denis Villeneuve",
                genres = listOf("Sci-Fi", "Drama", "Mystery"),
                synopsis = "A linguist is recruited by global defense teams to decode the circular logograms of twelve obsidian vessels hovering silently above Earth.",
                runtimeMinutes = 116,
                communityScore = 8.6,
                userRating = 9,
                watchStatus = WatchStatus.PLAN_TO_WATCH,
                artworkKey = ArtworkKey.POSTER_ODYSSEY,
                aiMatchPercent = 96,
                aiReasoning = "Cerebral first-contact sci-fi with hypnotic minimalist geometry and emotional resonance.",
                vibeTags = listOf("Monolith", "Mind-Bending", "Linguistics", "Emotional Sci-Fi"),
                accentTintIndex = 2,
            ),
            MediaItem(
                id = "ani_cyberpunk_edgerunners",
                title = "Cyberpunk: Edgerunners",
                mediaType = MediaType.ANIME,
                releaseYear = 2022,
                creator = "Studio Trigger · Hiroyuki Imaishi",
                genres = listOf("Cyberpunk", "Action", "Sci-Fi"),
                synopsis = "In a neon-saturated dystopia obsessed with chrome augmentation, a street kid risks everything to become an outlaw mercenary known as an edgerunner.",
                runtimeMinutes = 24,
                communityScore = 8.9,
                userRating = 9,
                watchStatus = WatchStatus.COMPLETED,
                seasons = listOf(
                    Season(
                        seasonNumber = 1,
                        episodes = listOf(
                            Episode("ed_1", 1, 1, "Let You Down", 25, "Night City pushes David Martinez past the breaking point.", true),
                            Episode("ed_2", 1, 2, "Like A Boy", 24, "A military-grade Sandevistan changes David's fate overnight.", true),
                            Episode("ed_3", 1, 3, "Smooth Criminal", 24, "Lucy introduces David to Maine's crew.", true),
                            Episode("ed_4", 1, 4, "My Moon My Man", 25, "A rooftop dream of the moon shines over neon rain.", true),
                        )
                    )
                ),
                artworkKey = ArtworkKey.HERO_SYNTHWAVE,
                aiMatchPercent = 95,
                aiReasoning = "High-voltage neon dystopia, kinetic animation, and an unforgettable synth-pop soundtrack.",
                vibeTags = listOf("Synthwave", "Cyberpunk", "Dystopian", "Neon", "Kinetic"),
                accentTintIndex = 3,
                watchedDateMillis = 1_706_000_000_000L,
            ),
            MediaItem(
                id = "tv_dark",
                title = "Dark",
                mediaType = MediaType.TV,
                releaseYear = 2017,
                creator = "Baran bo Odar · Jantje Friese",
                genres = listOf("Mystery", "Sci-Fi", "Thriller"),
                synopsis = "A missing child sets four interconnected families in a rain-soaked German town on a frantic hunt for answers that unravels a three-generation temporal puzzle.",
                runtimeMinutes = 53,
                communityScore = 9.0,
                watchStatus = WatchStatus.ON_HOLD,
                seasons = listOf(
                    Season(
                        seasonNumber = 1,
                        episodes = listOf(
                            Episode("dk_1", 1, 1, "Secrets", 52, "A disappearance in Winden awakens echoes of 1986.", true),
                            Episode("dk_2", 1, 2, "Lies", 45, "The Winden caves hide a heavy iron door.", true),
                            Episode("dk_3", 1, 3, "Past and Present", 45, "Two timelines mirror one another down to the rain.", false),
                            Episode("dk_4", 1, 4, "Double Lives", 48, "Charlotte uncovers uncanny patterns in the forest.", false),
                        )
                    )
                ),
                artworkKey = ArtworkKey.POSTER_THRILLER,
                aiMatchPercent = 92,
                aiReasoning = "Labyrinthine time-loop thriller drenched in moody rain and haunting atmospheric synths.",
                vibeTags = listOf("Mind-Bending", "Time Loop", "Rainy", "Mystery", "Synth"),
                accentTintIndex = 0,
            ),
            MediaItem(
                id = "mov_interstellar",
                title = "Interstellar",
                mediaType = MediaType.MOVIE,
                releaseYear = 2014,
                creator = "Christopher Nolan",
                genres = listOf("Sci-Fi", "Adventure", "Drama"),
                synopsis = "A team of explorers journeys through a newly discovered wormhole near Saturn to secure humanity's survival among distant tidal worlds.",
                runtimeMinutes = 169,
                communityScore = 9.1,
                watchStatus = WatchStatus.NONE,
                artworkKey = ArtworkKey.POSTER_ODYSSEY,
                aiMatchPercent = 94,
                aiReasoning = "Cosmic wonder, pipe-organ emotional crescendos, and awe-inspiring astrophysics.",
                vibeTags = listOf("Cosmic", "Grand Sci-Fi", "Emotional", "Haunting Score"),
                accentTintIndex = 1,
            ),
        )
    }
}
