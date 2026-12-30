package com.loopa.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.loopa.data.AiDiscoveryGateway
import com.loopa.data.ConnectedAccount
import com.loopa.data.ConnectedAccountsStore
import com.loopa.data.LocalPreviewLoopaRepository
import com.loopa.data.LoopaPortabilityCodecImpl
import com.loopa.data.LoopaProductionRepository
import com.loopa.data.MediaCatalogGateway
import com.loopa.data.PortabilityCodec
import com.loopa.data.ThemePreferencesStore
import com.loopa.data.TrackerProvider
import com.loopa.data.TrackerSyncManager
import com.loopa.data.WebhookEndpoints
import com.loopa.data.WatchlistSyncRepository
import com.loopa.model.AiSearchMatch
import com.loopa.model.ArtworkKey
import com.loopa.model.CustomCollection
import com.loopa.model.Episode
import com.loopa.model.ExpressivePalette
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.RepositoryMode
import com.loopa.model.Season
import com.loopa.model.SearchMode
import com.loopa.model.SyncQueueState
import com.loopa.model.ThemeMode
import com.loopa.model.ThemePreferences
import com.loopa.model.UserStats
import com.loopa.model.WatchProvidersResponse
import com.loopa.model.WatchStatus
import com.loopa.network.NetworkModule
import com.loopa.util.PendingWatchCheckIn
import com.loopa.util.WatchProviderHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class LoopaUiState(
    val catalog: List<MediaItem> = emptyList(),
    val discoverFilter: MediaType? = null,
    val listStatusFilter: WatchStatus = WatchStatus.WATCHING,
    val listsGridView: Boolean = false,
    val duotonePosters: Boolean = false,
    val selectedMediaId: String? = null,
    val searchQuery: String = "",
    val searchMode: SearchMode = SearchMode.FAST,
    val searchFilter: MediaType? = null,
    val isAiSearching: Boolean = false,
    val aiMatches: List<AiSearchMatch> = emptyList(),
    val suggestedVibes: List<String> = emptyList(),
    val syncState: SyncQueueState = SyncQueueState(),
    val themePreferences: ThemePreferences = ThemePreferences(),
    val repositoryMode: RepositoryMode = RepositoryMode.PRODUCTION,
    val stats: UserStats = UserStats(),
    val customCollections: List<CustomCollection> = emptyList(),
    val liveSearchResults: List<MediaItem> = emptyList(),
    val isSearchingFast: Boolean = false,
    val searchError: String? = null,
    val personalizedRecs: List<MediaItem> = emptyList(),
    val isLoadingRecs: Boolean = false,
    val authEmail: String? = null,
    val isAuthLoading: Boolean = false,
    val authError: String? = null,
    val externalPreviewMedia: MediaItem? = null,
    val pendingWatchCheckIn: PendingWatchCheckIn? = null,
    val watchProvidersByMediaId: Map<String, WatchProvidersResponse> = emptyMap(),
    val watchProvidersLoadingMediaId: String? = null,
    val watchProvidersFallbackMediaIds: Set<String> = emptySet(),
    val connectedAccounts: Map<TrackerProvider, ConnectedAccount> = emptyMap(),
    val syncingTrackerProviders: Set<TrackerProvider> = emptySet(),
) {
    val spotlightItem: MediaItem?
        get() = filteredDiscoverCatalog.firstOrNull() ?: catalog.firstOrNull()

    val filteredDiscoverCatalog: List<MediaItem>
        get() = catalog.filter { discoverFilter == null || it.mediaType == discoverFilter }

    val watchingCount: Int get() = catalog.count { it.watchStatus == WatchStatus.WATCHING }

    val fastSearchResults: List<MediaItem>
        get() {
            val q = searchQuery.trim().lowercase()
            return catalog.filter { item ->
                val typeOk = searchFilter == null || item.mediaType == searchFilter
                val match = q.isEmpty() ||
                    item.title.lowercase().contains(q) ||
                    item.creator.lowercase().contains(q) ||
                    item.genres.any { it.lowercase().contains(q) } ||
                    item.vibeTags.any { it.lowercase().contains(q) } ||
                    item.releaseYear.toString().contains(q)
                typeOk && match
            }
        }

    val selectedMedia: MediaItem?
        get() = selectedMediaId?.let { findMediaById(it) }

    fun findMediaById(id: String): MediaItem? =
        catalog.firstOrNull { it.id == id }
            ?: externalPreviewMedia?.takeIf { it.id == id }
            ?: liveSearchResults.firstOrNull { it.id == id }
            ?: personalizedRecs.firstOrNull { it.id == id }
            ?: aiMatches.firstOrNull { it.media.id == id }?.media
}

sealed interface LoopaUiEvent {
    data class ShowMessage(val message: String) : LoopaUiEvent
}

class LoopaViewModel(application: Application) : AndroidViewModel(application) {

    private val previewRepo: LocalPreviewLoopaRepository by lazy { LocalPreviewLoopaRepository() }
    private var productionRepoInstance: LoopaProductionRepository? = null
    private val productionRepo: LoopaProductionRepository by lazy {
        LoopaProductionRepository(application.applicationContext).also {
            productionRepoInstance = it
        }
    }
    private val _repositoryMode = MutableStateFlow(RepositoryMode.PRODUCTION)

    override fun onCleared() {
        productionRepoInstance?.close()
        productionRepoInstance = null
        super.onCleared()
    }

    private fun catalogGateway(): MediaCatalogGateway =
        if (_repositoryMode.value == RepositoryMode.PRODUCTION) productionRepo else previewRepo

