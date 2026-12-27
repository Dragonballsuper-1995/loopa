package com.loopa.data

import android.content.Context
import com.loopa.db.AppDatabase
import com.loopa.db.DatabaseProvider
import com.loopa.model.AiSearchMatch
import com.loopa.model.CustomCollection
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.RemoteCollection
import com.loopa.model.RemoteMediaItem
import com.loopa.model.RemoteWatchedEpisode
import com.loopa.model.SyncQueueState
import com.loopa.model.ThemePreferences
import com.loopa.model.WatchStatus
import com.loopa.network.LoopaApiService
import com.loopa.network.NetworkModule
import com.loopa.network.TmdbApiService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow

/**
 * Production backend facade delegating to:
 * - [CatalogSearchRepository]: TMDB/AniList/Jikan/Kitsu/AI Vibe search, details hydration & ranking
 * - [LibraryRepository]: Room CRUD, collections, watched episodes, ratings, notes & diary dates
 * - [CloudSyncRepository]: Supabase sync, `PendingOp` LWW queue, auth/session & Realtime hooks
 */
class LoopaProductionRepository(
    context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    database: AppDatabase = DatabaseProvider.getDatabase(context),
    private val themeStore: ThemePreferencesStore = ThemePreferencesStore(context),
    loopaApi: LoopaApiService = NetworkModule.loopaApi,
    tmdbApi: TmdbApiService = NetworkModule.tmdbApi,
    enableBackgroundSync: Boolean = !isRobolectricEnvironment(),
) : MediaCatalogGateway,
    WatchlistSyncRepository,
    AiDiscoveryGateway {

    private val mediaItemDao = database.mediaItemDao()
    private val watchedEpisodeDao = database.watchedEpisodeDao()
    private val pendingOpDao = database.pendingOpDao()
    private val metadataStore = LoopaLocalMetadataStore(context)

    private val initialCollections =
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) {
            ThemePreferencesStore.defaultStarterCollections()
        } else {
            emptyList()
        }

    internal val libraryRepository = LibraryRepository(
        mediaItemDao = mediaItemDao,
        watchedEpisodeDao = watchedEpisodeDao,
        metadataStore = metadataStore,
        themeStore = themeStore,
        initialCollections = initialCollections,
    )

    internal val cloudSyncRepository = CloudSyncRepository(
        scope = scope,
        mediaItemDao = mediaItemDao,
        watchedEpisodeDao = watchedEpisodeDao,
        pendingOpDao = pendingOpDao,
        metadataStore = metadataStore,
        themeStore = themeStore,
        library = libraryRepository,
        enableBackgroundSync = enableBackgroundSync,
    )

    internal val catalogSearchRepository = CatalogSearchRepository(
        mediaItemDao = mediaItemDao,
        watchedEpisodeDao = watchedEpisodeDao,
        metadataStore = metadataStore,
        themeStore = themeStore,
        loopaApi = loopaApi,
        tmdbApi = tmdbApi,
        enableBackgroundSync = enableBackgroundSync,
        getCatalog = { libraryRepository.catalog.value },
        updateCatalogItem = libraryRepository::updateCatalogItem,
        isOfflineSimulated = { cloudSyncRepository.syncState.value.isOfflineSimulated },
    )

    init {
        libraryRepository.cloudSync = cloudSyncRepository
        libraryRepository.fetchDetails = catalogSearchRepository::fetchMediaDetails
        cloudSyncRepository.start()
    }

    /** Cancels background coroutines and Realtime observers when owning ViewModel clears. */
    fun close() {
        runCatchingLogged("close repository scope") { scope.cancel() }
    }

    override val catalog: StateFlow<List<MediaItem>> = libraryRepository.catalog
    override val syncState: StateFlow<SyncQueueState> = cloudSyncRepository.syncState
    override val customCollections: StateFlow<List<CustomCollection>> = libraryRepository.customCollections
    override val authEmail: StateFlow<String?> = cloudSyncRepository.authEmail

    // ── Catalog & AI Discovery ────────────────────────────────────────────────

    override fun getById(id: String): MediaItem? = libraryRepository.getById(id)

    override fun searchFast(query: String, typeFilter: MediaType?): List<MediaItem> =
        catalogSearchRepository.searchFast(query, typeFilter)

    override suspend fun searchFastLive(query: String, typeFilter: MediaType?): List<MediaItem> =
        catalogSearchRepository.searchFastLive(query, typeFilter)

    suspend fun searchFastLiveWithStatus(
        query: String,
        typeFilter: MediaType? = null,
    ): Pair<List<MediaItem>, String?> =
        catalogSearchRepository.searchFastLiveWithStatus(query, typeFilter)

    override suspend fun fetchMediaDetails(media: MediaItem): MediaItem =
        catalogSearchRepository.fetchMediaDetails(media)

    override suspend fun semanticVibeSearch(prompt: String, typeFilter: MediaType?): List<AiSearchMatch> =
        catalogSearchRepository.semanticVibeSearch(prompt, typeFilter)

    override suspend fun getPersonalizedRecommendations(
        history: List<MediaItem>,
        likedTitles: List<String>,
        dislikedTitles: List<String>,
    ): List<MediaItem> =
        catalogSearchRepository.getPersonalizedRecommendations(history, likedTitles, dislikedTitles)

    override fun suggestedVibePrompts(): List<String> =
        catalogSearchRepository.suggestedVibePrompts()

    // ── Local Library & Collections ───────────────────────────────────────────

    override suspend fun updateWatchStatus(mediaId: String, status: WatchStatus) =
        libraryRepository.updateWatchStatus(mediaId, status)

    override suspend fun incrementEpisode(mediaId: String): Pair<Int, String>? =
        libraryRepository.incrementEpisode(mediaId)

    override suspend fun decrementEpisode(mediaId: String): Pair<Int, String>? =
        libraryRepository.decrementEpisode(mediaId)

    override suspend fun toggleEpisodeWatched(mediaId: String, seasonNumber: Int, episodeNumber: Int) =
        libraryRepository.toggleEpisodeWatched(mediaId, seasonNumber, episodeNumber)

    override suspend fun markSeasonWatched(mediaId: String, seasonNumber: Int) =
        libraryRepository.markSeasonWatched(mediaId, seasonNumber)

    override suspend fun updateUserRating(mediaId: String, rating: Int?) =
        libraryRepository.updateUserRating(mediaId, rating)

    override suspend fun updatePersonalNotes(mediaId: String, notes: String) =
        libraryRepository.updatePersonalNotes(mediaId, notes)

    override suspend fun updateWatchedDate(mediaId: String, watchedDateMillis: Long?) =
        libraryRepository.updateWatchedDate(mediaId, watchedDateMillis)

    override suspend fun addCustomMedia(
        title: String,
        mediaType: MediaType,
        year: Int,
        totalEpisodes: Int,
        status: WatchStatus,
    ): MediaItem = libraryRepository.addCustomMedia(title, mediaType, year, totalEpisodes, status)

    override suspend fun addExternalMediaToLibrary(
        media: MediaItem,
        status: WatchStatus,
        collectionId: String?,
    ): MediaItem = libraryRepository.addExternalMediaToLibrary(media, status, collectionId)

    override suspend fun removeMediaFromLibrary(mediaId: String) =
        libraryRepository.removeMediaFromLibrary(mediaId)

    override suspend fun mergeImportedItems(items: List<MediaItem>) =
        libraryRepository.mergeImportedItems(items)

    override suspend fun createCollection(name: String, emoji: String, accentIndex: Int): CustomCollection =
        libraryRepository.createCollection(name, emoji, accentIndex)

    override suspend fun toggleMediaInCollection(collectionId: String, mediaId: String) =
        libraryRepository.toggleMediaInCollection(collectionId, mediaId)

    override suspend fun deleteCollection(collectionId: String) =
        libraryRepository.deleteCollection(collectionId)

    suspend fun addLikedTitle(title: String) {
        themeStore.addLikedTitle(title)
    }

    suspend fun addDislikedTitle(title: String) {
        themeStore.addDislikedTitle(title)
    }

    // ── Cloud Sync, Offline Queue & Auth ──────────────────────────────────────

    override suspend fun setOfflineSimulation(offline: Boolean) =
        cloudSyncRepository.setOfflineSimulation(offline)

    override suspend fun flushPendingOperations(): Int =
        cloudSyncRepository.flushPendingOperations()

    override suspend fun signIn(email: String, password: String): Result<String?> =
        cloudSyncRepository.signIn(email, password)

    override suspend fun signUp(email: String, password: String): Result<String?> =
        cloudSyncRepository.signUp(email, password)

    override suspend fun signOut() =
        cloudSyncRepository.signOut()

    internal suspend fun resetToGuestState() =
        cloudSyncRepository.resetToGuestState()

    override suspend fun syncNow(): Result<Int> =
        cloudSyncRepository.syncNow()

    override suspend fun syncUserPreferences(preferences: ThemePreferences) =
        cloudSyncRepository.syncUserPreferences(preferences)

    internal suspend fun reconcileWithRemoteSnapshot(
        remoteItems: List<RemoteMediaItem>,
        remoteEpisodes: List<RemoteWatchedEpisode>?,
        remoteCollections: List<RemoteCollection>?,
    ) = cloudSyncRepository.reconcileWithRemoteSnapshot(
        remoteItems = remoteItems,
        remoteEpisodes = remoteEpisodes,
        remoteCollections = remoteCollections,
    )

    companion object {
        fun isRobolectricEnvironment(): Boolean =
            android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
                runCatching { Class.forName("org.robolectric.Robolectric") }.isSuccess
    }
}
