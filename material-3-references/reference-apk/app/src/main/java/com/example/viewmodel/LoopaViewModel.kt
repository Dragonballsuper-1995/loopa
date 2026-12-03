package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiDiscoveryGateway
import com.example.data.LocalPreviewLoopaRepository
import com.example.data.LoopaPortabilityCodecImpl
import com.example.data.MediaCatalogGateway
import com.example.data.PortabilityCodec
import com.example.data.ThemePreferencesStore
import com.example.data.WatchlistSyncRepository
import com.example.model.AiSearchMatch
import com.example.model.ExpressivePalette
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.model.SearchMode
import com.example.model.SyncQueueState
import com.example.model.ThemeMode
import com.example.model.ThemePreferences
import com.example.model.UserStats
import com.example.model.WatchStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LoopaUiState(
    val catalog: List<MediaItem> = emptyList(),
    val discoverFilter: MediaType? = null,
    val listStatusFilter: WatchStatus = WatchStatus.WATCHING,
    val listsGridView: Boolean = false,
    val duotonePosters: Boolean = true,
    val selectedMediaId: String? = null,
    val searchQuery: String = "",
    val searchMode: SearchMode = SearchMode.FAST,
    val searchFilter: MediaType? = null,
    val isAiSearching: Boolean = false,
    val aiMatches: List<AiSearchMatch> = emptyList(),
    val suggestedVibes: List<String> = emptyList(),
    val syncState: SyncQueueState = SyncQueueState(),
    val themePreferences: ThemePreferences = ThemePreferences(),
    val stats: UserStats = UserStats(),
) {
    val spotlightItem: MediaItem?
        get() = filteredDiscoverCatalog.firstOrNull() ?: catalog.firstOrNull()

    val continueWatching: List<MediaItem>
        get() = catalog.filter { it.watchStatus == WatchStatus.WATCHING }

    val filteredDiscoverCatalog: List<MediaItem>
        get() = catalog.filter { discoverFilter == null || it.mediaType == discoverFilter }

    val aiRecommendations: List<MediaItem>
        get() = filteredDiscoverCatalog.sortedByDescending { it.aiMatchPercent }.take(5)

    val filteredWatchlist: List<MediaItem>
        get() = catalog.filter { it.watchStatus == listStatusFilter }

    val watchingCount: Int get() = catalog.count { it.watchStatus == WatchStatus.WATCHING }
    val planToWatchCount: Int get() = catalog.count { it.watchStatus == WatchStatus.PLAN_TO_WATCH }
    val completedCount: Int get() = catalog.count { it.watchStatus == WatchStatus.COMPLETED }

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
        get() = selectedMediaId?.let { id -> catalog.firstOrNull { it.id == id } }
}

sealed interface LoopaUiEvent {
    data class ShowMessage(val message: String) : LoopaUiEvent
}

class LoopaViewModel(application: Application) : AndroidViewModel(application) {

    private val previewRepo = LocalPreviewLoopaRepository()
    private val catalogGateway: MediaCatalogGateway = previewRepo
    private val syncRepo: WatchlistSyncRepository = previewRepo
    private val aiGateway: AiDiscoveryGateway = previewRepo
    private val portabilityCodec: PortabilityCodec = LoopaPortabilityCodecImpl()
    private val themeStore = ThemePreferencesStore(application.applicationContext)

    private val _discoverFilter = MutableStateFlow<MediaType?>(null)
    private val _listStatusFilter = MutableStateFlow(WatchStatus.WATCHING)
    private val _listsGridView = MutableStateFlow(false)
    private val _duotonePosters = MutableStateFlow(true)
    private val _selectedMediaId = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _searchMode = MutableStateFlow(SearchMode.FAST)
    private val _searchFilter = MutableStateFlow<MediaType?>(null)
    private val _isAiSearching = MutableStateFlow(false)
    private val _aiMatches = MutableStateFlow<List<AiSearchMatch>>(emptyList())

    private val _events = MutableSharedFlow<LoopaUiEvent>()
    val events: SharedFlow<LoopaUiEvent> = _events.asSharedFlow()

    private var aiSearchJob: Job? = null