    private fun syncRepo(): WatchlistSyncRepository =
        if (_repositoryMode.value == RepositoryMode.PRODUCTION) productionRepo else previewRepo

    private fun aiGateway(): AiDiscoveryGateway =
        if (_repositoryMode.value == RepositoryMode.PRODUCTION) productionRepo else previewRepo

    private val portabilityCodec: PortabilityCodec = LoopaPortabilityCodecImpl()
    private val themeStore = ThemePreferencesStore(application.applicationContext)
    private val connectedAccountsStore = ConnectedAccountsStore(application.applicationContext)
    private val trackerSyncManager = TrackerSyncManager(connectedAccountsStore)

    private val _pendingWatchCheckIn = MutableStateFlow<PendingWatchCheckIn?>(null)
    private val _watchProvidersByMediaId = MutableStateFlow<Map<String, WatchProvidersResponse>>(emptyMap())
    private val _watchProvidersLoadingMediaId = MutableStateFlow<String?>(null)
    private val _watchProvidersFallbackMediaIds = MutableStateFlow<Set<String>>(emptySet())
    private val _syncingTrackerProviders = MutableStateFlow<Set<TrackerProvider>>(emptySet())

    private val _discoverFilter = MutableStateFlow<MediaType?>(null)
    private val _listStatusFilter = MutableStateFlow(WatchStatus.WATCHING)
    private val _listsGridView = MutableStateFlow(false)
    private val _duotonePosters = MutableStateFlow(false)
    private var duotoneToggledLocally = false
    private val _selectedMediaId = MutableStateFlow<String?>(null)
    private val _externalPreviewMedia = MutableStateFlow<MediaItem?>(null)

    private val _searchQuery = MutableStateFlow("")
    private val _searchMode = MutableStateFlow(SearchMode.FAST)
    private val _searchFilter = MutableStateFlow<MediaType?>(null)
    private val _isAiSearching = MutableStateFlow(false)
    private val _aiMatches = MutableStateFlow<List<AiSearchMatch>>(emptyList())

    private val _liveSearchResults = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _isSearchingFast = MutableStateFlow(false)
    private val _searchError = MutableStateFlow<String?>(null)

    private val _personalizedRecs = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _isLoadingRecs = MutableStateFlow(false)

    private val _isAuthLoading = MutableStateFlow(false)
    private val _authError = MutableStateFlow<String?>(null)

    private val _events = MutableSharedFlow<LoopaUiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<LoopaUiEvent> = _events.asSharedFlow()

    private var aiSearchJob: Job? = null
    private var fastSearchJob: Job? = null
    private var recsJob: Job? = null
    private var detailJob: Job? = null

    init {
        viewModelScope.launch {
            val savedDuotone = runCatching { themeStore.getPreferencesSync().duotonePosters }.getOrDefault(false)
            if (!duotoneToggledLocally) {
                _duotonePosters.value = savedDuotone
            }
        }
    }

    private val searchBundle = combine(
        _searchQuery,
        _searchMode,
        _searchFilter,
        _isAiSearching,
        _aiMatches,
    ) { q, mode, filter, loading, matches ->
        SearchBundle(q, mode, filter, loading, matches)
    }

    private val liveSearchBundle = combine(
        _liveSearchResults,
        _isSearchingFast,
        _searchError,
        _personalizedRecs,
        _isLoadingRecs,
    ) { liveResults, searchingFast, searchErr, recs, loadingRecs ->
        LiveAndRecsBundle(liveResults, searchingFast, searchErr, recs, loadingRecs)
    }

