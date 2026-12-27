package com.loopa.data

import android.util.Log
import com.loopa.app.BuildConfig
import com.loopa.db.MediaItemDao
import com.loopa.db.WatchedEpisodeDao
import com.loopa.model.AiRecommendationParser
import com.loopa.model.AiSearchMatch
import com.loopa.model.ArtworkKey
import com.loopa.model.CastMember
import com.loopa.model.Episode
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.RecommendationHistoryItem
import com.loopa.model.RecommendationsRequest
import com.loopa.model.Season
import com.loopa.model.WatchStatus
import com.loopa.network.LoopaApiService
import com.loopa.network.NetworkModule
import com.loopa.network.TmdbApiService
import com.loopa.util.TmdbUrlHelper
import com.squareup.moshi.JsonDataException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Handles remote & offline media discovery: TMDB/AniList/Jikan/Kitsu fast search,
 * detail hydration (credits, runtimes, seasons & episodes), Gemini AI Vibe semantic search,
 * and personalized recommendations with offline fallback caching.
 */
internal class CatalogSearchRepository(
    private val mediaItemDao: MediaItemDao,
    private val watchedEpisodeDao: WatchedEpisodeDao,
    private val metadataStore: LoopaLocalMetadataStore,
    private val themeStore: ThemePreferencesStore,
    private val loopaApi: LoopaApiService,
    private val tmdbApi: TmdbApiService,
    private val enableBackgroundSync: Boolean,
    private val getCatalog: () -> List<MediaItem>,
    private val updateCatalogItem: (MediaItem) -> Unit,
    private val isOfflineSimulated: () -> Boolean,
) {

    fun searchFast(query: String, typeFilter: MediaType?): List<MediaItem> {
        val q = query.trim().lowercase()
        return getCatalog().filter { item ->
            val typeOk = typeFilter == null || item.mediaType == typeFilter
            val queryOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.creator.lowercase().contains(q) ||
                item.genres.any { it.lowercase().contains(q) } ||
                item.releaseYear.toString().contains(q)
            typeOk && queryOk
        }
    }

    suspend fun searchFastLive(query: String, typeFilter: MediaType? = null): List<MediaItem> =
        searchFastLiveWithStatus(query, typeFilter).first

    suspend fun searchFastLiveWithStatus(
        query: String,
        typeFilter: MediaType? = null,
    ): Pair<List<MediaItem>, String?> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList<MediaItem>() to null

        if (isOfflineSimulated() || (!enableBackgroundSync && loopaApi === NetworkModule.loopaApi)) {
            return@withContext searchFast(q, typeFilter) to null
        }

        try {
            val remoteResults = loopaApi.searchFast(q)
            val currentCatalog = getCatalog()
            val catalogById = currentCatalog.associateBy { it.id }
            val mapped = remoteResults.map { res ->
                val item = res.toMediaItem()
                val existing = catalogById[item.id]
                    ?: currentCatalog.firstOrNull {
                        it.mediaType == item.mediaType && it.title.equals(item.title, ignoreCase = true)
                    }
                if (existing != null) {
                    existing.copy(
                        remotePosterUrl = existing.remotePosterUrl ?: item.remotePosterUrl,
                        provider = existing.provider ?: item.provider,
                    )
                } else {
                    item
                }
            }.filter { typeFilter == null || it.mediaType == typeFilter }
            mapped to null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LOOPA_REPO_TAG, "Edge searchFast failed, falling back to local catalog: ${e.message}")
            val fallback = searchFast(q, typeFilter)
            val errMsg = if (fallback.isEmpty()) "Offline or search unavailable" else null
            fallback to errMsg
        }
    }

    suspend fun fetchMediaDetails(media: MediaItem): MediaItem = withContext(Dispatchers.IO) {
        val existing = getCatalog().firstOrNull { it.id == media.id }
        val base = existing ?: media
        if (isOfflineSimulated() || (!enableBackgroundSync && loopaApi === NetworkModule.loopaApi)) {
            return@withContext base
        }

        val numericId = base.id.substringAfterLast('_').toIntOrNull()
        if (numericId == null || numericId <= 0) return@withContext base

        val provider = inferProvider(base)
        val typeString = base.mediaType.name.lowercase()

        var hydrated = runCatchingLogged("hydrate media details $numericId") {
            loopaApi.getMediaDetails(id = numericId, type = typeString, provider = provider).toMediaItem(base)
        }.getOrDefault(base)

        // Enrich TMDB credits & real TV season episodes when provider is TMDB
        if (provider == "tmdb") {
            val apiKey = BuildConfig.TMDB_API_KEY
            if (hydrated.mediaType == MediaType.MOVIE) {
                runCatchingLogged("enrich TMDB movie details $numericId") {
                    val movieDetail = tmdbApi.getMovieDetails(numericId, apiKey)
                    val director = movieDetail.credits?.crew
                        ?.firstOrNull { it.job.equals("Director", ignoreCase = true) }
                        ?.name
                    val runtimeMin = movieDetail.runtime?.takeIf { it > 0 } ?: hydrated.runtimeMinutes
                    val genres = movieDetail.genres?.map { it.name }?.takeIf { it.isNotEmpty() } ?: hydrated.genres
                    val cast = movieDetail.credits?.cast.orEmpty()
                        .filter { it.name.isNotBlank() }
                        .take(10)
                        .map { member ->
                            CastMember(
                                name = member.name,
                                character = member.character.orEmpty(),
                                profileUrl = TmdbUrlHelper.posterUrl(member.profilePath, "w185"),
                            )
                        }
                    hydrated = hydrated.copy(
                        creator = director ?: hydrated.creator,
                        runtimeMinutes = runtimeMin,
                        genres = genres,
                        cast = if (cast.isNotEmpty()) cast else hydrated.cast,
                    )
                }
            } else {
                val tvDetail = runCatchingLogged("enrich TMDB TV details $numericId") {
                    tmdbApi.getTvDetails(numericId, apiKey)
                }.getOrNull()
                val creatorName = tvDetail?.createdBy?.firstOrNull()?.name
                val runtimeMin = tvDetail?.episodeRunTime?.firstOrNull()?.takeIf { it > 0 } ?: hydrated.runtimeMinutes
                val genres = tvDetail?.genres?.map { it.name }?.takeIf { it.isNotEmpty() } ?: hydrated.genres
                val seasonCount = maxOf(
                    tvDetail?.numberOfSeasons ?: 0,
                    hydrated.totalSeasons,
                    1
                ).coerceAtMost(12)

                val watchedPairs = runCatchingLogged("read watched episodes for $numericId") {
                    watchedEpisodeDao.getWatchedEpisodesForMediaSync(numericId, typeString)
                }.getOrDefault(emptyList())
                val watchedSet = watchedPairs.map { it.seasonNumber to it.episodeNumber }.toSet()
                val existingWatched = base.seasons
                    .flatMap { s -> s.episodes.filter { it.watched }.map { s.seasonNumber to it.episodeNumber } }
                    .toSet()
                val combinedWatched = watchedSet + existingWatched

                val fetchedSeasons = coroutineScope {
                    (1..seasonCount).map { sNum ->
                        async {
                            runCatchingLogged("fetch TMDB season $sNum for $numericId") {
                                val sResp = tmdbApi.getTvSeasonDetails(numericId, sNum, apiKey)
                                val eps = sResp.episodes.orEmpty().map { ep ->
                                    Episode(
                                        id = "${typeString}_${numericId}_s${sNum}_e${ep.episodeNumber}",
                                        seasonNumber = sNum,
                                        episodeNumber = ep.episodeNumber,
                                        title = ep.name?.takeIf { it.isNotBlank() } ?: "Episode ${ep.episodeNumber}",
                                        runtimeMinutes = ep.runtime?.takeIf { it > 0 } ?: runtimeMin,
                                        synopsis = ep.overview?.takeIf { it.isNotBlank() } ?: "Season $sNum Episode ${ep.episodeNumber}",
                                        watched = combinedWatched.contains(sNum to ep.episodeNumber),
                                    )
                                }
                                if (eps.isNotEmpty()) Season(seasonNumber = sNum, episodes = eps) else null
                            }.getOrNull()
                        }
                    }.awaitAll().filterNotNull()
                }

                val cast = tvDetail?.credits?.cast.orEmpty()
                    .filter { it.name.isNotBlank() }
                    .take(10)
                    .map { member ->
                        CastMember(
                            name = member.name,
                            character = member.character.orEmpty(),
                            profileUrl = TmdbUrlHelper.posterUrl(member.profilePath, "w185"),
                        )
                    }

                hydrated = hydrated.copy(
                    creator = creatorName ?: hydrated.creator,
                    runtimeMinutes = runtimeMin,
                    genres = genres,
                    seasons = if (fetchedSeasons.isNotEmpty()) fetchedSeasons else hydrated.seasons,
                    totalSeasons = maxOf(tvDetail?.numberOfSeasons ?: 0, fetchedSeasons.size, hydrated.totalSeasons),
                    cast = if (cast.isNotEmpty()) cast else hydrated.cast,
                )
            }
        }

        metadataStore.putFromMediaItem(hydrated, overwriteTemplates = hydrated.seasons.isNotEmpty())

        if (existing != null) {
            updateCatalogItem(hydrated)
            runCatchingLogged("persist hydrated item ${hydrated.id}") {
                val updatedEntity = hydrated.toEntity()
                mediaItemDao.insertMediaItem(updatedEntity)
            }
        }

        hydrated
    }

    suspend fun semanticVibeSearch(prompt: String, typeFilter: MediaType?): List<AiSearchMatch> =
        withContext(Dispatchers.IO) {
            val q = prompt.trim()
            if (q.isEmpty()) {
                val pool = getCatalog().filter { typeFilter == null || it.mediaType == typeFilter }
                return@withContext pool.sortedByDescending { it.aiMatchPercent }.map {
                    AiSearchMatch(it, it.aiMatchPercent, it.aiReasoning)
                }
            }

            // 1. Try Cloudflare Worker Gemini AI semantic search endpoint
            if (!isOfflineSimulated() && (enableBackgroundSync || loopaApi !== NetworkModule.loopaApi)) {
                try {
                    val results = loopaApi.searchSemantic(q)
                    if (results.isNotEmpty()) {
                        val currentCatalog = getCatalog()
                        return@withContext results.map { fastResult ->
                            val candidate = fastResult.toMediaItem()
                            val existing = currentCatalog.firstOrNull {
                                it.id == candidate.id ||
                                    (it.mediaType == candidate.mediaType && it.title.equals(candidate.title, ignoreCase = true))
                            }
                            val item = existing ?: candidate
                            AiSearchMatch(
                                media = item,
                                matchPercent = if (fastResult.isAiMatch == true) 96 else 88,
                                reasoning = fastResult.aiReason?.ifBlank { "Edge semantic match for \"$q\"" } ?: "Semantic match for \"$q\""
                            )
                        }.filter { typeFilter == null || it.media.mediaType == typeFilter }
                            .distinctBy { "${it.media.mediaType.name}_${it.media.title.trim().lowercase()}" }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(LOOPA_REPO_TAG, "Edge searchSemantic endpoint unavailable, using local semantic ranking: ${e.message}")
                }
            }

            // 2. Intelligent local semantic fallback
            val tokens = q.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
            val pool = getCatalog().filter { typeFilter == null || it.mediaType == typeFilter }

            val scored = pool.map { item ->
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
                    "Strong resonance with \"$q\" — ${item.aiReasoning}"
                } else {
                    item.aiReasoning
                }
                Triple(hits, computedScore, AiSearchMatch(item, computedScore, reason))
            }

            val matching = scored.filter { it.first > 0 }.sortedByDescending { it.second }.map { it.third }
            if (matching.isNotEmpty()) matching
            else scored.sortedByDescending { it.second }.take(4).map { it.third }
        }

    suspend fun getPersonalizedRecommendations(
        history: List<MediaItem>,
        likedTitles: List<String> = emptyList(),
        dislikedTitles: List<String> = emptyList(),
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val trackedHistory = history.filter { it.watchStatus != WatchStatus.NONE }
        val storedLikes = runCatchingLogged("read liked titles") { themeStore.getLikedTitles() }.getOrDefault(emptySet())
        val storedDislikes = runCatchingLogged("read disliked titles") { themeStore.getDislikedTitles() }.getOrDefault(emptySet())

        val combinedLikes = (likedTitles + storedLikes + trackedHistory
            .filter { (it.userRating ?: 0) >= 8 }
            .map { it.title }).distinct().take(15)
        val combinedDislikes = (dislikedTitles + storedDislikes + trackedHistory
            .filter { (it.userRating != null && it.userRating <= 4) || it.watchStatus == WatchStatus.DROPPED }
            .map { it.title }).distinct().take(15)
        val dislikedLower = combinedDislikes.map { it.lowercase() }.toSet()

        if (isOfflineSimulated() || (!enableBackgroundSync && loopaApi === NetworkModule.loopaApi)) {
            return@withContext offlineRecommendationsFallback(dislikedLower)
        }

        val request = RecommendationsRequest(
            history = trackedHistory.take(30).map {
                RecommendationHistoryItem(title = it.title, mediaType = it.mediaType.name.lowercase())
            },
            likedTitles = combinedLikes,
            dislikedTitles = combinedDislikes,
        )

        val rawRecs = try {
            try {
                loopaApi.getRecommendations(request)
            } catch (_: JsonDataException) {
                val rawBody = loopaApi.getRecommendationsRaw(request).string()
                AiRecommendationParser.parseRecommendationsJson(rawBody)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LOOPA_REPO_TAG, "Personalized recommendations unavailable, using offline fallback: ${e.message}")
            return@withContext offlineRecommendationsFallback(dislikedLower)
        }

        if (rawRecs.isEmpty()) {
            return@withContext offlineRecommendationsFallback(dislikedLower)
        }

        val enriched = coroutineScope {
            rawRecs
                .filter { it.title.isNotBlank() && it.title.lowercase() !in dislikedLower }
                .map { rec ->
                    async {
                        val expectedType = when {
                            rec.mediaType.contains("anime", ignoreCase = true) -> MediaType.ANIME
                            rec.mediaType.contains("tv", ignoreCase = true) -> MediaType.TV
                            else -> MediaType.MOVIE
                        }
                        val validDirectPoster = rec.imageUrl
                            ?.trim()
                            ?.takeIf {
                                it.startsWith("http") &&
                                    !it.contains("Valid Poster", ignoreCase = true) &&
                                    !it.contains("example.com", ignoreCase = true)
                            }

                        val searchMatch = if (validDirectPoster != null) {
                            null
                        } else {
                            runCatchingLogged("enrich recommendation poster for ${rec.title}") {
                                val candidates = loopaApi.searchFast(rec.title)
                                candidates.firstOrNull {
                                    it.mediaType.equals(expectedType.name, ignoreCase = true) && !it.posterUrl.isNullOrBlank()
                                } ?: candidates.firstOrNull { !it.posterUrl.isNullOrBlank() }
                            }.getOrNull()
                        }

                        if (searchMatch != null) {
                            searchMatch.toMediaItem().copy(
                                mediaType = expectedType,
                                genres = rec.genre.orEmpty()
                                    .split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .distinctBy { it.lowercase() }
                                    .ifEmpty { listOf(expectedType.name.lowercase().replaceFirstChar { c -> c.uppercase() }) },
                                aiReasoning = rec.reasoning?.takeIf { it.isNotBlank() } ?: "Curated for your taste profile.",
                                synopsis = rec.reasoning?.takeIf { it.isNotBlank() } ?: "Personalized Gemini pick.",
                                aiMatchPercent = 95,
                            )
                        } else {
                            val synthId = (rec.title.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
                            val parsedGenres = rec.genre.orEmpty()
                                .split(",")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .distinctBy { it.lowercase() }
                            MediaItem(
                                id = "${expectedType.name.lowercase()}_$synthId",
                                title = rec.title,
                                mediaType = expectedType,
                                releaseYear = rec.releaseYear?.take(4)?.toIntOrNull() ?: 2024,
                                creator = "Gemini AI",
                                genres = parsedGenres.ifEmpty { listOf(expectedType.name) },
                                synopsis = rec.reasoning?.takeIf { it.isNotBlank() } ?: "Personalized Gemini recommendation.",
                                runtimeMinutes = if (expectedType == MediaType.MOVIE) 120 else if (expectedType == MediaType.ANIME) 24 else 45,
                                communityScore = 0.0,
                                watchStatus = WatchStatus.NONE,
                                artworkKey = when (expectedType) {
                                    MediaType.ANIME -> ArtworkKey.POSTER_ANIME
                                    MediaType.TV -> ArtworkKey.POSTER_THRILLER
                                    MediaType.MOVIE -> ArtworkKey.POSTER_ODYSSEY
                                },
                                remotePosterUrl = validDirectPoster,
                                remoteBackdropUrl = null,
                                aiMatchPercent = 95,
                                aiReasoning = rec.reasoning.orEmpty(),
                                vibeTags = parsedGenres,
                                accentTintIndex = synthId % 5,
                            )
                        }
                    }
                }.awaitAll()
        }

        if (enriched.isNotEmpty()) {
            metadataStore.saveCachedRecommendations(enriched)
        }
        enriched.ifEmpty { offlineRecommendationsFallback(dislikedLower) }
    }

    private fun offlineRecommendationsFallback(dislikedLower: Set<String>): List<MediaItem> {
        val cached = metadataStore.getCachedRecommendations()
            .filter { it.title.lowercase() !in dislikedLower }
        if (cached.isNotEmpty()) return cached
        return getCatalog()
            .filter { it.title.lowercase() !in dislikedLower }
            .sortedByDescending { it.aiMatchPercent }
            .take(4)
    }

    fun suggestedVibePrompts(): List<String> = listOf(
        "Dystopian neon city with synthwave rain",
        "Whimsical floating skies & bittersweet journey",
        "Mind-bending sci-fi mystery thriller",
        "Grand terracotta desert epic with haunting score",
        "Midnight cyberpunk noir detective series",
    )

    private fun inferProvider(media: MediaItem): String {
        media.provider?.takeIf { it.isNotBlank() }?.let { return it.lowercase() }
        val img = (media.remotePosterUrl ?: media.remoteBackdropUrl ?: "").lowercase()
        return when {
            img.contains("anilist") -> "anilist"
            img.contains("kitsu") -> "kitsu"
            img.contains("myanimelist") || img.contains("jikan") -> "jikan"
            img.contains("tmdb") -> "tmdb"
            media.mediaType == MediaType.ANIME -> "anilist"
            else -> "tmdb"
        }
    }
}