    private val searchBundle = combine(
        _searchQuery,
        _searchMode,
        _searchFilter,
        _isAiSearching,
        _aiMatches,
    ) { q, mode, filter, loading, matches ->
        SearchBundle(q, mode, filter, loading, matches)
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

    val uiState: StateFlow<LoopaUiState> = combine(
        catalogGateway.catalog,
        syncRepo.syncState,
        themeStore.preferencesFlow,
        navBundle,
        searchBundle,
    ) { catalog, sync, prefs, nav, search ->
        LoopaUiState(
            catalog = catalog,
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
            suggestedVibes = aiGateway.suggestedVibePrompts(),
            syncState = sync,
            themePreferences = prefs,
            stats = computeUserStats(catalog),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LoopaUiState(suggestedVibes = aiGateway.suggestedVibePrompts()),
    )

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
        _duotonePosters.value = !_duotonePosters.value
    }

    fun selectMedia(mediaId: String?) {
        _selectedMediaId.value = mediaId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSearchMode(mode: SearchMode) {
        _searchMode.value = mode
        if (mode == SearchMode.AI_VIBE && _searchQuery.value.isNotBlank()) {
            triggerAiVibeSearch(_searchQuery.value)
        }
    }

    fun setSearchFilter(filter: MediaType?) {
        _searchFilter.value = filter
        if (_searchMode.value == SearchMode.AI_VIBE && _searchQuery.value.isNotBlank()) {
            triggerAiVibeSearch(_searchQuery.value)
        }
    }

    fun triggerAiVibeSearch(prompt: String = _searchQuery.value) {
        _searchQuery.value = prompt
        _searchMode.value = SearchMode.AI_VIBE
        aiSearchJob?.cancel()
        aiSearchJob = viewModelScope.launch {
            _isAiSearching.value = true
            val matches = aiGateway.semanticVibeSearch(prompt, _searchFilter.value)
            _aiMatches.value = matches
            _isAiSearching.value = false
        }
    }

    fun updateWatchStatus(mediaId: String, status: WatchStatus, feedbackMessage: String? = null) {
        viewModelScope.launch {
            syncRepo.updateWatchStatus(mediaId, status)
            feedbackMessage?.let { _events.emit(LoopaUiEvent.ShowMessage(it)) }
        }
    }

    fun incrementEpisode(mediaId: String, formatToast: (Int, String) -> String) {
        viewModelScope.launch {
            val result = syncRepo.incrementEpisode(mediaId)
            if (result != null) {
                _events.emit(LoopaUiEvent.ShowMessage(formatToast(result.first, result.second)))
            }
        }
    }

    fun decrementEpisode(mediaId: String, formatToast: (Int, String) -> String) {
        viewModelScope.launch {
            val result = syncRepo.decrementEpisode(mediaId)
            if (result != null) {
                _events.emit(LoopaUiEvent.ShowMessage(formatToast(result.first, result.second)))
            }
        }
    }

    fun toggleEpisodeWatched(mediaId: String, seasonNumber: Int, episodeNumber: Int) {
        viewModelScope.launch {
            syncRepo.toggleEpisodeWatched(mediaId, seasonNumber, episodeNumber)
        }
    }

    fun markSeasonWatched(mediaId: String, seasonNumber: Int, feedbackMessage: String) {
        viewModelScope.launch {
            syncRepo.markSeasonWatched(mediaId, seasonNumber)
            _events.emit(LoopaUiEvent.ShowMessage(feedbackMessage))
        }
    }

    fun updateRating(mediaId: String, rating: Int?) {
        viewModelScope.launch {
            syncRepo.updateUserRating(mediaId, rating)
        }
    }

    fun updateNotes(mediaId: String, notes: String, savedMessage: String) {
        viewModelScope.launch {
            syncRepo.updatePersonalNotes(mediaId, notes)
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
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val created = syncRepo.addCustomMedia(title, mediaType, year, totalEpisodes, status)
            _selectedMediaId.value = created.id
            _events.emit(LoopaUiEvent.ShowMessage(toastText))
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { themeStore.setThemeMode(mode) }
    }

    fun setPalette(palette: ExpressivePalette) {
        viewModelScope.launch { themeStore.setPalette(palette) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { themeStore.setDynamicColor(enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { themeStore.setReducedMotion(enabled) }
    }

    fun setOfflineSimulation(offline: Boolean) {
        viewModelScope.launch { syncRepo.setOfflineSimulation(offline) }
    }

    fun flushSyncQueue(formatToast: (Int) -> String) {
        viewModelScope.launch {
            val syncedCount = syncRepo.flushPendingOperations()
            _events.emit(LoopaUiEvent.ShowMessage(formatToast(syncedCount)))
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
            syncRepo.mergeImportedItems(summary.importedItems)
            _events.emit(LoopaUiEvent.ShowMessage(formatToast(summary.importedItems.size, summary.detectedFormat)))
        }
    }

    fun emitMessage(message: String) {
        viewModelScope.launch { _events.emit(LoopaUiEvent.ShowMessage(message)) }
    }

    private fun computeUserStats(catalog: List<MediaItem>): UserStats {
        val tracked = catalog.filter { it.watchStatus != WatchStatus.NONE }
        val active = tracked.count { it.watchStatus == WatchStatus.WATCHING }
        val episodesWatched = tracked.sumOf { it.watchedEpisodes }
        val movieMinutes = tracked
            .filter { it.mediaType == MediaType.MOVIE && it.watchStatus == WatchStatus.COMPLETED }
            .sumOf { it.runtimeMinutes }
        val episodeMinutes = tracked.sumOf { item ->
            item.seasons.sumOf { s -> s.episodes.filter { it.watched }.sumOf { it.runtimeMinutes } }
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

    private data class NavBundle(
        val discoverFilter: MediaType?,
        val listStatusFilter: WatchStatus,
        val listsGridView: Boolean,
        val duotonePosters: Boolean,
        val selectedMediaId: String?,
    )
}