    private val navBundle = combine(
        _discoverFilter,
        _listStatusFilter,
        _listsGridView,
        _duotonePosters,
        _selectedMediaId,
    ) { dFilter, lStatus, grid, duotone, selId ->
        NavBundle(dFilter, lStatus, grid, duotone, selId)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeCatalogFlow = _repositoryMode.flatMapLatest { mode ->
        if (mode == RepositoryMode.PRODUCTION) productionRepo.catalog else previewRepo.catalog
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeSyncStateFlow = _repositoryMode.flatMapLatest { mode ->
        if (mode == RepositoryMode.PRODUCTION) productionRepo.syncState else previewRepo.syncState
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeCollectionsFlow = _repositoryMode.flatMapLatest { mode ->
        if (mode == RepositoryMode.PRODUCTION) productionRepo.customCollections else previewRepo.customCollections
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeAuthEmailFlow = _repositoryMode.flatMapLatest { mode ->
        if (mode == RepositoryMode.PRODUCTION) productionRepo.authEmail else previewRepo.authEmail
    }

    private val accountBundle = combine(
        activeCollectionsFlow,
        activeAuthEmailFlow,
        _isAuthLoading,
        _authError,
        _externalPreviewMedia,
    ) { collections, email, authLoading, authErr, previewMedia ->
        AccountBundle(collections, email, authLoading, authErr, previewMedia)
    }

    private val coreDataBundle = combine(
        activeCatalogFlow,
        activeSyncStateFlow,
        themeStore.preferencesFlow,
        accountBundle,
    ) { catalog, sync, prefs, account ->
        CoreDataBundle(catalog, sync, prefs, account, computeUserStats(catalog))
    }

    private val integrationsBundle = combine(
        _pendingWatchCheckIn,
        _watchProvidersByMediaId,
        _watchProvidersLoadingMediaId,
        _watchProvidersFallbackMediaIds,
        connectedAccountsStore.accountsFlow,
    ) { pendingCheckIn, providersMap, loadingId, fallbackIds, accounts ->
        IntegrationsBundle(pendingCheckIn, providersMap, loadingId, fallbackIds, accounts)
    }

    private val integrationsStateFlow = combine(
        integrationsBundle,
        _syncingTrackerProviders,
    ) { bundle, syncingSet ->
        bundle.copy(syncingProviders = syncingSet)
    }

    val uiState: StateFlow<LoopaUiState> = combine(
        coreDataBundle,
        navBundle,
        searchBundle,
        liveSearchBundle,
        integrationsStateFlow,
    ) { core, nav, search, liveAndRecs, integrations ->
        val currentMode = _repositoryMode.value
        val activeAi = if (currentMode == RepositoryMode.PRODUCTION) productionRepo else previewRepo
        LoopaUiState(
            catalog = core.catalog,
            discoverFilter = nav.discoverFilter,
            listStatusFilter = nav.listStatusFilter,
            listsGridView = nav.listsGridView,
            duotonePosters = nav.duotonePosters,
            selectedMediaId = nav.selectedMediaId,
            searchQuery = search.query,
            searchMode = search.mode,
            searchFilter = search.filter,
            isAiSearching = search.isLoading,
            aiMatches = search.matches,
            suggestedVibes = activeAi.suggestedVibePrompts(),
            syncState = core.sync,
            themePreferences = core.prefs,
            repositoryMode = currentMode,
            stats = core.stats,
            customCollections = core.account.collections,
            liveSearchResults = liveAndRecs.liveResults,
            isSearchingFast = liveAndRecs.isSearchingFast,
            searchError = liveAndRecs.searchError,
            personalizedRecs = liveAndRecs.personalizedRecs,
            isLoadingRecs = liveAndRecs.isLoadingRecs,
            authEmail = core.account.authEmail,
            isAuthLoading = core.account.isAuthLoading,
            authError = core.account.authError,
            externalPreviewMedia = core.account.externalPreviewMedia,
            pendingWatchCheckIn = integrations.pendingCheckIn,
            watchProvidersByMediaId = integrations.providersMap,
            watchProvidersLoadingMediaId = integrations.loadingMediaId,
            watchProvidersFallbackMediaIds = integrations.fallbackMediaIds,
            connectedAccounts = integrations.connectedAccounts,
            syncingTrackerProviders = integrations.syncingProviders,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LoopaUiState(),
    )

    fun setRepositoryMode(mode: RepositoryMode) {
        _repositoryMode.value = mode
    }

    fun setDiscoverFilter(filter: MediaType?) {
        _discoverFilter.value = filter
    }

    fun setListStatusFilter(status: WatchStatus) {
        _listStatusFilter.value = status
    }

    fun setListsGridView(grid: Boolean) {
        _listsGridView.value = grid
    }

    fun toggleListsGridView() {
        _listsGridView.value = !_listsGridView.value
    }

    fun toggleDuotonePosters() {
        duotoneToggledLocally = true
        val next = !_duotonePosters.value
        _duotonePosters.value = next
        viewModelScope.launch {
            themeStore.setDuotonePosters(next)
            val updatedPrefs = themeStore.getPreferencesSync()
            if (_repositoryMode.value == RepositoryMode.PRODUCTION) {
                productionRepo.syncUserPreferences(updatedPrefs)
            }
        }
    }

    fun selectMedia(mediaId: String?) {
        _selectedMediaId.value = mediaId
        if (mediaId == null) {
            _externalPreviewMedia.value = null
        } else {
            val found = uiState.value.findMediaById(mediaId)
            if (found != null && found.watchStatus == WatchStatus.NONE) {
                _externalPreviewMedia.value = found
            }
        }
    }

    fun isAiIntentQuery(query: String): Boolean {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return false

        val promptPatterns = listOf(
            "give me", "recommend", "suggest", "looking for",
            "movies like", "shows like", "anime like", "similar to",
            "type of", "starring", "directed by", "with ", "about ", "where "
        )
        if (promptPatterns.any { normalized.contains(it) }) return true

        val formatNouns = setOf("movie", "movies", "film", "films", "series", "show", "shows", "anime")
        val descriptorWords = setOf(
            "action", "thriller", "dystopian", "neon", "synthwave", "cyberpunk",
            "horror", "comedy", "sci-fi", "scifi", "romance", "mind-bending",
            "feel-good", "dark", "cozy", "noir", "fantasy", "mystery", "animated",
            "sad", "uplifting", "psychological", "vibe", "vibes"
        )
        val tokens = normalized.split(Regex("\\s+")).filter { it.isNotBlank() }
        val hasFormat = tokens.any { it in formatNouns }
        val hasDescriptor = tokens.any { it in descriptorWords }
        if (hasFormat && hasDescriptor) return true

        return tokens.size >= 5
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) {
            fastSearchJob?.cancel()
            aiSearchJob?.cancel()
            _liveSearchResults.value = emptyList()
            _aiMatches.value = emptyList()
            _searchError.value = null
            _isSearchingFast.value = false
            _isAiSearching.value = false
            _searchMode.value = SearchMode.FAST
            return
        }
        fastSearchJob?.cancel()
        if (_searchMode.value == SearchMode.FAST) {
            fastSearchJob = viewModelScope.launch {
                delay(320)
                performFastSearch(query, _searchFilter.value)
            }
        }
    }

    fun setSearchMode(mode: SearchMode) {
        _searchMode.value = mode
        if (mode == SearchMode.AI_VIBE && _searchQuery.value.isNotBlank()) {
            triggerAiVibeSearch(_searchQuery.value)
        } else if (mode == SearchMode.FAST && _searchQuery.value.isNotBlank()) {
            performFastSearch(_searchQuery.value, _searchFilter.value)
        }
    }

    fun setSearchFilter(filter: MediaType?) {
        _searchFilter.value = filter
        if (_searchMode.value == SearchMode.AI_VIBE && _searchQuery.value.isNotBlank()) {
            triggerAiVibeSearch(_searchQuery.value)
        } else if (_searchMode.value == SearchMode.FAST && _searchQuery.value.isNotBlank()) {
            performFastSearch(_searchQuery.value, filter)
        }
    }

    fun performFastSearch(query: String, typeFilter: MediaType? = _searchFilter.value) {
        _searchQuery.value = query
        _searchFilter.value = typeFilter
        fastSearchJob?.cancel()
        aiSearchJob?.cancel()
        _isAiSearching.value = false
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _liveSearchResults.value = emptyList()
            _searchError.value = null
            _isSearchingFast.value = false
            return
        }

        _searchMode.value = SearchMode.FAST
        fastSearchJob = viewModelScope.launch {
            _isSearchingFast.value = true
            _searchError.value = null
            try {
                val (results, errMsg) = if (_repositoryMode.value == RepositoryMode.PRODUCTION) {
                    productionRepo.searchFastLiveWithStatus(trimmed, typeFilter)
                } else {
                    previewRepo.searchFastLive(trimmed, typeFilter) to null
                }
                _liveSearchResults.value = results
                _searchError.value = errMsg
            } catch (e: Exception) {
                val fallback = catalogGateway().searchFast(trimmed, typeFilter)
                _liveSearchResults.value = fallback
                _searchError.value = null
            } finally {
                _isSearchingFast.value = false
            }
        }
    }

    fun triggerAiVibeSearch(prompt: String = _searchQuery.value) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            _isAiSearching.value = false
            return
        }
        fastSearchJob?.cancel()
        _isSearchingFast.value = false
        _searchQuery.value = prompt
        _searchMode.value = SearchMode.AI_VIBE
        aiSearchJob?.cancel()
        aiSearchJob = viewModelScope.launch {
            _isAiSearching.value = true
            try {
                val matches = aiGateway().semanticVibeSearch(trimmed, _searchFilter.value)
                _aiMatches.value = matches
            } catch (_: Exception) {
                _aiMatches.value = emptyList()
            } finally {
                _isAiSearching.value = false
            }
        }
    }

    fun refreshPersonalizedRecommendations(force: Boolean = true) {
        if (!force && _personalizedRecs.value.isNotEmpty()) return
        recsJob?.cancel()
        recsJob = viewModelScope.launch {
            _isLoadingRecs.value = true
            try {
                val history = catalogGateway().catalog.value
                val liked = themeStore.getLikedTitles().toList()
                val disliked = themeStore.getDislikedTitles().toList()
                val recs = aiGateway().getPersonalizedRecommendations(
                    history = history,
                    likedTitles = liked,
                    dislikedTitles = disliked,
                )
                _personalizedRecs.value = recs
            } catch (_: Exception) {
                // Keep existing or empty recs gracefully
            } finally {
                _isLoadingRecs.value = false
            }
        }
    }

    fun likeRecommendation(title: String) {
        viewModelScope.launch {
            themeStore.addLikedTitle(title)
            _events.emit(LoopaUiEvent.ShowMessage("Saved \"$title\" to liked tastes"))
        }
    }

    fun dislikeRecommendation(title: String) {
        viewModelScope.launch {
            themeStore.addDislikedTitle(title)
            _personalizedRecs.value = _personalizedRecs.value.filterNot { it.title.equals(title, ignoreCase = true) }
            _events.emit(LoopaUiEvent.ShowMessage("Hidden \"$title\" from picks"))
        }
    }

    fun fetchAndSelectMediaDetails(media: MediaItem) {
        _selectedMediaId.value = media.id
        _externalPreviewMedia.value = media
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            val hydrated = runCatching { catalogGateway().fetchMediaDetails(media) }.getOrDefault(media)
            _externalPreviewMedia.value = hydrated
            _liveSearchResults.value = _liveSearchResults.value.map { if (it.id == hydrated.id) hydrated else it }
            _personalizedRecs.value = _personalizedRecs.value.map { if (it.id == hydrated.id) hydrated else it }
        }
    }

