package com.loopa.data

import android.content.Context
import android.util.Log
import com.loopa.app.BuildConfig
import com.loopa.db.AppDatabase
import com.loopa.db.DatabaseProvider
import com.loopa.db.MediaItemDao
import com.loopa.db.MediaItemEntity
import com.loopa.db.PendingOpDao
import com.loopa.db.PendingOpEntity
import com.loopa.db.WatchedEpisodeDao
import com.loopa.db.WatchedEpisodeEntity
import com.loopa.model.AiRecommendationParser
import com.loopa.model.AiSearchMatch
import com.loopa.model.ArtworkKey
import com.loopa.model.CastMember
import com.loopa.model.CustomCollection
import com.loopa.model.Episode
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.RecommendationHistoryItem
import com.loopa.model.RecommendationsRequest
import com.loopa.model.RemoteCollection
import com.loopa.model.RemoteMediaItem
import com.loopa.model.RemoteWatchedEpisode
import com.loopa.model.Season
import com.loopa.model.SyncQueueState
import com.loopa.model.ThemeMode
import com.loopa.model.ThemePreferences
import com.loopa.model.ExpressivePalette
import com.loopa.model.WatchStatus
import com.loopa.network.LoopaApiService
import com.loopa.network.NetworkModule
import com.loopa.network.TmdbApiService
import com.loopa.util.TmdbUrlHelper
import com.squareup.moshi.JsonDataException
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.math.absoluteValue

private const val TAG = "LoopaProductionRepo"
private const val GUEST_SEED_EPOCH_MS = 1_704_067_200_000L
private val jsonCodec = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * Production backend repository bridging Room DB v9, Supabase Realtime LWW queue,
 * `public.collections` CRUD, `user_metadata` preferences sync (`color_world`, `theme_mode`, `diary_dates`),
 * and Cloudflare Worker Gemini AI + TMDB/AniList/Kitsu/Jikan endpoints.
 */