    fun addExternalMediaToLibrary(
        media: MediaItem,
        status: WatchStatus,
        collectionId: String? = null,
    ) {
        viewModelScope.launch {
            val saved = syncRepo().addExternalMediaToLibrary(media, status, collectionId)
            _externalPreviewMedia.value = saved
            _selectedMediaId.value = saved.id
            _liveSearchResults.value = _liveSearchResults.value.map { if (it.id == saved.id) saved else it }
            _personalizedRecs.value = _personalizedRecs.value.map { if (it.id == saved.id) saved else it }
            _events.emit(LoopaUiEvent.ShowMessage("Saved ${saved.title}"))
        }
    }

    fun addFromSearch(
        media: MediaItem,
        status: WatchStatus = WatchStatus.PLAN_TO_WATCH,
        selectedCollectionId: String? = null,
    ) {
        val targetCollectionId = selectedCollectionId
            ?: resolveAutoCollectionId(media.mediaType, uiState.value.customCollections)
        addExternalMediaToLibrary(media, status, targetCollectionId)
    }

    fun removeMediaFromLibrary(mediaId: String, feedbackMessage: String? = null) {
        viewModelScope.launch {
            syncRepo().removeMediaFromLibrary(mediaId)
            if (_selectedMediaId.value == mediaId) {
                _selectedMediaId.value = null
            }
            if (_externalPreviewMedia.value?.id == mediaId) {
                _externalPreviewMedia.value = null
            }
            feedbackMessage?.let { _events.emit(LoopaUiEvent.ShowMessage(it)) }
        }
    }

    fun createCollection(name: String, emoji: String = "clapper", accentIndex: Int = 0) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val created = syncRepo().createCollection(name, emoji, accentIndex)
            _events.emit(LoopaUiEvent.ShowMessage("Created ${created.name}"))
        }
    }

    fun createCollectionAndAddMedia(name: String, media: MediaItem, emoji: String = "clapper", accentIndex: Int = 0) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val created = syncRepo().createCollection(name, emoji, accentIndex)
            val inCatalog = uiState.value.catalog.any { it.id == media.id }
            if (!inCatalog) {
                val saved = syncRepo().addExternalMediaToLibrary(media, WatchStatus.PLAN_TO_WATCH, created.id)
                _externalPreviewMedia.value = saved
            } else {
                syncRepo().toggleMediaInCollection(created.id, media.id)
            }
            _events.emit(LoopaUiEvent.ShowMessage("Added ${media.title} to ${created.name}"))
        }
    }

    fun toggleMediaInCollection(collectionId: String, mediaId: String) {
        viewModelScope.launch {
            syncRepo().toggleMediaInCollection(collectionId, mediaId)
        }
    }

    fun deleteCollection(collectionId: String) {
        if (collectionId in DEFAULT_COLLECTION_IDS) return
        viewModelScope.launch {
            syncRepo().deleteCollection(collectionId)
        }
    }

    fun updateWatchedDate(mediaId: String, watchedDateMillis: Long?) {
        viewModelScope.launch {
            syncRepo().updateWatchedDate(mediaId, watchedDateMillis)
        }
    }

    fun updateWatchStatus(mediaId: String, status: WatchStatus, feedbackMessage: String? = null) {
        viewModelScope.launch {
            val inCatalog = catalogGateway().getById(mediaId) != null
            if (!inCatalog) {
                val external = uiState.value.findMediaById(mediaId)
                if (external != null) {
                    syncRepo().addExternalMediaToLibrary(external, status, null)
                }
            } else {
                syncRepo().updateWatchStatus(mediaId, status)
            }
            feedbackMessage?.let { _events.emit(LoopaUiEvent.ShowMessage(it)) }
        }
    }

    fun incrementEpisode(mediaId: String, formatToast: (Int, String) -> String) {
        viewModelScope.launch {
            val result = syncRepo().incrementEpisode(mediaId)
            if (result != null) {
                _events.emit(LoopaUiEvent.ShowMessage(formatToast(result.first, result.second)))
            }
        }
    }

    fun decrementEpisode(mediaId: String, formatToast: (Int, String) -> String) {
        viewModelScope.launch {
            val result = syncRepo().decrementEpisode(mediaId)
            if (result != null) {
                _events.emit(LoopaUiEvent.ShowMessage(formatToast(result.first, result.second)))
            }
        }
    }

    fun toggleEpisodeWatched(mediaId: String, seasonNumber: Int, episodeNumber: Int) {
        viewModelScope.launch {
            syncRepo().toggleEpisodeWatched(mediaId, seasonNumber, episodeNumber)
        }
    }

    fun markSeasonWatched(mediaId: String, seasonNumber: Int, feedbackMessage: String) {
        viewModelScope.launch {
            syncRepo().markSeasonWatched(mediaId, seasonNumber)
            _events.emit(LoopaUiEvent.ShowMessage(feedbackMessage))
        }
    }

    fun updateRating(mediaId: String, rating: Int?) {
        viewModelScope.launch {
            val inCatalog = catalogGateway().getById(mediaId) != null
            if (!inCatalog) {
                uiState.value.findMediaById(mediaId)?.let { external ->
                    syncRepo().addExternalMediaToLibrary(external, WatchStatus.WATCHING, null)
                }
            }
            syncRepo().updateUserRating(mediaId, rating)
        }
    }

    fun updateNotes(mediaId: String, notes: String, savedMessage: String) {
        viewModelScope.launch {
            syncRepo().updatePersonalNotes(mediaId, notes)
            _events.emit(LoopaUiEvent.ShowMessage(savedMessage))
        }
    }

    fun addQuickLog(
        title: String,
        mediaType: MediaType,
        year: Int,
        totalEpisodes: Int,
        status: WatchStatus,
        toastText: String,
        seasonsCount: Int = 1,
        episodesPerSeason: Int = totalEpisodes,
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val safeSeasons = seasonsCount.coerceIn(1, 50)
            val safeEpsPerSeason = episodesPerSeason.coerceIn(1, 200)
            val autoCollectionId = resolveAutoCollectionId(mediaType, uiState.value.customCollections)
            val created = if (mediaType != MediaType.MOVIE && safeSeasons > 1) {
                val now = System.currentTimeMillis()
                val generatedId = ((now and 0x7FFFFFFF).toInt()).coerceAtLeast(1)
                val customId = "${mediaType.name.lowercase()}_$generatedId"
                val isWatched = status == WatchStatus.COMPLETED
                val seasons = (1..safeSeasons).map { sNum ->
                    Season(
                        seasonNumber = sNum,
                        episodes = (1..safeEpsPerSeason).map { eNum ->
                            Episode(
                                id = "${customId}_s${sNum}e$eNum",
                                seasonNumber = sNum,
                                episodeNumber = eNum,
                                title = "Episode $eNum",
                                runtimeMinutes = if (mediaType == MediaType.ANIME) 24 else 48,
                                synopsis = "Tracked episode ready for live backend sync.",
                                watched = isWatched,
                                watchedAtMillis = if (isWatched) now else null,
                            )
                        },
                    )
                }
                val item = MediaItem(
                    id = customId,
                    title = title.trim(),
                    mediaType = mediaType,
                    releaseYear = year,
                    creator = "Custom Entry",
                    genres = listOf(mediaType.name.lowercase().replaceFirstChar { it.uppercase() }, "Personal"),
                    synopsis = "Logged manually in Loopa. Ready for automatic TMDB & Jikan metadata enrichment upon sync.",
                    runtimeMinutes = if (mediaType == MediaType.ANIME) 24 else 45,
                    communityScore = 8.5,
                    watchStatus = status,
                    seasons = seasons,
                    artworkKey = if (mediaType == MediaType.ANIME) ArtworkKey.POSTER_ANIME else ArtworkKey.POSTER_THRILLER,
                    aiMatchPercent = 91,
                    aiReasoning = "Hand-picked directly by you.",
                    vibeTags = listOf("Curated", "Personal Log"),
                    watchedDateMillis = if (isWatched) now else null,
                    totalSeasons = safeSeasons,
                    updatedAtMillis = now,
                )
                syncRepo().addExternalMediaToLibrary(item, status, autoCollectionId)
            } else {
                val added = syncRepo().addCustomMedia(title, mediaType, year, totalEpisodes, status)
                if (autoCollectionId != null) {
                    val alreadyInCol = uiState.value.customCollections
                        .firstOrNull { it.id == autoCollectionId }
                        ?.mediaIds
                        ?.contains(added.id) == true
                    if (!alreadyInCol) {
                        syncRepo().toggleMediaInCollection(autoCollectionId, added.id)
                    }
                }
                added
            }
            _selectedMediaId.value = created.id
            _events.emit(LoopaUiEvent.ShowMessage(toastText))
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themeStore.setThemeMode(mode)
            val updatedPrefs = themeStore.getPreferencesSync()
            if (_repositoryMode.value == RepositoryMode.PRODUCTION) {
                productionRepo.syncUserPreferences(updatedPrefs)
            }
        }
    }

    fun setPalette(palette: ExpressivePalette) {
        viewModelScope.launch {
            themeStore.setPalette(palette)
            val updatedPrefs = themeStore.getPreferencesSync()
            if (_repositoryMode.value == RepositoryMode.PRODUCTION) {
                productionRepo.syncUserPreferences(updatedPrefs)
            }
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { themeStore.setDynamicColor(enabled) }
    }

    fun setOfflineSimulation(offline: Boolean) {
        viewModelScope.launch { syncRepo().setOfflineSimulation(offline) }
    }

    fun flushSyncQueue(formatToast: (Int) -> String) {
        viewModelScope.launch {
            val syncedCount = syncRepo().flushPendingOperations()
            _events.emit(LoopaUiEvent.ShowMessage(formatToast(syncedCount)))
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _authError.value = "Email and password are required."
            return
        }
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            val res = syncRepo().signIn(email, password)
            _isAuthLoading.value = false
            res.onSuccess { signedInEmail ->
                _events.emit(LoopaUiEvent.ShowMessage("Signed in as ${signedInEmail ?: email.trim()}"))
            }.onFailure { err ->
                _authError.value = err.localizedMessage ?: "Sign in failed"
            }
        }
    }

    fun signUp(email: String, password: String) {
        if (email.isBlank() || password.length < 6) {
            _authError.value = "Enter a valid email and 6+ character password."
            return
        }
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            val res = syncRepo().signUp(email, password)
            _isAuthLoading.value = false
            res.onSuccess { signedEmail ->
                val isLoggedIn = !uiState.value.authEmail.isNullOrBlank()
                val msg = if (isLoggedIn) {
                    "Account created & signed in as ${signedEmail ?: email.trim()}"
                } else {
                    "Account created! Check ${signedEmail ?: email.trim()} to verify."
                }
                _events.emit(LoopaUiEvent.ShowMessage(msg))
            }.onFailure { err ->
                _authError.value = err.localizedMessage ?: "Sign up failed"
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _authError.value = null
            syncRepo().signOut()
            _events.emit(LoopaUiEvent.ShowMessage("Signed out"))
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val res = syncRepo().syncNow()
            res.onSuccess { count ->
                _events.emit(LoopaUiEvent.ShowMessage("Cloud sync complete ($count pending flushed)"))
            }.onFailure { err ->
                _events.emit(LoopaUiEvent.ShowMessage("Sync deferred: ${err.localizedMessage ?: "Offline"}"))
            }
        }
    }

    fun buildJsonExport(): Pair<String, Int> {
        val items = uiState.value.catalog.filter { it.watchStatus != WatchStatus.NONE }
        return portabilityCodec.exportToJson(items) to items.size
    }

    fun buildCsvExport(): Pair<String, Int> {
        val items = uiState.value.catalog.filter { it.watchStatus != WatchStatus.NONE }
        return portabilityCodec.exportToCsv(items) to items.size
    }

    fun importFromPayload(rawText: String, formatToast: (Int, String) -> String) {
        viewModelScope.launch {
            val summary = portabilityCodec.parseImportPayload(rawText)
            syncRepo().mergeImportedItems(summary.importedItems)
            _events.emit(LoopaUiEvent.ShowMessage(formatToast(summary.importedItems.size, summary.detectedFormat)))
        }
    }

    fun emitMessage(message: String) {
        viewModelScope.launch { _events.emit(LoopaUiEvent.ShowMessage(message)) }
    }

    // ── Where to Watch & Return-to-Track ──────────────────────────────────────

    fun fetchWatchProviders(media: MediaItem, forceRefresh: Boolean = false) {
        val mediaId = media.id
        if (!forceRefresh && _watchProvidersByMediaId.value.containsKey(mediaId)) return
        if (_watchProvidersLoadingMediaId.value == mediaId) return

        val region = WatchProviderHelper.detectRegion()
        val tmdbId = WatchProviderHelper.extractTmdbId(media)
        if (tmdbId == null) {
            val fallback = WatchProvidersResponse(
                provider = "fallback",
                region = region,
                flatrate = WatchProviderHelper.fallbackSearchProviders(media.title, region),
            )
            _watchProvidersByMediaId.value = _watchProvidersByMediaId.value + (mediaId to fallback)
            _watchProvidersFallbackMediaIds.value = _watchProvidersFallbackMediaIds.value + mediaId
            return
        }

        viewModelScope.launch {
            _watchProvidersLoadingMediaId.value = mediaId
            val liveResponse = runCatching {
                NetworkModule.loopaApi.getWatchProviders(
                    type = media.mediaType.name.lowercase(),
                    id = tmdbId,
                    region = region,
                    title = media.title,
                )
            }.getOrNull()

            if (liveResponse != null && liveResponse.hasAnyProvider) {
                _watchProvidersByMediaId.value = _watchProvidersByMediaId.value + (mediaId to liveResponse)
                _watchProvidersFallbackMediaIds.value = _watchProvidersFallbackMediaIds.value - mediaId
            } else {
                val fallback = WatchProvidersResponse(
                    provider = "fallback",
                    region = liveResponse?.region ?: region,
                    link = liveResponse?.link,
                    flatrate = WatchProviderHelper.fallbackSearchProviders(media.title, region),
                )
                _watchProvidersByMediaId.value = _watchProvidersByMediaId.value + (mediaId to fallback)
                _watchProvidersFallbackMediaIds.value = _watchProvidersFallbackMediaIds.value + mediaId
            }
            if (_watchProvidersLoadingMediaId.value == mediaId) {
                _watchProvidersLoadingMediaId.value = null
            }
        }
    }

    fun recordPendingWatchCheckIn(checkIn: PendingWatchCheckIn) {
        _pendingWatchCheckIn.value = checkIn
    }

    fun clearPendingWatchCheckIn() {
        _pendingWatchCheckIn.value = null
    }

    fun confirmPendingWatchCheckIn(movieMessage: String, episodeMessage: String) {
        val checkIn = _pendingWatchCheckIn.value ?: return
        _pendingWatchCheckIn.value = null
        viewModelScope.launch {
            val inCatalog = catalogGateway().getById(checkIn.mediaId) != null
            if (!inCatalog) {
                val external = uiState.value.findMediaById(checkIn.mediaId)
                if (external != null) {
                    syncRepo().addExternalMediaToLibrary(
                        external,
                        if (checkIn.mediaType == MediaType.MOVIE) WatchStatus.COMPLETED else WatchStatus.WATCHING,
                        null,
                    )
                }
            }
            if (checkIn.mediaType == MediaType.MOVIE || checkIn.seasonNumber == null || checkIn.episodeNumber == null) {
                syncRepo().updateWatchStatus(checkIn.mediaId, WatchStatus.COMPLETED)
                _events.emit(LoopaUiEvent.ShowMessage(movieMessage))
            } else {
                val targetItem = catalogGateway().getById(checkIn.mediaId)
                val targetEp = targetItem?.seasons
                    ?.firstOrNull { it.seasonNumber == checkIn.seasonNumber }
                    ?.episodes
                    ?.firstOrNull { it.episodeNumber == checkIn.episodeNumber }
                if (targetEp != null && !targetEp.watched) {
                    syncRepo().toggleEpisodeWatched(checkIn.mediaId, checkIn.seasonNumber, checkIn.episodeNumber)
                } else if (targetEp == null) {
                    syncRepo().incrementEpisode(checkIn.mediaId)
                }
                _events.emit(LoopaUiEvent.ShowMessage(episodeMessage))
            }
        }
    }

    // ── Connected Trackers & Media Server Webhooks ────────────────────────────

    fun prepareTrackerOAuthUrl(provider: TrackerProvider, clientId: String): String? =
        trackerSyncManager.prepareOAuthUrl(provider, clientId.trim())

    fun connectTrackerWithToken(
        provider: TrackerProvider,
        token: String,
        accountId: String? = null,
        username: String? = null,
        clientId: String? = null,
    ) {
        val result = trackerSyncManager.connectWithPersonalToken(
            provider = provider,
            token = token.trim(),
            accountId = accountId?.trim()?.takeIf { it.isNotEmpty() },
            username = username?.trim()?.takeIf { it.isNotEmpty() },
            clientId = clientId?.trim()?.takeIf { it.isNotEmpty() },
        )
        emitMessage(result.message)
    }

    fun handleOAuthCallback(uri: Uri) {
        viewModelScope.launch {
            val result = trackerSyncManager.handleCallback(uri.toString())
            if (result.pulledItems.isNotEmpty()) {
                syncRepo().mergeImportedItems(result.pulledItems)
            }
            _events.emit(LoopaUiEvent.ShowMessage(result.message))
        }
    }

    fun syncTrackerProvider(provider: TrackerProvider) {
        if (provider in _syncingTrackerProviders.value) return
        viewModelScope.launch {
            _syncingTrackerProviders.value = _syncingTrackerProviders.value + provider
            try {
                val result = trackerSyncManager.syncProvider(provider, uiState.value.catalog)
                if (result.pulledItems.isNotEmpty()) {
                    syncRepo().mergeImportedItems(result.pulledItems)
                }
                _events.emit(LoopaUiEvent.ShowMessage(result.message))
            } finally {
                _syncingTrackerProviders.value = _syncingTrackerProviders.value - provider
            }
        }
    }

    fun disconnectTrackerProvider(provider: TrackerProvider, feedbackMessage: String) {
        connectedAccountsStore.disconnect(provider)
        emitMessage(feedbackMessage)
    }

    fun buildWebhookEndpoints(): WebhookEndpoints =
        trackerSyncManager.buildWebhookEndpoints()

    private fun computeUserStats(catalog: List<MediaItem>): UserStats {
        val tracked = catalog.filter { it.watchStatus != WatchStatus.NONE || it.watchedEpisodes > 0 }
        val active = tracked.count { it.watchStatus == WatchStatus.WATCHING }
        val episodesWatched = tracked.sumOf { item ->
            if (item.mediaType != MediaType.MOVIE && item.watchStatus == WatchStatus.COMPLETED) {
                maxOf(item.watchedEpisodes, item.totalEpisodes)
            } else {
                item.watchedEpisodes
            }
        }
        val movieMinutes = tracked
            .filter { it.mediaType == MediaType.MOVIE && it.watchStatus == WatchStatus.COMPLETED }
            .sumOf { it.runtimeMinutes.coerceAtLeast(0) }
        val episodeMinutes = tracked
            .filter { it.mediaType != MediaType.MOVIE }
            .sumOf { item ->
                val watchedEpMins = item.seasons.sumOf { s ->
                    s.episodes.filter { it.watched }.sumOf { it.runtimeMinutes.coerceAtLeast(0) }
                }
                if (item.watchStatus == WatchStatus.COMPLETED) {
                    val allEpMins = if (item.seasons.isNotEmpty()) {
                        item.seasons.sumOf { s -> s.episodes.sumOf { it.runtimeMinutes.coerceAtLeast(0) } }
                    } else {
                        val fallbackEpRt = item.runtimeMinutes.takeIf { it > 0 }
                            ?: if (item.mediaType == MediaType.ANIME) 24 else 45
                        item.totalEpisodes.coerceAtLeast(1) * fallbackEpRt
                    }
                    maxOf(watchedEpMins, allEpMins)
                } else {
                    watchedEpMins
                }
            }
        val ratings = tracked.mapNotNull { it.userRating }
        val avg = if (ratings.isEmpty()) 0.0 else ratings.average()
        return UserStats(
            totalHoursLogged = (movieMinutes + episodeMinutes) / 60,
            activeTitles = active,
            totalEpisodesWatched = episodesWatched,
            averageUserRating = avg,
        )
    }

    private data class SearchBundle(
        val query: String,
        val mode: SearchMode,
        val filter: MediaType?,
        val isLoading: Boolean,
        val matches: List<AiSearchMatch>,
    )

    private data class LiveAndRecsBundle(
        val liveResults: List<MediaItem>,
        val isSearchingFast: Boolean,
        val searchError: String?,
        val personalizedRecs: List<MediaItem>,
        val isLoadingRecs: Boolean,
    )

    private data class NavBundle(
        val discoverFilter: MediaType?,
        val listStatusFilter: WatchStatus,
        val listsGridView: Boolean,
        val duotonePosters: Boolean,
        val selectedMediaId: String?,
    )

    private data class AccountBundle(
        val collections: List<CustomCollection>,
        val authEmail: String?,
        val isAuthLoading: Boolean,
        val authError: String?,
        val externalPreviewMedia: MediaItem?,
    )

    private data class CoreDataBundle(
        val catalog: List<MediaItem>,
        val sync: SyncQueueState,
        val prefs: ThemePreferences,
        val account: AccountBundle,
        val stats: UserStats,
    )

    private data class IntegrationsBundle(
        val pendingCheckIn: PendingWatchCheckIn? = null,
        val providersMap: Map<String, WatchProvidersResponse> = emptyMap(),
        val loadingMediaId: String? = null,
        val fallbackMediaIds: Set<String> = emptySet(),
        val connectedAccounts: Map<TrackerProvider, ConnectedAccount> = emptyMap(),
        val syncingProviders: Set<TrackerProvider> = emptySet(),
    )

    companion object {
        val DEFAULT_COLLECTION_IDS = setOf("col_movies", "col_series", "col_animes")

        fun defaultCollectionIdFor(mediaType: MediaType): String = when (mediaType) {
            MediaType.MOVIE -> "col_movies"
            MediaType.TV -> "col_series"
            MediaType.ANIME -> "col_animes"
        }

        fun hasUserCreatedCollections(collections: List<CustomCollection>): Boolean =
            collections.any { it.id !in DEFAULT_COLLECTION_IDS }

        fun resolveAutoCollectionId(
            mediaType: MediaType,
            collections: List<CustomCollection>,
        ): String? {
            if (hasUserCreatedCollections(collections)) return null
            val targetId = defaultCollectionIdFor(mediaType)
            return targetId.takeIf { id -> collections.any { it.id == id } }
        }
    }
}