class LoopaProductionRepository(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    database: AppDatabase = DatabaseProvider.getDatabase(context),
    private val themeStore: ThemePreferencesStore = ThemePreferencesStore(context),
    private val loopaApi: LoopaApiService = NetworkModule.loopaApi,
    private val tmdbApi: TmdbApiService = NetworkModule.tmdbApi,
    private val enableBackgroundSync: Boolean = !isRobolectricEnvironment(),
) : MediaCatalogGateway,
    WatchlistSyncRepository,
    AiDiscoveryGateway {

    /**
     * Runs a repository side effect with structured [Log.w] reporting while preserving
     * coroutine cancellation semantics (LOOPA-079).
     */
    private inline fun <T> runCatchingLogged(operation: String, block: () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "$operation failed: ${e.message}")
            Result.failure(e)
        }

    /** Cancels background coroutines and Realtime observers when owning ViewModel clears. */
    fun close() {
        runCatchingLogged("close repository scope") { scope.cancel() }
    }

    private val mediaItemDao: MediaItemDao = database.mediaItemDao()
    private val watchedEpisodeDao: WatchedEpisodeDao = database.watchedEpisodeDao()
    private val pendingOpDao: PendingOpDao = database.pendingOpDao()
    private val metadataStore = LoopaLocalMetadataStore(context)

    private val _catalog = MutableStateFlow<List<MediaItem>>(emptyList())
    override val catalog: StateFlow<List<MediaItem>> = _catalog.asStateFlow()

    private val _syncState = MutableStateFlow(SyncQueueState())
    override val syncState: StateFlow<SyncQueueState> = _syncState.asStateFlow()

    private val _customCollections = MutableStateFlow(
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) {
            ThemePreferencesStore.defaultStarterCollections()
        } else {
            emptyList()
        }
    )
    override val customCollections: StateFlow<List<CustomCollection>> = _customCollections.asStateFlow()

    private val _authEmail = MutableStateFlow<String?>(null)
    override val authEmail: StateFlow<String?> = _authEmail.asStateFlow()

    private val syncMutex = Mutex()
    private var realtimeJob: Job? = null
    private var activeRealtimeChannel: RealtimeChannel? = null
    @Volatile
    private var isExplicitSignOut = false
    @Volatile
    private var lastSyncedUserId: String? = null

    init {
        // 1. Initialize Room DB (Guest starts with empty catalog unless user added items) & observe Room changes
        scope.launch {
            val initialUser = if (enableBackgroundSync && NetworkModule.isSupabaseConfigured) {
                runCatchingLogged("await Supabase auth init") { NetworkModule.supabase.auth.awaitInitialization() }
                runCatchingLogged("read initial Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull()
            } else null

            if (initialUser == null) {
                if (enableBackgroundSync && NetworkModule.isSupabaseConfigured) {
                    _customCollections.value = runCatchingLogged("load starter collections") { themeStore.getCustomCollectionsSync() }
                        .getOrDefault(ThemePreferencesStore.defaultStarterCollections())
                }
            } else {
                _authEmail.value = initialUser.email
                lastSyncedUserId = initialUser.id
                _customCollections.value = runCatchingLogged("load collections for signed-in user") { themeStore.getCustomCollectionsSync() }
                    .getOrDefault(emptyList())
            }

            refreshCatalogFromRoom()

            launch {
                combine(
                    mediaItemDao.getAllMediaItems(),
                    watchedEpisodeDao.getAllWatchedEpisodes(),
                ) { entities, allWatched ->
                    val watchedMap = allWatched.groupBy { "${it.mediaId}_${it.mediaType}" }
                    entities.map { entity ->
                        val key = "${entity.id}_${entity.mediaType}"
                        val epList = watchedMap[key] ?: emptyList()
                        entity.toMediaItem(epList)
                    }
                }.collect { mappedItems ->
                    _catalog.update { current ->
                        val currentById = current.associateBy { it.id }
                        mappedItems.map { mapped ->
                            val inMem = currentById[mapped.id]
                            if (inMem != null && inMem.updatedAtMillis > mapped.updatedAtMillis) inMem else mapped
                        }
                    }
                }
            }

            if (initialUser != null && enableBackgroundSync && NetworkModule.isSupabaseConfigured) {
                runCatchingLogged("initial syncWithRemote") { syncWithRemote() }
                runCatchingLogged("initial applyRemoteUserMetadata") { applyRemoteUserMetadata(initialUser) }
                startRealtimeObservation()
            }
        }

        // 2. Observe DataStore custom collections only when signed out (signed-in state comes from public.collections)
        scope.launch {
            runCatchingLogged("observe DataStore customCollectionsFlow") {
                themeStore.customCollectionsFlow.collect { cols ->
                    val signedInUser = if (enableBackgroundSync && NetworkModule.isSupabaseConfigured) {
                        runCatchingLogged("check current auth user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull()
                    } else null
                    if (signedInUser == null) {
                        _customCollections.value = cols
                    }
                }
            }
        }

        // 3. Refresh pending ops count on start
        refreshPendingOpsCount()

        // 4. Observe Supabase auth session and trigger remote sync + realtime (disabled automatically in Robolectric unit tests)
        if (enableBackgroundSync && NetworkModule.isSupabaseConfigured) {
            scope.launch {
                runCatchingLogged("observe Supabase sessionStatus") {
                    NetworkModule.supabase.auth.sessionStatus.collect { status ->
                        when (status) {
                            is SessionStatus.Authenticated -> {
                                val user = status.session.user ?: NetworkModule.supabase.auth.currentUserOrNull()
                                _authEmail.value = user?.email
                                if (user != null && user.id != lastSyncedUserId) {
                                    lastSyncedUserId = user.id
                                    runCatchingLogged("auth syncWithRemote") { syncWithRemote() }
                                    runCatchingLogged("auth applyRemoteUserMetadata") { applyRemoteUserMetadata(user) }
                                    startRealtimeObservation()
                                }
                            }
                            is SessionStatus.NotAuthenticated -> {
                                val wasSignedIn = lastSyncedUserId != null
                                lastSyncedUserId = null
                                _authEmail.value = null
                                stopRealtimeObservation()
                                if (wasSignedIn && !isExplicitSignOut) {
                                    runCatchingLogged("auth resetToGuestState") { resetToGuestState() }
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    private suspend fun refreshCatalogFromRoom() {
        val entities = runCatchingLogged("query Room media items") { mediaItemDao.getAllMediaItemsSync() }.getOrDefault(emptyList())
        val allWatched = runCatchingLogged("query Room watched episodes") { watchedEpisodeDao.getAllWatchedEpisodesSync() }.getOrDefault(emptyList())
        val watchedMap = allWatched.groupBy { "${it.mediaId}_${it.mediaType}" }
        _catalog.value = entities.map { entity ->
            val key = "${entity.id}_${entity.mediaType}"
            val epList = watchedMap[key] ?: emptyList()
            entity.toMediaItem(epList)
        }
    }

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

    override suspend fun searchFastLive(query: String, typeFilter: MediaType?): List<MediaItem> =
        searchFastLiveWithStatus(query, typeFilter).first

    suspend fun searchFastLiveWithStatus(
        query: String,
        typeFilter: MediaType? = null,
    ): Pair<List<MediaItem>, String?> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList<MediaItem>() to null

        if (_syncState.value.isOfflineSimulated || (!enableBackgroundSync && loopaApi === NetworkModule.loopaApi)) {
            return@withContext searchFast(q, typeFilter) to null
        }

        try {
            val remoteResults = loopaApi.searchFast(q)
            val catalogById = _catalog.value.associateBy { it.id }
            val mapped = remoteResults.map { res ->
                val item = res.toMediaItem()
                val existing = catalogById[item.id]
                    ?: _catalog.value.firstOrNull {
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
            Log.w(TAG, "Edge searchFast failed, falling back to local catalog: ${e.message}")
            val fallback = searchFast(q, typeFilter)
            val errMsg = if (fallback.isEmpty()) "Offline or search unavailable" else null
            fallback to errMsg
        }
    }

    override suspend fun fetchMediaDetails(media: MediaItem): MediaItem = withContext(Dispatchers.IO) {
        val existing = _catalog.value.firstOrNull { it.id == media.id }
        val base = existing ?: media
        if (_syncState.value.isOfflineSimulated || (!enableBackgroundSync && loopaApi === NetworkModule.loopaApi)) return@withContext base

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
                val tvDetail = runCatchingLogged("enrich TMDB TV details $numericId") { tmdbApi.getTvDetails(numericId, apiKey) }.getOrNull()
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
            _catalog.update { list -> list.map { if (it.id == hydrated.id) hydrated else it } }
            runCatchingLogged("persist hydrated item ${hydrated.id}") {
                val updatedEntity = hydrated.toEntity()
                mediaItemDao.insertMediaItem(updatedEntity)
            }
        }

        hydrated
    }

    override suspend fun semanticVibeSearch(prompt: String, typeFilter: MediaType?): List<AiSearchMatch> =
        withContext(Dispatchers.IO) {
            val q = prompt.trim()
            if (q.isEmpty()) {
                val pool = _catalog.value.filter { typeFilter == null || it.mediaType == typeFilter }
                return@withContext pool.sortedByDescending { it.aiMatchPercent }.map {
                    AiSearchMatch(it, it.aiMatchPercent, it.aiReasoning)
                }
            }

            // 1. Try Cloudflare Worker Gemini AI semantic search endpoint
            if (!_syncState.value.isOfflineSimulated && (enableBackgroundSync || loopaApi !== NetworkModule.loopaApi)) {
                try {
                    val results = loopaApi.searchSemantic(q)
                    if (results.isNotEmpty()) {
                        val currentCatalog = _catalog.value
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
                    Log.w(TAG, "Edge searchSemantic endpoint unavailable, using local semantic ranking: ${e.message}")
                }
            }

            // 2. Intelligent local semantic fallback
            val tokens = q.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
            val pool = _catalog.value.filter { typeFilter == null || it.mediaType == typeFilter }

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

    override suspend fun getPersonalizedRecommendations(
        history: List<MediaItem>,
        likedTitles: List<String>,
        dislikedTitles: List<String>,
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

        if (_syncState.value.isOfflineSimulated || (!enableBackgroundSync && loopaApi === NetworkModule.loopaApi)) {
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
            Log.w(TAG, "Personalized recommendations unavailable, using offline fallback: ${e.message}")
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
        return _catalog.value
            .filter { it.title.lowercase() !in dislikedLower }
            .sortedByDescending { it.aiMatchPercent }
            .take(4)
    }

    override fun suggestedVibePrompts(): List<String> = listOf(
        "Dystopian neon city with synthwave rain",
        "Whimsical floating skies & bittersweet journey",
        "Mind-bending sci-fi mystery thriller",
        "Grand terracotta desert epic with haunting score",
        "Midnight cyberpunk noir detective series",
    )

    override suspend fun updateWatchStatus(mediaId: String, status: WatchStatus) = withContext(Dispatchers.IO) {
        val target = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
        val now = maxOf(System.currentTimeMillis(), target.updatedAtMillis + 1L)
        val numericId = resolveNumericId(target.id)
        val mTypeString = target.mediaType.name.lowercase()

        val updatedSeasons = if (status == WatchStatus.COMPLETED && target.seasons.isNotEmpty()) {
            target.seasons.map { s ->
                s.copy(episodes = s.episodes.map { it.copy(watched = true, watchedAtMillis = it.watchedAtMillis ?: now) })
            }
        } else {
            target.seasons
        }

        val nextWatchedDate = if (status == WatchStatus.COMPLETED) {
            target.watchedDateMillis ?: now
        } else {
            target.watchedDateMillis
        }

        val updated = target.copy(
            watchStatus = status,
            seasons = updatedSeasons,
            watchedDateMillis = nextWatchedDate,
            updatedAtMillis = now
        )

        metadataStore.putFromMediaItem(updated, overwriteTemplates = false)
        val entity = updated.toEntity()
        mediaItemDao.insertMediaItem(entity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updated else it } }
        syncMediaMutation(entity)

        if (status == WatchStatus.COMPLETED && updatedSeasons.isNotEmpty()) {
            val epsToMark = updatedSeasons.flatMap { s ->
                s.episodes.map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = numericId,
                        mediaType = mTypeString,
                        seasonNumber = s.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = Instant.ofEpochMilli(now).toString(),
                    )
                }
            }
            if (epsToMark.isNotEmpty()) {
                runCatchingLogged("insert completed episodes for $mediaId") { watchedEpisodeDao.insertWatchedEpisodes(epsToMark) }
                syncEpisodesUpsert(epsToMark)
            }
        }
    }

    override suspend fun incrementEpisode(mediaId: String): Pair<Int, String>? = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext null
        if (item.mediaType == MediaType.MOVIE) {
            updateWatchStatus(mediaId, WatchStatus.COMPLETED)
            return@withContext 1 to item.title
        }

        var nextEpNum: Int? = null
        var nextSeasonNum: Int? = null

        for (season in item.seasons) {
            val unwatched = season.episodes.firstOrNull { !it.watched }
            if (unwatched != null) {
                nextEpNum = unwatched.episodeNumber
                nextSeasonNum = season.seasonNumber
                break
            }
        }

        if (nextEpNum == null || nextSeasonNum == null) {
            return@withContext null
        }

        val epToMark = nextEpNum
        val seasonToMark = nextSeasonNum
        val now = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val nowIso = Instant.ofEpochMilli(now).toString()
        val numericId = resolveNumericId(item.id)
        val mTypeString = item.mediaType.name.lowercase()

        // 1. Ensure parent MediaItem exists in Room to satisfy Foreign Key constraint
        val baseEntity = item.toEntity()
        mediaItemDao.insertMediaItem(baseEntity)

        // 2. Ensure prior watched episodes exist in Room
        ensurePriorWatchedEpisodesInRoom(item, numericId, mTypeString, nowIso)

        // 3. Insert watched episode record into Room & sync to Supabase
        val newWatchedEp = WatchedEpisodeEntity(
            mediaId = numericId,
            mediaType = mTypeString,
            seasonNumber = seasonToMark,
            episodeNumber = epToMark,
            watchedAt = nowIso
        )
        watchedEpisodeDao.insertWatchedEpisode(newWatchedEp)
        syncEpisodesUpsert(listOf(newWatchedEp))

        val totalWatched = watchedEpisodeDao.countWatchedForMedia(numericId, mTypeString)
        val isAllCompleted = item.totalEpisodes > 0 && totalWatched >= item.totalEpisodes
        val newStatus = when {
            isAllCompleted -> WatchStatus.COMPLETED
            item.watchStatus == WatchStatus.NONE || item.watchStatus == WatchStatus.PLAN_TO_WATCH -> WatchStatus.WATCHING
            else -> WatchStatus.WATCHING
        }

        val updatedSeasons = item.seasons.map { season ->
            if (season.seasonNumber == seasonToMark) {
                season.copy(
                    episodes = season.episodes.map { ep ->
                        if (ep.episodeNumber == epToMark) ep.copy(watched = true, watchedAtMillis = now) else ep
                    }
                )
            } else season
        }
        val updatedItem = item.copy(
            watchStatus = newStatus,
            seasons = updatedSeasons,
            watchedDateMillis = if (isAllCompleted) item.watchedDateMillis ?: now else item.watchedDateMillis,
            updatedAtMillis = now
        )
        metadataStore.putFromMediaItem(updatedItem, overwriteTemplates = false)
        val updatedEntity = updatedItem.toEntity().copy(
            currentSeason = seasonToMark,
            currentEpisode = totalWatched,
            updatedAt = nowIso
        )
        mediaItemDao.insertMediaItem(updatedEntity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updatedItem else it } }
        syncMediaMutation(updatedEntity)

        epToMark to item.title
    }

    override suspend fun decrementEpisode(mediaId: String): Pair<Int, String>? = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext null
        if (item.mediaType == MediaType.MOVIE) {
            updateWatchStatus(mediaId, WatchStatus.WATCHING)
            return@withContext 0 to item.title
        }

        val numericId = resolveNumericId(item.id)
        val mTypeString = item.mediaType.name.lowercase()
        val now = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val nowIso = Instant.ofEpochMilli(now).toString()

        val baseEntity = item.toEntity()
        mediaItemDao.insertMediaItem(baseEntity)

        ensurePriorWatchedEpisodesInRoom(item, numericId, mTypeString, nowIso)

        val allWatched = watchedEpisodeDao.getWatchedEpisodesForMediaSync(numericId, mTypeString)

        val last = allWatched.lastOrNull() ?: return@withContext null

        watchedEpisodeDao.deleteWatchedEpisode(
            mediaId = numericId,
            mediaType = mTypeString,
            seasonNumber = last.seasonNumber,
            episodeNumber = last.episodeNumber
        )
        syncEpisodeDelete(numericId, mTypeString, last.seasonNumber, last.episodeNumber)

        val remainingWatched = watchedEpisodeDao.getWatchedEpisodesForMediaSync(numericId, mTypeString)

        val newCurrentSeason = remainingWatched.lastOrNull()?.seasonNumber ?: 1
        val newCurrentEpisode = remainingWatched.size

        val updatedSeasons = item.seasons.map { season ->
            if (season.seasonNumber == last.seasonNumber) {
                season.copy(
                    episodes = season.episodes.map { ep ->
                        if (ep.episodeNumber == last.episodeNumber) ep.copy(watched = false, watchedAtMillis = null) else ep
                    }
                )
            } else season
        }
        val nextStatus = if (item.watchStatus == WatchStatus.COMPLETED) WatchStatus.WATCHING else item.watchStatus

        val updatedItem = item.copy(
            watchStatus = nextStatus,
            seasons = updatedSeasons,
            updatedAtMillis = now
        )
        metadataStore.putFromMediaItem(updatedItem, overwriteTemplates = false)
        val updatedEntity = updatedItem.toEntity().copy(
            currentSeason = newCurrentSeason,
            currentEpisode = newCurrentEpisode,
            updatedAt = nowIso
        )
        mediaItemDao.insertMediaItem(updatedEntity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updatedItem else it } }
        syncMediaMutation(updatedEntity)

        last.episodeNumber to item.title
    }

    override suspend fun toggleEpisodeWatched(mediaId: String, seasonNumber: Int, episodeNumber: Int) =
        withContext(Dispatchers.IO) {
            val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
            val numericId = resolveNumericId(item.id)
            val mTypeString = item.mediaType.name.lowercase()
            val now = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
            val nowIso = Instant.ofEpochMilli(now).toString()

            val baseEntity = item.toEntity()
            mediaItemDao.insertMediaItem(baseEntity)

            ensurePriorWatchedEpisodesInRoom(item, numericId, mTypeString, nowIso)

            val existing = watchedEpisodeDao.getWatchedEpisodeSync(
                numericId,
                mTypeString,
                seasonNumber,
                episodeNumber,
            )

            if (existing != null) {
                watchedEpisodeDao.deleteWatchedEpisode(numericId, mTypeString, seasonNumber, episodeNumber)
                syncEpisodeDelete(numericId, mTypeString, seasonNumber, episodeNumber)
            } else {
                val epEntity = WatchedEpisodeEntity(
                    mediaId = numericId,
                    mediaType = mTypeString,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    watchedAt = nowIso
                )
                watchedEpisodeDao.insertWatchedEpisode(epEntity)
                syncEpisodesUpsert(listOf(epEntity))
            }

            val remainingWatched = watchedEpisodeDao.getWatchedEpisodesForMediaSync(numericId, mTypeString)

            val totalWatched = remainingWatched.size
            val isAllCompleted = item.totalEpisodes > 0 && totalWatched >= item.totalEpisodes
            val newStatus = when {
                isAllCompleted -> WatchStatus.COMPLETED
                totalWatched > 0 && (item.watchStatus == WatchStatus.NONE || item.watchStatus == WatchStatus.PLAN_TO_WATCH || item.watchStatus == WatchStatus.COMPLETED) -> WatchStatus.WATCHING
                else -> item.watchStatus
            }

            val latestWatched = remainingWatched.lastOrNull()
            val newCurrentSeason = latestWatched?.seasonNumber ?: seasonNumber

            val updatedSeasons = item.seasons.map { season ->
                if (season.seasonNumber == seasonNumber) {
                    season.copy(
                        episodes = season.episodes.map { ep ->
                            if (ep.episodeNumber == episodeNumber) {
                                ep.copy(
                                    watched = existing == null,
                                    watchedAtMillis = if (existing == null) now else null,
                                )
                            } else ep
                        }
                    )
                } else season
            }
            val updatedItem = item.copy(
                watchStatus = newStatus,
                seasons = updatedSeasons,
                watchedDateMillis = if (isAllCompleted) item.watchedDateMillis ?: now else item.watchedDateMillis,
                updatedAtMillis = now
            )
            metadataStore.putFromMediaItem(updatedItem, overwriteTemplates = false)
            val entity = updatedItem.toEntity().copy(
                currentSeason = newCurrentSeason,
                currentEpisode = totalWatched,
                updatedAt = nowIso
            )
            mediaItemDao.insertMediaItem(entity)
            _catalog.update { current -> current.map { if (it.id == mediaId) updatedItem else it } }
            syncMediaMutation(entity)
        }

    override suspend fun markSeasonWatched(mediaId: String, seasonNumber: Int) = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
        val numericId = resolveNumericId(item.id)
        val mTypeString = item.mediaType.name.lowercase()
        val now = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val nowIso = Instant.ofEpochMilli(now).toString()

        val season = item.seasons.firstOrNull { it.seasonNumber == seasonNumber } ?: return@withContext

        val baseEntity = item.toEntity()
        mediaItemDao.insertMediaItem(baseEntity)

        val entities = season.episodes.map { ep ->
            WatchedEpisodeEntity(
                mediaId = numericId,
                mediaType = mTypeString,
                seasonNumber = seasonNumber,
                episodeNumber = ep.episodeNumber,
                watchedAt = nowIso
            )
        }
        watchedEpisodeDao.insertWatchedEpisodes(entities)
        syncEpisodesUpsert(entities)

        val totalWatched = watchedEpisodeDao.countWatchedForMedia(numericId, mTypeString)
        val isAllCompleted = item.totalEpisodes > 0 && totalWatched >= item.totalEpisodes
        val newStatus = if (isAllCompleted) WatchStatus.COMPLETED else WatchStatus.WATCHING

        val updatedSeasons = item.seasons.map { s ->
            if (s.seasonNumber == seasonNumber) {
                s.copy(episodes = s.episodes.map { it.copy(watched = true, watchedAtMillis = it.watchedAtMillis ?: now) })
            } else s
        }
        val updatedItem = item.copy(
            watchStatus = newStatus,
            seasons = updatedSeasons,
            watchedDateMillis = if (isAllCompleted) item.watchedDateMillis ?: now else item.watchedDateMillis,
            updatedAtMillis = now
        )
        metadataStore.putFromMediaItem(updatedItem, overwriteTemplates = false)
        val entity = updatedItem.toEntity().copy(
            currentSeason = seasonNumber,
            currentEpisode = totalWatched,
            updatedAt = nowIso
        )
        mediaItemDao.insertMediaItem(entity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updatedItem else it } }
        syncMediaMutation(entity)
    }

    override suspend fun updateUserRating(mediaId: String, rating: Int?) = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
        val nextTs = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val updated = item.copy(
            userRating = rating,
            updatedAtMillis = nextTs
        )
        val entity = updated.toEntity()
        mediaItemDao.insertMediaItem(entity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updated else it } }
        syncMediaMutation(entity)
    }

    override suspend fun updatePersonalNotes(mediaId: String, notes: String) = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
        val nextTs = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val updated = item.copy(
            personalNotes = notes,
            updatedAtMillis = nextTs
        )
        val entity = updated.toEntity()
        mediaItemDao.insertMediaItem(entity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updated else it } }
        syncMediaMutation(entity)
    }

    override suspend fun updateWatchedDate(mediaId: String, watchedDateMillis: Long?): Unit = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
        val now = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val updated = item.copy(
            watchedDateMillis = watchedDateMillis,
            updatedAtMillis = now,
        )
        metadataStore.setWatchedDate(mediaId, watchedDateMillis)
        val entity = updated.toEntity()
        mediaItemDao.insertMediaItem(entity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updated else it } }
        syncMediaMutation(entity)
        scope.launch { runCatchingLogged("sync user preferences") { syncCurrentPreferencesToSupabase() } }
    }

    override suspend fun addCustomMedia(
        title: String,
        mediaType: MediaType,
        year: Int,
        totalEpisodes: Int,
        status: WatchStatus,
    ): MediaItem = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val generatedId = ((now and 0x7FFFFFFF).toInt()).coerceAtLeast(1)
        val mTypeString = mediaType.name.lowercase()
        val customKey = "${mTypeString}_$generatedId"
        val epCount = if (mediaType == MediaType.MOVIE) 0 else totalEpisodes.coerceIn(1, 200)

        val seasons = if (epCount == 0) emptyList() else listOf(
            Season(
                seasonNumber = 1,
                episodes = (1..epCount).map { num ->
                    Episode(
                        id = "${customKey}_s1e$num",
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

        val created = MediaItem(
            id = customKey,
            title = title.trim(),
            mediaType = mediaType,
            releaseYear = year,
            creator = "Custom Entry",
            genres = listOf(mediaType.name.lowercase().replaceFirstChar { it.uppercase() }, "Personal"),
            synopsis = "Logged manually in Loopa. Ready for automatic TMDB & Jikan metadata enrichment upon sync.",
            runtimeMinutes = if (mediaType == MediaType.MOVIE) 120 else if (mediaType == MediaType.ANIME) 24 else 45,
            communityScore = 8.5,
            watchStatus = status,
            seasons = seasons,
            artworkKey = when (mediaType) {
                MediaType.ANIME -> ArtworkKey.POSTER_ANIME
                MediaType.TV -> ArtworkKey.POSTER_THRILLER
                MediaType.MOVIE -> ArtworkKey.POSTER_ODYSSEY
            },
            aiMatchPercent = 91,
            aiReasoning = "Hand-picked directly by you.",
            vibeTags = listOf("Curated", "Personal Log"),
            watchedDateMillis = if (status == WatchStatus.COMPLETED) now else null,
            totalSeasons = seasons.size,
            updatedAtMillis = now,
        )

        metadataStore.putFromMediaItem(created, overwriteTemplates = true)
        val entity = created.toEntity()
        mediaItemDao.insertMediaItem(entity)
        if (status == WatchStatus.COMPLETED && seasons.isNotEmpty()) {
            val nowIso = Instant.ofEpochMilli(now).toString()
            val eps = seasons.flatMap { s ->
                s.episodes.map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = generatedId,
                        mediaType = mTypeString,
                        seasonNumber = s.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = nowIso,
                    )
                }
            }
            watchedEpisodeDao.insertWatchedEpisodes(eps)
            syncEpisodesUpsert(eps)
        }
        syncMediaMutation(entity)

        _catalog.update { listOf(created) + it.filter { i -> i.id != created.id } }
        created
    }

    override suspend fun addExternalMediaToLibrary(
        media: MediaItem,
        status: WatchStatus,
        collectionId: String?,
    ): MediaItem = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val hydrated = if (media.synopsis.startsWith("Tap to hydrate") || (media.mediaType != MediaType.MOVIE && media.seasons.isEmpty())) {
            runCatchingLogged("hydrate external media ${media.id}") { fetchMediaDetails(media) }.getOrDefault(media)
        } else {
            media
        }

        val updatedSeasons = if (status == WatchStatus.COMPLETED && hydrated.seasons.isNotEmpty()) {
            hydrated.seasons.map { s ->
                s.copy(episodes = s.episodes.map { it.copy(watched = true, watchedAtMillis = it.watchedAtMillis ?: now) })
            }
        } else {
            hydrated.seasons
        }

        val persisted = hydrated.copy(
            watchStatus = status,
            seasons = updatedSeasons,
            watchedDateMillis = if (status == WatchStatus.COMPLETED) hydrated.watchedDateMillis ?: now else hydrated.watchedDateMillis,
            updatedAtMillis = now,
        )

        if (collectionId != null) {
            addMediaToCollectionIfAbsent(collectionId, persisted.id)
        }

        metadataStore.putFromMediaItem(persisted, overwriteTemplates = persisted.seasons.isNotEmpty())
        val entity = persisted.toEntity()
        mediaItemDao.insertMediaItem(entity)

        if (status == WatchStatus.COMPLETED && updatedSeasons.isNotEmpty()) {
            val numericId = resolveNumericId(persisted.id)
            val mType = persisted.mediaType.name.lowercase()
            val nowIso = Instant.ofEpochMilli(now).toString()
            val eps = updatedSeasons.flatMap { s ->
                s.episodes.map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = numericId,
                        mediaType = mType,
                        seasonNumber = s.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = nowIso,
                    )
                }
            }
            if (eps.isNotEmpty()) {
                runCatchingLogged("insert external completed episodes") { watchedEpisodeDao.insertWatchedEpisodes(eps) }
                syncEpisodesUpsert(eps)
            }
        }

        syncMediaMutation(entity)
        _catalog.update { list -> listOf(persisted) + list.filterNot { it.id == persisted.id } }

        persisted
    }

    override suspend fun removeMediaFromLibrary(mediaId: String): Unit = withContext(Dispatchers.IO) {
        val target = _catalog.value.firstOrNull { it.id == mediaId }
        val localEntity = if (target != null) {
            target.toEntity()
        } else {
            mediaItemDao.getAllMediaItemsSync().firstOrNull { entity ->
                val stable = entity.progressBackup?.takeIf { it.isNotBlank() } ?: "${entity.mediaType}_${entity.id}"
                stable == mediaId
            }
        } ?: return@withContext

        watchedEpisodeDao.deleteAllForMedia(localEntity.id, localEntity.mediaType)
        mediaItemDao.deleteMediaItem(localEntity.id, localEntity.mediaType)
        metadataStore.setWatchedDate(mediaId, null)
        _catalog.update { list -> list.filterNot { it.id == mediaId } }

        // Remove deleted mediaId from any custom collections that reference it
        val affectedCols = mutableListOf<CustomCollection>()
        val now = System.currentTimeMillis()
        val updatedCollections = _customCollections.value.map { col ->
            if (mediaId in col.mediaIds) {
                val updated = col.copy(mediaIds = col.mediaIds - mediaId, updatedAtMillis = now)
                affectedCols.add(updated)
                updated
            } else col
        }
        if (affectedCols.isNotEmpty()) {
            _customCollections.value = updatedCollections
            themeStore.setCustomCollections(updatedCollections)
            affectedCols.forEach { syncCollectionUpsert(it) }
        }

        syncMediaDelete(localEntity)
    }

    override suspend fun mergeImportedItems(items: List<MediaItem>) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val existingEntities = mediaItemDao.getAllMediaItemsSync().associateBy { "${it.id}_${it.mediaType}" }

        val merged = items.map { incoming ->
            metadataStore.putFromMediaItem(incoming, overwriteTemplates = false)
            val incEntity = incoming.toEntity()
            val key = "${incEntity.id}_${incEntity.mediaType}"
            val existing = existingEntities[key]

            if (existing != null) {
                existing.copy(
                    currentEpisode = maxOf(existing.currentEpisode, incEntity.currentEpisode),
                    totalEpisodes = maxOf(existing.totalEpisodes, incEntity.totalEpisodes),
                    userRating = incoming.userRating ?: existing.userRating,
                    personalNotes = buildString {
                        append(existing.personalNotes ?: "")
                        if (incoming.personalNotes.isNotBlank() && incoming.personalNotes != existing.personalNotes) {
                            if (isNotEmpty()) append(" | ")
                            append(incoming.personalNotes)
                        }
                    }.ifBlank { null },
                    listName = if (incoming.watchStatus != WatchStatus.NONE) statusToListName(incoming.watchStatus) else existing.listName,
                    updatedAt = Instant.now().toString()
                )
            } else {
                incEntity
            }
        }

        mediaItemDao.insertMediaItems(merged)
        merged.forEach { syncMediaMutation(it) }

        val episodesToInsert = items.flatMap { incoming ->
            val numericId = resolveNumericId(incoming.id)
            val mType = incoming.mediaType.name.lowercase()
            incoming.seasons.flatMap { season ->
                season.episodes.filter { it.watched }.map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = numericId,
                        mediaType = mType,
                        seasonNumber = season.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = Instant.now().toString()
                    )
                }
            }
        }
        if (episodesToInsert.isNotEmpty()) {
            runCatchingLogged("insert imported episodes") { watchedEpisodeDao.insertWatchedEpisodes(episodesToInsert) }
            syncEpisodesUpsert(episodesToInsert)
        }

        val allWatched = runCatchingLogged("reload watched episodes after import") { watchedEpisodeDao.getAllWatchedEpisodesSync() }.getOrDefault(emptyList())
        val watchedMap = allWatched.groupBy { "${it.mediaId}_${it.mediaType}" }
        val mergedMediaItems = merged.map { entity ->
            val key = "${entity.id}_${entity.mediaType}"
            val epList = watchedMap[key] ?: emptyList()
            entity.toMediaItem(epList)
        }
        val mergedMap = mergedMediaItems.associateBy { it.id }

        _catalog.update { current ->
            val currentMap = current.associateBy { it.id }.toMutableMap()
            mergedMap.forEach { (id, item) -> currentMap[id] = item }
            currentMap.values.toList()
        }
    }

    // ── Custom Collections CRUD (Local DataStore Cache + Supabase public.collections) ──

    override suspend fun createCollection(name: String, emoji: String, accentIndex: Int): CustomCollection =
        withContext(Dispatchers.IO) {
            val cleanName = name.trim().ifEmpty { "Untitled Collection" }
            val collection = CustomCollection(
                id = "col_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                emoji = emoji.trim().ifEmpty { "clapper" },
                accentIndex = accentIndex,
                mediaIds = emptyList(),
                updatedAtMillis = System.currentTimeMillis(),
            )
            val next = listOf(collection) + _customCollections.value
            _customCollections.value = next
            themeStore.setCustomCollections(next)
            setCollectionsUserClearedFlag(false)
            syncCollectionUpsert(collection)
            collection
        }

    override suspend fun toggleMediaInCollection(collectionId: String, mediaId: String): Unit = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        var updatedTarget: CustomCollection? = null
        val next = _customCollections.value.map { col ->
            if (col.id != collectionId) col
            else {
                val updatedIds = if (mediaId in col.mediaIds) col.mediaIds - mediaId else col.mediaIds + mediaId
                col.copy(mediaIds = updatedIds, updatedAtMillis = now).also { updatedTarget = it }
            }
        }
        _customCollections.value = next
        themeStore.setCustomCollections(next)
        updatedTarget?.let { syncCollectionUpsert(it) }
    }

    private suspend fun addMediaToCollectionIfAbsent(collectionId: String, mediaId: String) {
        val now = System.currentTimeMillis()
        var updatedTarget: CustomCollection? = null
        val next = _customCollections.value.map { col ->
            if (col.id == collectionId && mediaId !in col.mediaIds) {
                col.copy(mediaIds = col.mediaIds + mediaId, updatedAtMillis = now).also { updatedTarget = it }
            } else col
        }
        _customCollections.value = next
        themeStore.setCustomCollections(next)
        updatedTarget?.let { syncCollectionUpsert(it) }
    }

    override suspend fun deleteCollection(collectionId: String): Unit = withContext(Dispatchers.IO) {
        val next = _customCollections.value.filterNot { it.id == collectionId }
        _customCollections.value = next
        themeStore.setCustomCollections(next)
        if (next.isEmpty()) {
            setCollectionsUserClearedFlag(true)
        }
        syncCollectionDelete(collectionId)
    }

    override suspend fun setOfflineSimulation(offline: Boolean) {
        _syncState.update { it.copy(isOfflineSimulated = offline) }
    }

    override suspend fun flushPendingOperations(): Int = withContext(Dispatchers.IO) {
        if (_syncState.value.isOfflineSimulated || !enableBackgroundSync) return@withContext 0

        _syncState.update { it.copy(isSyncing = true) }
        var flushedCount = 0

        try {
            val activeUser = if (NetworkModule.isSupabaseConfigured) {
                runCatchingLogged("read auth user during flush") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull()
            } else null

            val ops = pendingOpDao.getAll()
            for (op in ops) {
                if (activeUser == null) {
                    // Do not discard or push guest/unauthenticated mutations against Supabase UUID columns
                    continue
                }
                try {
                    when (op.opType) {
                        "UPSERT_MEDIA" -> {
                            val decoded = jsonCodec.decodeFromString<RemoteMediaItem>(op.payload)
                            val remote = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) {
                                decoded.copy(userId = activeUser.id)
                            } else decoded

                            val remoteRow = runCatchingLogged("fetch remote media_item ${remote.id} for LWW") {
                                NetworkModule.supabase.postgrest["media_items"].select {
                                    filter {
                                        eq("id", remote.id)
                                        eq("user_id", remote.userId)
                                        eq("media_type", remote.mediaType)
                                    }
                                }.decodeSingleOrNull<RemoteMediaItem>()
                            }.getOrNull()

                            val remoteTs = parseIsoToEpochMillis(remoteRow?.updatedAt)
                            val localTs = parseIsoToEpochMillis(op.enqueuedAt)
                            if (localTs >= remoteTs) {
                                NetworkModule.supabase.postgrest["media_items"].upsert(remote) {
                                    onConflict = "id,user_id,media_type"
                                }
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        "DELETE_MEDIA" -> {
                            val decoded = jsonCodec.decodeFromString<RemoteMediaItem>(op.payload)
                            val uid = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) activeUser.id else decoded.userId
                            NetworkModule.supabase.postgrest["media_items"].delete {
                                filter {
                                    eq("id", decoded.id)
                                    eq("user_id", uid)
                                    eq("media_type", decoded.mediaType)
                                }
                            }
                            runCatchingLogged("delete remote watched_episodes for media ${decoded.id}") {
                                NetworkModule.supabase.postgrest["watched_episodes"].delete {
                                    filter {
                                        eq("user_id", uid)
                                        eq("media_id", decoded.id)
                                        eq("media_type", decoded.mediaType)
                                    }
                                }
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        "UPSERT_EPISODE" -> {
                            val decoded = jsonCodec.decodeFromString<RemoteWatchedEpisode>(op.payload)
                            val remoteEp = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) {
                                decoded.copy(userId = activeUser.id)
                            } else decoded
                            NetworkModule.supabase.postgrest["watched_episodes"].upsert(remoteEp) {
                                onConflict = "user_id,media_id,media_type,season_number,episode_number"
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        "DELETE_EPISODE" -> {
                            val decoded = jsonCodec.decodeFromString<RemoteWatchedEpisode>(op.payload)
                            val uid = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) activeUser.id else decoded.userId
                            NetworkModule.supabase.postgrest["watched_episodes"].delete {
                                filter {
                                    eq("user_id", uid)
                                    eq("media_id", decoded.mediaId)
                                    eq("media_type", decoded.mediaType)
                                    eq("season_number", decoded.seasonNumber)
                                    eq("episode_number", decoded.episodeNumber)
                                }
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        "UPSERT_COLLECTION" -> {
                            val decoded = jsonCodec.decodeFromString<RemoteCollection>(op.payload)
                            val remote = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) {
                                decoded.copy(userId = activeUser.id)
                            } else decoded
                            val remoteRow = runCatchingLogged("fetch remote collection ${remote.id} for LWW") {
                                NetworkModule.supabase.postgrest["collections"].select {
                                    filter {
                                        eq("id", remote.id)
                                        eq("user_id", remote.userId)
                                    }
                                }.decodeSingleOrNull<RemoteCollection>()
                            }.getOrNull()
                            val remoteTs = parseIsoToEpochMillis(remoteRow?.updatedAt)
                            val localTs = parseIsoToEpochMillis(op.enqueuedAt)
                            if (remoteRow == null || localTs >= remoteTs) {
                                NetworkModule.supabase.postgrest["collections"].upsert(remote)
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        "DELETE_COLLECTION" -> {
                            val decoded = jsonCodec.decodeFromString<RemoteCollection>(op.payload)
                            val uid = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) activeUser.id else decoded.userId
                            NetworkModule.supabase.postgrest["collections"].delete {
                                filter {
                                    eq("id", decoded.id)
                                    eq("user_id", uid)
                                }
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        else -> {
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Flush op ${op.localId} failed: ${e.message}")
                }
            }
        } finally {
            val remaining = runCatchingLogged("count remaining pending ops") { pendingOpDao.count() }.getOrDefault(0)
            _syncState.update {
                it.copy(
                    isSyncing = false,
                    pendingOperationsCount = remaining,
                    lastSyncedAtMillis = System.currentTimeMillis()
                )
            }
        }

        flushedCount
    }

    // ── Supabase Auth & Preferences Metadata Sync ─────────────────────────────

    private fun friendlyAuthError(err: Throwable): Throwable {
        val raw = err.localizedMessage ?: err.message ?: "Authentication failed."
        val firstLine = raw.lineSequence().firstOrNull()?.trim().orEmpty()
        val cleaned = when {
            raw.contains("Invalid login credentials", ignoreCase = true) -> "Invalid email or password."
            raw.contains("User already registered", ignoreCase = true) -> "User already registered. Try signing in instead."
            raw.contains("Email not confirmed", ignoreCase = true) -> "Please confirm your email address before signing in."
            firstLine.isNotEmpty() -> firstLine
            else -> "Authentication failed."
        }
        return IllegalStateException(cleaned, err)
    }

    override suspend fun signIn(email: String, password: String): Result<String?> = withContext(Dispatchers.IO) {
        if (!NetworkModule.isSupabaseConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val cleanEmail = email.trim()
        runCatching {
            NetworkModule.supabase.auth.signInWith(Email) {
                this.email = cleanEmail
                this.password = password
            }
            val user = NetworkModule.supabase.auth.currentUserOrNull()
            _authEmail.value = user?.email ?: cleanEmail
            if (user != null) {
                lastSyncedUserId = user.id
                runCatchingLogged("applyRemoteUserMetadata on signIn") { applyRemoteUserMetadata(user) }
                runCatchingLogged("syncWithRemote on signIn") { syncWithRemote() }
                startRealtimeObservation()
            }
            _authEmail.value
        }.recoverCatching { throw friendlyAuthError(it) }
    }

    override suspend fun signUp(email: String, password: String): Result<String?> = withContext(Dispatchers.IO) {
        if (!NetworkModule.isSupabaseConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val cleanEmail = email.trim()
        runCatching {
            NetworkModule.supabase.auth.signUpWith(Email) {
                this.email = cleanEmail
                this.password = password
            }
            val user = NetworkModule.supabase.auth.currentUserOrNull()
            if (user != null) {
                lastSyncedUserId = user.id
                _authEmail.value = user.email ?: cleanEmail
                runCatchingLogged("syncWithRemote on signUp") { syncWithRemote() }
                startRealtimeObservation()
            }
            user?.email ?: cleanEmail
        }.recoverCatching { throw friendlyAuthError(it) }
    }

    override suspend fun signOut(): Unit = withContext(Dispatchers.IO) {
        isExplicitSignOut = true
        try {
            lastSyncedUserId = null
            stopRealtimeObservation()
                runCatchingLogged("signOut Supabase auth") {
                    if (NetworkModule.isSupabaseConfigured && enableBackgroundSync) {
                        NetworkModule.supabase.auth.signOut()
                    }
                }
            _authEmail.value = null
            resetToGuestState()
        } finally {
            isExplicitSignOut = false
        }
    }

    internal suspend fun resetToGuestState() = withContext(Dispatchers.IO) {
        runCatchingLogged("clear pending ops") { pendingOpDao.clearAll() }
        runCatchingLogged("clear watched episodes") { watchedEpisodeDao.deleteAllWatchedEpisodes() }
        runCatchingLogged("clear media items") { mediaItemDao.deleteAllMediaItems() }
        metadataStore.clearDiaryDates()
        refreshCatalogFromRoom()
        runCatchingLogged("reset custom collections") { themeStore.resetCustomCollectionsToStarter() }
        _customCollections.value = ThemePreferencesStore.defaultStarterCollections()
        _syncState.update { it.copy(pendingOperationsCount = 0) }
    }

    override suspend fun syncNow(): Result<Int> = withContext(Dispatchers.IO) {
        if (_syncState.value.isOfflineSimulated) {
            return@withContext Result.success(0)
        }
        runCatching {
            val flushed = flushPendingOperations()
            val user = if (NetworkModule.isSupabaseConfigured) {
                runCatchingLogged("read auth user during syncNow") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull()
            } else null
            if (user != null) {
                runCatchingLogged("syncCurrentPreferencesToSupabase during syncNow") { syncCurrentPreferencesToSupabase() }
                syncWithRemote()
            }
            _syncState.update { it.copy(lastSyncedAtMillis = System.currentTimeMillis()) }
            flushed
        }
    }

    override suspend fun syncUserPreferences(preferences: ThemePreferences) {
        withContext(Dispatchers.IO) {
            runCatchingLogged("syncUserPreferences") {
                syncCurrentPreferencesToSupabase(prefsOverride = preferences)
            }
        }
    }

    suspend fun addLikedTitle(title: String) {
        themeStore.addLikedTitle(title)
    }

    suspend fun addDislikedTitle(title: String) {
        themeStore.addDislikedTitle(title)
    }

    private suspend fun setCollectionsUserClearedFlag(cleared: Boolean) {
        if (!enableBackgroundSync || _syncState.value.isOfflineSimulated || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        val existingFlag = user.userMetadata?.get("collections_user_cleared")?.jsonPrimitive?.booleanOrNull == true
        if (existingFlag == cleared) return
        runCatchingLogged("update collections_user_cleared metadata") {
            val existingMeta = user.userMetadata
            val mergedMeta = buildJsonObject {
                existingMeta?.forEach { (k, v) -> put(k, v) }
                put("collections_user_cleared", cleared)
            }
            NetworkModule.supabase.auth.updateUser {
                data = mergedMeta
            }
        }
    }

    private suspend fun syncCurrentPreferencesToSupabase(
        prefsOverride: ThemePreferences? = null,
    ) {
        if (!enableBackgroundSync || _syncState.value.isOfflineSimulated || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        val prefs = prefsOverride ?: themeStore.getPreferencesSync()
        val diaryDates = metadataStore.diaryDatesIsoMap()
        val existingMeta = user.userMetadata

        val diaryJson = buildJsonObject {
            diaryDates.forEach { (k, v) -> put(k, v) }
        }

        val mergedMeta = buildJsonObject {
            existingMeta?.forEach { (k, v) -> put(k, v) }
            put("color_world", prefs.palette.name.lowercase())
            put("theme_mode", prefs.themeMode.name.lowercase())
            put("duotone_posters", prefs.duotonePosters)
            put("diary_dates", diaryJson)
        }

        NetworkModule.supabase.auth.updateUser {
            data = mergedMeta
        }
    }

    private suspend fun applyRemoteUserMetadata(user: UserInfo) {
        val meta = user.userMetadata ?: return
        val colorWorldRaw = meta["color_world"]?.jsonPrimitive?.contentOrNull
        if (!colorWorldRaw.isNullOrBlank()) {
            val palette = ExpressivePalette.entries.firstOrNull {
                it.name.equals(colorWorldRaw, ignoreCase = true)
            }
            if (palette != null) {
                themeStore.setPalette(palette)
            }
        }

        val themeModeRaw = meta["theme_mode"]?.jsonPrimitive?.contentOrNull
        if (!themeModeRaw.isNullOrBlank()) {
            val mode = ThemeMode.entries.firstOrNull {
                it.name.equals(themeModeRaw, ignoreCase = true)
            }
            if (mode != null) {
                themeStore.setThemeMode(mode)
            }
        }

        meta["duotone_posters"]?.jsonPrimitive?.booleanOrNull?.let { duotone ->
            themeStore.setDuotonePosters(duotone)
        }

        val remoteDiaryEl = meta["diary_dates"]
        if (remoteDiaryEl is JsonObject) {
            val dateMap = remoteDiaryEl.mapNotNull { (k, v) ->
                val str = v.jsonPrimitive.contentOrNull ?: return@mapNotNull null
                k to str
            }.toMap()
            metadataStore.mergeRemoteDiaryDates(dateMap)
        }
    }

    // ── Internal Sync & LWW Queue Helpers ─────────────────────────────────────

    private suspend fun syncMediaMutation(entity: MediaItemEntity) {
        if (!enableBackgroundSync || _syncState.value.isOfflineSimulated || !NetworkModule.isSupabaseConfigured) {
            if (_syncState.value.isOfflineSimulated) {
                enqueuePendingMutation("UPSERT_MEDIA", jsonCodec.encodeToString(entity.toRemote("guest_user")))
            }
            return
        }

        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull()
        if (user == null) {
            return
        }

        val remote = entity.toRemote(user.id)
        try {
            NetworkModule.supabase.postgrest["media_items"].upsert(remote) {
                onConflict = "id,user_id,media_type"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Supabase upsert failed, enqueueing to offline queue: ${e.message}")
            enqueuePendingMutation("UPSERT_MEDIA", jsonCodec.encodeToString(remote))
        }
    }

    private suspend fun syncMediaDelete(entity: MediaItemEntity) {
        if (_syncState.value.isOfflineSimulated) {
            enqueuePendingMutation("DELETE_MEDIA", jsonCodec.encodeToString(entity.toRemote("guest_user")))
            return
        }
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        val remoteStub = entity.toRemote(user.id)
        try {
            NetworkModule.supabase.postgrest["media_items"].delete {
                filter {
                    eq("id", entity.id)
                    eq("user_id", user.id)
                    eq("media_type", entity.mediaType)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Supabase delete failed, enqueueing DELETE_MEDIA: ${e.message}")
            enqueuePendingMutation("DELETE_MEDIA", jsonCodec.encodeToString(remoteStub))
        }
    }

    private suspend fun syncCollectionUpsert(collection: CustomCollection) {
        if (_syncState.value.isOfflineSimulated) {
            enqueuePendingMutation("UPSERT_COLLECTION", jsonCodec.encodeToString(collection.toRemote("guest_user")))
            return
        }
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        val remote = collection.toRemote(user.id)
        try {
            NetworkModule.supabase.postgrest["collections"].upsert(remote)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Supabase collections upsert failed, enqueueing: ${e.message}")
            enqueuePendingMutation("UPSERT_COLLECTION", jsonCodec.encodeToString(remote))
        }
    }

    private suspend fun syncCollectionDelete(collectionId: String) {
        val stub = RemoteCollection(id = collectionId, userId = "guest_user", name = "")
        if (_syncState.value.isOfflineSimulated) {
            enqueuePendingMutation("DELETE_COLLECTION", jsonCodec.encodeToString(stub))
            return
        }
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        try {
            NetworkModule.supabase.postgrest["collections"].delete {
                filter {
                    eq("id", collectionId)
                    eq("user_id", user.id)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Supabase collections delete failed, enqueueing: ${e.message}")
            enqueuePendingMutation("DELETE_COLLECTION", jsonCodec.encodeToString(stub.copy(userId = user.id)))
        }
    }

    private suspend fun syncEpisodesUpsert(episodes: List<WatchedEpisodeEntity>) {
        if (episodes.isEmpty()) return
        if (_syncState.value.isOfflineSimulated) {
            episodes.forEach { ep ->
                enqueuePendingMutation("UPSERT_EPISODE", jsonCodec.encodeToString(ep.toRemote("guest_user")))
            }
            return
        }
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        val remoteRows = episodes.map { it.toRemote(user.id) }
        try {
            NetworkModule.supabase.postgrest["watched_episodes"].upsert(remoteRows) {
                onConflict = "user_id,media_id,media_type,season_number,episode_number"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Supabase watched_episodes upsert failed, enqueueing: ${e.message}")
            remoteRows.forEach { ep ->
                enqueuePendingMutation("UPSERT_EPISODE", jsonCodec.encodeToString(ep))
            }
        }
    }

    private suspend fun syncEpisodeDelete(
        mediaId: Int,
        mediaType: String,
        seasonNumber: Int,
        episodeNumber: Int,
    ) {
        val stub = RemoteWatchedEpisode(
            mediaId = mediaId,
            userId = "guest_user",
            mediaType = mediaType,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
        )
        if (_syncState.value.isOfflineSimulated) {
            enqueuePendingMutation("DELETE_EPISODE", jsonCodec.encodeToString(stub))
            return
        }
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        try {
            NetworkModule.supabase.postgrest["watched_episodes"].delete {
                filter {
                    eq("user_id", user.id)
                    eq("media_id", mediaId)
                    eq("media_type", mediaType)
                    eq("season_number", seasonNumber)
                    eq("episode_number", episodeNumber)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Supabase watched_episodes delete failed, enqueueing: ${e.message}")
            enqueuePendingMutation("DELETE_EPISODE", jsonCodec.encodeToString(stub.copy(userId = user.id)))
        }
    }

    private suspend fun ensurePriorWatchedEpisodesInRoom(
        item: MediaItem,
        numericId: Int,
        mTypeString: String,
        nowIso: String,
    ) {
        val existingWatched = watchedEpisodeDao.getWatchedEpisodesForMediaSync(numericId, mTypeString)
        if (existingWatched.isEmpty()) {
            val priorWatched = item.seasons.flatMap { season ->
                season.episodes.filter { it.watched }.map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = numericId,
                        mediaType = mTypeString,
                        seasonNumber = season.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = ep.watchedAtMillis?.let { Instant.ofEpochMilli(it).toString() } ?: nowIso
                    )
                }
            }
            if (priorWatched.isNotEmpty()) {
                watchedEpisodeDao.insertWatchedEpisodes(priorWatched)
            }
        }
    }

    private suspend fun enqueuePendingMutation(opType: String, payload: String) {
        pendingOpDao.enqueue(
            PendingOpEntity(
                opType = opType,
                payload = payload
            )
        )
        val count = runCatchingLogged("count pending ops after enqueue") { pendingOpDao.count() }.getOrDefault(0)
        _syncState.update { it.copy(pendingOperationsCount = count) }
    }

    private fun refreshPendingOpsCount() {
        scope.launch {
            val count = runCatchingLogged("refresh pending ops count") { pendingOpDao.count() }.getOrDefault(0)
            _syncState.update { it.copy(pendingOperationsCount = count) }
        }
    }

    private suspend fun syncWithRemote() = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            if (!NetworkModule.isSupabaseConfigured || _syncState.value.isOfflineSimulated) return@withContext
            val user = runCatchingLogged("read auth user for syncWithRemote") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return@withContext

            // Flush pending local edits before downloading authoritative remote snapshot
            flushPendingOperations()

            val remoteItems = runCatchingLogged("fetch remote media_items") {
                NetworkModule.supabase.postgrest["media_items"].select {
                    filter { eq("user_id", user.id) }
                }.decodeList<RemoteMediaItem>()
            }.getOrNull() ?: return@withContext

            val remoteEpisodes = runCatchingLogged("fetch remote watched_episodes") {
                NetworkModule.supabase.postgrest["watched_episodes"].select {
                    filter { eq("user_id", user.id) }
                }.decodeList<RemoteWatchedEpisode>()
            }.getOrNull()

            var remoteCollections = runCatchingLogged("fetch remote collections") {
                NetworkModule.supabase.postgrest["collections"].select {
                    filter { eq("user_id", user.id) }
                }.decodeList<RemoteCollection>()
            }.getOrNull()

            if (remoteCollections != null && remoteCollections.isEmpty()) {
                val userCleared = user.userMetadata?.get("collections_user_cleared")?.jsonPrimitive?.booleanOrNull == true
                val hasPendingColDeletes = runCatchingLogged("check pending collection deletes") {
                    pendingOpDao.getAll().any { it.opType == "DELETE_COLLECTION" }
                }.getOrDefault(false)
                if (!userCleared && !hasPendingColDeletes) {
                    val now = System.currentTimeMillis()
                    val starterRemote = ThemePreferencesStore.defaultStarterCollections().map {
                        it.copy(updatedAtMillis = now).toRemote(user.id)
                    }
                    runCatchingLogged("seed remote starter collections") {
                        NetworkModule.supabase.postgrest["collections"].upsert(starterRemote)
                    }.onSuccess {
                        remoteCollections = starterRemote
                    }
                }
            }

            reconcileWithRemoteSnapshot(
                remoteItems = remoteItems,
                remoteEpisodes = remoteEpisodes,
                remoteCollections = remoteCollections,
            )
        }
    }

    internal suspend fun reconcileWithRemoteSnapshot(
        remoteItems: List<RemoteMediaItem>,
        remoteEpisodes: List<RemoteWatchedEpisode>?,
        remoteCollections: List<RemoteCollection>?,
    ) = withContext(Dispatchers.IO) {
        val pendingOps = runCatchingLogged("read pending ops for reconcile") { pendingOpDao.getAll() }.getOrDefault(emptyList())
        val pendingUpsertMediaKeys = mutableSetOf<String>()
        val pendingDeleteMediaKeys = mutableSetOf<String>()
        val pendingUpsertEpisodeKeys = mutableSetOf<String>()
        val pendingDeleteEpisodeKeys = mutableSetOf<String>()
        val pendingUpsertCollections = linkedMapOf<String, Pair<CustomCollection, Long>>()
        val pendingDeleteCollectionIds = mutableSetOf<String>()

        pendingOps.forEach { op ->
            when (op.opType) {
                "UPSERT_MEDIA" -> runCatchingLogged("decode pending UPSERT_MEDIA ${op.localId}") { jsonCodec.decodeFromString<RemoteMediaItem>(op.payload) }.getOrNull()?.let {
                    pendingUpsertMediaKeys.add("${it.id}_${it.mediaType}")
                }
                "DELETE_MEDIA" -> runCatchingLogged("decode pending DELETE_MEDIA ${op.localId}") { jsonCodec.decodeFromString<RemoteMediaItem>(op.payload) }.getOrNull()?.let {
                    pendingDeleteMediaKeys.add("${it.id}_${it.mediaType}")
                }
                "UPSERT_EPISODE" -> runCatchingLogged("decode pending UPSERT_EPISODE ${op.localId}") { jsonCodec.decodeFromString<RemoteWatchedEpisode>(op.payload) }.getOrNull()?.let {
                    pendingUpsertEpisodeKeys.add("${it.mediaId}_${it.mediaType}_${it.seasonNumber}_${it.episodeNumber}")
                    pendingUpsertMediaKeys.add("${it.mediaId}_${it.mediaType}")
                }
                "DELETE_EPISODE" -> runCatchingLogged("decode pending DELETE_EPISODE ${op.localId}") { jsonCodec.decodeFromString<RemoteWatchedEpisode>(op.payload) }.getOrNull()?.let {
                    pendingDeleteEpisodeKeys.add("${it.mediaId}_${it.mediaType}_${it.seasonNumber}_${it.episodeNumber}")
                    pendingUpsertMediaKeys.add("${it.mediaId}_${it.mediaType}")
                }
                "UPSERT_COLLECTION" -> runCatchingLogged("decode pending UPSERT_COLLECTION ${op.localId}") { jsonCodec.decodeFromString<RemoteCollection>(op.payload) }.getOrNull()?.let {
                    val ts = parseIsoToEpochMillis(op.enqueuedAt).takeIf { t -> t > 0L } ?: parseIsoToEpochMillis(it.updatedAt)
                    pendingUpsertCollections[it.id] = it.toCustomCollection() to ts
                    pendingDeleteCollectionIds.remove(it.id)
                }
                "DELETE_COLLECTION" -> runCatchingLogged("decode pending DELETE_COLLECTION ${op.localId}") { jsonCodec.decodeFromString<RemoteCollection>(op.payload) }.getOrNull()?.let {
                    pendingDeleteCollectionIds.add(it.id)
                    pendingUpsertCollections.remove(it.id)
                }
            }
        }

        val allPendingMediaKeys = pendingUpsertMediaKeys + pendingDeleteMediaKeys
        val remoteMediaKeys = remoteItems.map { "${it.id}_${it.mediaType}" }.toSet()

        val localItems = mediaItemDao.getAllMediaItemsSync()
        val localMap = localItems.associateBy { "${it.id}_${it.mediaType}" }

        // 1. Insert/update authoritative remote media_items
        remoteItems.forEach { remote ->
            val key = "${remote.id}_${remote.mediaType}"
            if (key in pendingDeleteMediaKeys) return@forEach
            val local = localMap[key]
            val remoteTs = parseIsoToEpochMillis(remote.updatedAt)
            val localTs = parseIsoToEpochMillis(local?.updatedAt)
            val shouldApply = local == null ||
                (key !in pendingUpsertMediaKeys && (remoteTs >= localTs || localTs <= GUEST_SEED_EPOCH_MS))
            if (shouldApply) {
                mediaItemDao.insertMediaItem(remote.toEntity())
            }
        }

        // 2. Reconcile deletions: delete local media_items not in Supabase (unless pending in pendingOpDao)
        localItems.forEach { local ->
            val key = "${local.id}_${local.mediaType}"
            if (key !in remoteMediaKeys && key !in allPendingMediaKeys) {
                watchedEpisodeDao.deleteAllForMedia(local.id, local.mediaType)
                mediaItemDao.deleteMediaItem(local.id, local.mediaType)
            }
        }

        // 3. Reconcile watched_episodes safely after media_items (satisfying Foreign Key)
        if (remoteEpisodes != null) {
            val validMediaKeys = mediaItemDao.getAllMediaItemsSync()
                .map { "${it.id}_${it.mediaType}" }
                .toSet()
            val remoteEpKeys = remoteEpisodes.map {
                "${it.mediaId}_${it.mediaType}_${it.seasonNumber}_${it.episodeNumber}"
            }.toSet()

            val validEntities = remoteEpisodes
                .filter { ep ->
                    val mediaKey = "${ep.mediaId}_${ep.mediaType}"
                    val epKey = "${ep.mediaId}_${ep.mediaType}_${ep.seasonNumber}_${ep.episodeNumber}"
                    mediaKey in validMediaKeys && epKey !in pendingDeleteEpisodeKeys
                }
                .map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = ep.mediaId,
                        mediaType = ep.mediaType,
                        seasonNumber = ep.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = ep.watchedAt,
                    )
                }
            if (validEntities.isNotEmpty()) {
                runCatchingLogged("insert reconciled watched episodes") { watchedEpisodeDao.insertWatchedEpisodes(validEntities) }
            }

            val allPendingEpKeys = pendingUpsertEpisodeKeys + pendingDeleteEpisodeKeys
            val localEpisodes = watchedEpisodeDao.getAllWatchedEpisodesSync()
            localEpisodes.forEach { localEp ->
                val epKey = "${localEp.mediaId}_${localEp.mediaType}_${localEp.seasonNumber}_${localEp.episodeNumber}"
                val mediaKey = "${localEp.mediaId}_${localEp.mediaType}"
                if (epKey !in remoteEpKeys && epKey !in allPendingEpKeys && mediaKey !in allPendingMediaKeys) {
                    watchedEpisodeDao.deleteWatchedEpisode(
                        localEp.mediaId,
                        localEp.mediaType,
                        localEp.seasonNumber,
                        localEp.episodeNumber,
                    )
                }
            }
        }

        // 4. Reconcile public.collections (Cloud-First; do not mix starter guest collections when signed in)
        if (remoteCollections != null) {
            val byId = linkedMapOf<String, CustomCollection>()
            remoteCollections.forEach { remoteCol ->
                if (remoteCol.id !in pendingDeleteCollectionIds) {
                    byId[remoteCol.id] = remoteCol.toCustomCollection()
                }
            }
            pendingUpsertCollections.forEach { (id, pair) ->
                val (pendingCol, pendingTs) = pair
                val existing = byId[id]
                if (existing == null || pendingTs >= existing.updatedAtMillis) {
                    byId[id] = pendingCol
                }
            }
            val reconciledCollections = byId.values.toList()
            _customCollections.value = reconciledCollections
            themeStore.setCustomCollections(reconciledCollections)
        }

        refreshCatalogFromRoom()
    }

    private suspend fun reconcileWatchedEpisodesFromRemote(userId: String) {
        val remoteEpisodes = runCatchingLogged("fetch remote watched_episodes for reconcile") {
            NetworkModule.supabase.postgrest["watched_episodes"].select {
                filter { eq("user_id", userId) }
            }.decodeList<RemoteWatchedEpisode>()
        }.getOrNull() ?: return

        val validMediaKeys = mediaItemDao.getAllMediaItemsSync()
            .map { "${it.id}_${it.mediaType}" }
            .toSet()
        val remoteEpKeys = remoteEpisodes.map {
            "${it.mediaId}_${it.mediaType}_${it.seasonNumber}_${it.episodeNumber}"
        }.toSet()

        val validEntities = remoteEpisodes
            .filter { "${it.mediaId}_${it.mediaType}" in validMediaKeys }
            .map { ep ->
                WatchedEpisodeEntity(
                    mediaId = ep.mediaId,
                    mediaType = ep.mediaType,
                    seasonNumber = ep.seasonNumber,
                    episodeNumber = ep.episodeNumber,
                    watchedAt = ep.watchedAt,
                )
            }
        if (validEntities.isNotEmpty()) {
            runCatchingLogged("insert watched episodes from remote") { watchedEpisodeDao.insertWatchedEpisodes(validEntities) }
        }
        watchedEpisodeDao.getAllWatchedEpisodesSync().forEach { localEp ->
            val epKey = "${localEp.mediaId}_${localEp.mediaType}_${localEp.seasonNumber}_${localEp.episodeNumber}"
            if (epKey !in remoteEpKeys) {
                watchedEpisodeDao.deleteWatchedEpisode(
                    localEp.mediaId,
                    localEp.mediaType,
                    localEp.seasonNumber,
                    localEp.episodeNumber,
                )
            }
        }
    }

    private suspend fun syncCollectionsFromRemote(userId: String) {
        val remoteCollections = runCatchingLogged("fetch remote collections for sync") {
            NetworkModule.supabase.postgrest["collections"].select {
                filter { eq("user_id", userId) }
            }.decodeList<RemoteCollection>()
        }.getOrNull() ?: return
        val mapped = remoteCollections.map { it.toCustomCollection() }
        _customCollections.value = mapped
        themeStore.setCustomCollections(mapped)
    }

    private fun startRealtimeObservation() {
        realtimeJob?.cancel()
        realtimeJob = scope.launch {
            observeRealtimeChanges()
        }
    }

    private fun stopRealtimeObservation() {
        realtimeJob?.cancel()
        realtimeJob = null
        val ch = activeRealtimeChannel
        activeRealtimeChannel = null
        if (ch != null) {
            scope.launch {
                runCatchingLogged("unsubscribe realtime channel") { ch.unsubscribe() }
            }
        }
    }

    private suspend fun observeRealtimeChanges() {
        try {
            if (!NetworkModule.isSupabaseConfigured) return
            val user = runCatchingLogged("read realtime auth user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
            activeRealtimeChannel?.let { old -> runCatchingLogged("unsubscribe previous realtime channel") { old.unsubscribe() } }

            val channel = NetworkModule.supabase.channel("loopa_realtime_${user.id.take(8)}")
            activeRealtimeChannel = channel

            val mediaFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "media_items"
                filter("user_id", FilterOperator.EQ, user.id)
            }
            val episodeFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "watched_episodes"
                filter("user_id", FilterOperator.EQ, user.id)
            }
            val collectionsFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "collections"
                filter("user_id", FilterOperator.EQ, user.id)
            }

            runCatchingLogged("connect Supabase realtime") { NetworkModule.supabase.realtime.connect() }
            coroutineScope {
                launch { mediaFlow.collect { action -> handleMediaRealtimeAction(user.id, action) } }
                launch { episodeFlow.collect { action -> handleEpisodeRealtimeAction(user.id, action) } }
                launch { collectionsFlow.collect { action -> handleCollectionRealtimeAction(user.id, action) } }
                channel.subscribe()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Realtime observation notice: ${e.message}")
        }
    }

    private suspend fun handleMediaRealtimeAction(userId: String, action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val record = if (action is PostgresAction.Insert) action.record else (action as PostgresAction.Update).record
                val remote = runCatchingLogged("decode realtime media_items record") {
                    jsonCodec.decodeFromJsonElement(RemoteMediaItem.serializer(), record)
                }.getOrNull()
                if (remote != null && remote.userId == userId) {
                    mediaItemDao.insertMediaItem(remote.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord.intField("id")
                val mediaType = action.oldRecord.stringField("media_type")
                if (id != null && !mediaType.isNullOrBlank()) {
                    watchedEpisodeDao.deleteAllForMedia(id, mediaType)
                    mediaItemDao.deleteMediaItem(id, mediaType)
                } else {
                    runCatchingLogged("syncWithRemote after realtime delete") { syncWithRemote() }
                }
            }
            else -> Unit
        }
    }

    private suspend fun handleEpisodeRealtimeAction(userId: String, action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val record = if (action is PostgresAction.Insert) action.record else (action as PostgresAction.Update).record
                val mediaId = record.intField("media_id")
                val mediaType = record.stringField("media_type")
                val seasonNumber = record.intField("season_number")
                val episodeNumber = record.intField("episode_number")
                val watchedAt = record.stringField("watched_at") ?: Instant.now().toString()
                if (mediaId != null && !mediaType.isNullOrBlank() && seasonNumber != null && episodeNumber != null) {
                    ensureParentMediaItemExistsInRoom(userId, mediaId, mediaType)
                    if (mediaItemDao.getMediaItem(mediaId, mediaType) != null) {
                        watchedEpisodeDao.insertWatchedEpisode(
                            WatchedEpisodeEntity(
                                mediaId = mediaId,
                                mediaType = mediaType,
                                seasonNumber = seasonNumber,
                                episodeNumber = episodeNumber,
                                watchedAt = watchedAt,
                            )
                        )
                        updateCurrentEpisodeCountInRoom(mediaId, mediaType)
                    }
                } else {
                    reconcileWatchedEpisodesFromRemote(userId)
                }
            }
            is PostgresAction.Delete -> {
                val old = action.oldRecord
                val mediaId = old.intField("media_id")
                val mediaType = old.stringField("media_type")
                val seasonNumber = old.intField("season_number")
                val episodeNumber = old.intField("episode_number")
                if (mediaId != null && !mediaType.isNullOrBlank() && seasonNumber != null && episodeNumber != null) {
                    watchedEpisodeDao.deleteWatchedEpisode(mediaId, mediaType, seasonNumber, episodeNumber)
                    updateCurrentEpisodeCountInRoom(mediaId, mediaType)
                } else {
                    reconcileWatchedEpisodesFromRemote(userId)
                }
            }
            else -> Unit
        }
    }

    private suspend fun handleCollectionRealtimeAction(userId: String, action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val record = if (action is PostgresAction.Insert) action.record else (action as PostgresAction.Update).record
                val colId = record.stringField("id")
                if (!colId.isNullOrBlank()) {
                    val remote = runCatchingLogged("fetch realtime collection $colId") {
                        NetworkModule.supabase.postgrest["collections"].select {
                            filter {
                                eq("id", colId)
                                eq("user_id", userId)
                            }
                        }.decodeSingleOrNull<RemoteCollection>()
                    }.getOrNull() ?: parseRemoteCollectionFromRecord(record, userId)
                    if (remote != null) {
                        val mapped = remote.toCustomCollection()
                        val next = _customCollections.value.let { existing ->
                            if (existing.any { it.id == mapped.id }) {
                                existing.map { if (it.id == mapped.id) mapped else it }
                            } else {
                                listOf(mapped) + existing
                            }
                        }
                        _customCollections.value = next
                        themeStore.setCustomCollections(next)
                    }
                } else {
                    syncCollectionsFromRemote(userId)
                }
            }
            is PostgresAction.Delete -> {
                val colId = action.oldRecord.stringField("id")
                if (!colId.isNullOrBlank()) {
                    val next = _customCollections.value.filterNot { it.id == colId }
                    _customCollections.value = next
                    themeStore.setCustomCollections(next)
                } else {
                    syncCollectionsFromRemote(userId)
                }
            }
            else -> Unit
        }
    }

    private suspend fun ensureParentMediaItemExistsInRoom(userId: String, mediaId: Int, mediaType: String) {
        if (mediaItemDao.getMediaItem(mediaId, mediaType) != null) return
        val remoteParent = runCatchingLogged("fetch parent media_item $mediaId") {
            NetworkModule.supabase.postgrest["media_items"].select {
                filter {
                    eq("id", mediaId)
                    eq("user_id", userId)
                    eq("media_type", mediaType)
                }
            }.decodeSingleOrNull<RemoteMediaItem>()
        }.getOrNull()
        if (remoteParent != null) {
            mediaItemDao.insertMediaItem(remoteParent.toEntity())
        }
    }

    private suspend fun updateCurrentEpisodeCountInRoom(mediaId: Int, mediaType: String) {
        val existing = mediaItemDao.getMediaItem(mediaId, mediaType) ?: return
        val count = watchedEpisodeDao.countWatchedForMedia(mediaId, mediaType)
        if (existing.currentEpisode != count) {
            mediaItemDao.insertMediaItem(existing.copy(currentEpisode = count))
        }
    }

    private fun JsonObject.intField(key: String): Int? =
        this[key]?.jsonPrimitive?.intOrNull
            ?: this[key]?.jsonPrimitive?.doubleOrNull?.toInt()
            ?: this[key]?.jsonPrimitive?.contentOrNull?.toIntOrNull()

    private fun JsonObject.stringField(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull

    private fun parseRemoteCollectionFromRecord(record: JsonObject, fallbackUserId: String): RemoteCollection? {
        val id = record.stringField("id") ?: return null
        val name = record.stringField("name") ?: "Collection"
        val emoji = record.stringField("emoji") ?: "clapper"
        val accentIndex = record.intField("accent_index") ?: 0
        val userId = record.stringField("user_id") ?: fallbackUserId
        val updatedAt = record.stringField("updated_at")
        val mediaIdsEl = record["media_ids"]
        val mediaIds = when (mediaIdsEl) {
            is JsonArray -> mediaIdsEl.mapNotNull { it.jsonPrimitive.contentOrNull }
            is JsonPrimitive -> mediaIdsEl.contentOrNull
                ?.trim()
                ?.removePrefix("{")
                ?.removeSuffix("}")
                ?.split(",")
                ?.map { it.trim().trim('"') }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
            else -> emptyList()
        }
        return RemoteCollection(
            id = id,
            userId = userId,
            name = name,
            emoji = emoji,
            accentIndex = accentIndex,
            mediaIds = mediaIds,
            updatedAt = updatedAt,
        )
    }

    // ── Entity / Model Conversion Mappings & Helpers ──────────────────────────

    private fun resolveNumericId(mediaId: String): Int =
        mediaId.substringAfterLast('_').toIntOrNull()?.takeIf { it > 0 }
            ?: (mediaId.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)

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

    private fun parseIsoToEpochMillis(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        return runCatching { OffsetDateTime.parse(iso).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull()
            ?: 0L
    }

    private fun MediaItemEntity.toMediaItem(watchedEpisodes: List<WatchedEpisodeEntity> = emptyList()): MediaItem {
        val mType = when (mediaType.lowercase()) {
            "movie" -> MediaType.MOVIE
            "tv" -> MediaType.TV
            "anime" -> MediaType.ANIME
            else -> MediaType.MOVIE
        }
        val wStatus = when (listName.lowercase()) {
            "watching" -> WatchStatus.WATCHING
            "completed", "watched" -> WatchStatus.COMPLETED
            "plan to watch", "plan_to_watch", "want to watch" -> WatchStatus.PLAN_TO_WATCH
            "on hold", "on_hold" -> WatchStatus.ON_HOLD
            "dropped" -> WatchStatus.DROPPED
            else -> WatchStatus.NONE
        }

        val stableId = progressBackup?.takeIf { it.isNotBlank() } ?: "${mediaType}_$id"
        val sidecar = metadataStore.get(stableId) ?: metadataStore.get("${mediaType}_$id")
        val year = date?.take(4)?.toIntOrNull() ?: 2024
        val genreList = genres?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
        val watchedSet = watchedEpisodes.map { it.seasonNumber to it.episodeNumber }.toSet()
        val watchedAtMap = watchedEpisodes.associate {
            (it.seasonNumber to it.episodeNumber) to parseIsoToEpochMillis(it.watchedAt)
        }

        val builtSeasons = when {
            mType == MediaType.MOVIE -> emptyList()
            !sidecar?.seasonTemplates.isNullOrEmpty() -> {
                metadataStore.buildSeasonsFromTemplates(
                    mediaId = stableId,
                    templates = sidecar!!.seasonTemplates!!,
                    watchedSet = watchedSet,
                    watchedAtMap = watchedAtMap,
                    fallbackTotalWatched = currentEpisode,
                )
            }
            else -> {
                val maxWatchedSeason = watchedEpisodes.maxOfOrNull { it.seasonNumber } ?: 1
                val sCount = maxOf(if (totalSeasons > 0) totalSeasons else 1, maxWatchedSeason)
                val maxWatchedEp = watchedEpisodes.maxOfOrNull { it.episodeNumber } ?: 0
                val epCount = if (totalEpisodes > 0) totalEpisodes else maxOf(currentEpisode, maxWatchedEp, 1)
                val epsPerSeason = (epCount / sCount).coerceAtLeast(1)
                var cumulativeIdx = 0

                (1..sCount).map { sNum ->
                    val seasonEps = if (sNum == sCount) (epCount - (sCount - 1) * epsPerSeason).coerceAtLeast(1) else epsPerSeason
                    val epList = (1..seasonEps).map { epNum ->
                        cumulativeIdx++
                        val key = sNum to epNum
                        val isWatched = if (watchedSet.isNotEmpty()) {
                            watchedSet.contains(key)
                        } else {
                            cumulativeIdx <= currentEpisode
                        }
                        Episode(
                            id = "${mediaType}_${id}_s${sNum}_e${epNum}",
                            seasonNumber = sNum,
                            episodeNumber = epNum,
                            title = "Episode $epNum",
                            runtimeMinutes = runtime ?: 24,
                            synopsis = "Season $sNum Episode $epNum",
                            watched = isWatched,
                            watchedAtMillis = watchedAtMap[key],
                        )
                    }
                    Season(seasonNumber = sNum, episodes = epList)
                }
            }
        }

        val resolvedArtwork = sidecar?.artworkKey?.let { key ->
            runCatching { ArtworkKey.valueOf(key) }.getOrNull()
        } ?: when (mType) {
            MediaType.MOVIE -> ArtworkKey.POSTER_ODYSSEY
            MediaType.TV -> ArtworkKey.POSTER_THRILLER
            MediaType.ANIME -> ArtworkKey.POSTER_ANIME
        }

        return MediaItem(
            id = stableId,
            title = title,
            mediaType = mType,
            releaseYear = year,
            creator = directorStudio ?: "Creator",
            genres = genreList,
            synopsis = sidecar?.synopsis?.takeIf { it.isNotBlank() }
                ?: personalNotes?.takeIf { it.isNotBlank() }
                ?: "Tracked in Loopa library.",
            runtimeMinutes = runtime ?: if (mType == MediaType.MOVIE) 120 else 24,
            communityScore = score ?: 8.0,
            userRating = userRating,
            watchStatus = wStatus,
            seasons = builtSeasons,
            personalNotes = personalNotes ?: "",
            artworkKey = resolvedArtwork,
            remotePosterUrl = imageUrl,
            remoteBackdropUrl = sidecar?.remoteBackdropUrl,
            aiMatchPercent = sidecar?.aiMatchPercent ?: 90,
            aiReasoning = sidecar?.aiReasoning ?: "Matches your ${mType.name.lowercase()} preferences.",
            vibeTags = sidecar?.vibeTags ?: genreList,
            accentTintIndex = (id % 5).absoluteValue,
            updatedAtMillis = parseIsoToEpochMillis(updatedAt).takeIf { it > 0L } ?: System.currentTimeMillis(),
            watchedDateMillis = sidecar?.watchedDateMillis,
            totalSeasons = if (mType == MediaType.MOVIE) 0 else maxOf(totalSeasons, builtSeasons.size),
            provider = sidecar?.provider,
        )
    }

    private fun MediaItem.toEntity(): MediaItemEntity {
        val numericId = resolveNumericId(id)
        val mTypeString = mediaType.name.lowercase()
        val sCount = maxOf(seasons.size, totalSeasons)
        val epCount = totalEpisodes
        val currEp = seasons.sumOf { s -> s.episodes.count { it.watched } }
        val currSeason = seasons.firstOrNull { s -> s.episodes.any { !it.watched } }?.seasonNumber
            ?: seasons.lastOrNull()?.seasonNumber ?: 1
        val isoTimestamp = runCatching { Instant.ofEpochMilli(updatedAtMillis).toString() }.getOrDefault(Instant.now().toString())

        return MediaItemEntity(
            id = numericId,
            title = title,
            imageUrl = remotePosterUrl,
            date = "$releaseYear-01-01",
            score = communityScore,
            listName = statusToListName(watchStatus),
            mediaType = mTypeString,
            currentSeason = currSeason,
            currentEpisode = currEp,
            totalEpisodes = epCount,
            totalSeasons = sCount,
            progressBackup = id,
            userRating = userRating,
            personalNotes = personalNotes.ifBlank { null },
            runtime = runtimeMinutes,
            genres = genres.joinToString(","),
            directorStudio = creator,
            updatedAt = isoTimestamp
        )
    }

    private fun MediaItemEntity.toRemote(userId: String): RemoteMediaItem = RemoteMediaItem(
        id = id,
        userId = userId,
        title = title,
        imageUrl = imageUrl,
        date = date,
        score = score,
        listName = listName,
        mediaType = mediaType,
        currentSeason = currentSeason,
        currentEpisode = currentEpisode,
        totalEpisodes = totalEpisodes,
        totalSeasons = totalSeasons,
        progressString = progressString,
        userRating = userRating,
        personalNotes = personalNotes,
        runtime = runtime,
        genres = genres,
        directorStudio = directorStudio,
        progressBackup = progressBackup,
        updatedAt = updatedAt ?: Instant.now().toString()
    )

    private fun RemoteMediaItem.toEntity(): MediaItemEntity = MediaItemEntity(
        id = id,
        title = title,
        imageUrl = imageUrl,
        date = date,
        score = score,
        listName = listName,
        mediaType = mediaType,
        currentSeason = currentSeason,
        currentEpisode = currentEpisode,
        totalEpisodes = totalEpisodes,
        totalSeasons = totalSeasons,
        progressString = progressString,
        userRating = userRating,
        personalNotes = personalNotes,
        runtime = runtime,
        genres = genres,
        directorStudio = directorStudio,
        progressBackup = progressBackup,
        updatedAt = updatedAt
    )

    private fun WatchedEpisodeEntity.toRemote(userId: String): RemoteWatchedEpisode = RemoteWatchedEpisode(
        mediaId = mediaId,
        userId = userId,
        mediaType = mediaType,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        watchedAt = watchedAt,
        updatedAt = Instant.now().toString(),
    )

    private fun RemoteCollection.toCustomCollection(): CustomCollection = CustomCollection(
        id = id,
        name = name.ifBlank { "Collection" },
        emoji = emoji.ifBlank { "clapper" },
        accentIndex = accentIndex,
        mediaIds = mediaIds.distinct(),
        updatedAtMillis = parseIsoToEpochMillis(updatedAt).takeIf { it > 0L } ?: System.currentTimeMillis(),
    )

    private fun CustomCollection.toRemote(userId: String): RemoteCollection = RemoteCollection(
        id = id,
        userId = userId,
        name = name,
        emoji = emoji,
        accentIndex = accentIndex,
        mediaIds = mediaIds.distinct(),
        updatedAt = runCatching { Instant.ofEpochMilli(updatedAtMillis).toString() }.getOrDefault(Instant.now().toString()),
    )

    private fun statusToListName(status: WatchStatus): String = when (status) {
        WatchStatus.WATCHING -> "Watching"
        WatchStatus.COMPLETED -> "Completed"
        WatchStatus.PLAN_TO_WATCH -> "Plan to Watch"
        WatchStatus.ON_HOLD -> "On Hold"
        WatchStatus.DROPPED -> "Dropped"
        WatchStatus.NONE -> "None"
    }

    companion object {
        fun isRobolectricEnvironment(): Boolean =
            android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
                runCatching { Class.forName("org.robolectric.Robolectric") }.isSuccess
    }
}
