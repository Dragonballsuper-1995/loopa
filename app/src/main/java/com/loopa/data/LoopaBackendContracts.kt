package com.loopa.data

import com.loopa.model.AiSearchMatch
import com.loopa.model.CustomCollection
import com.loopa.model.ImportSummary
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.SyncQueueState
import com.loopa.model.ThemePreferences
import com.loopa.model.WatchStatus
import kotlinx.coroutines.flow.StateFlow

/**
 * Drop-in adapter contract for Loopa's Media Catalog (TMDB, Jikan, AniList, Kitsu).
 * Swap [LocalPreviewLoopaRepository] with your existing Retrofit/Supabase implementation
 * without modifying any Jetpack Compose UI screen.
 */
interface MediaCatalogGateway {
    val catalog: StateFlow<List<MediaItem>>
    fun getById(id: String): MediaItem?
    fun searchFast(query: String, typeFilter: MediaType?): List<MediaItem>
    suspend fun searchFastLive(query: String, typeFilter: MediaType? = null): List<MediaItem>
    suspend fun fetchMediaDetails(media: MediaItem): MediaItem
}

/**
 * Drop-in adapter contract for Loopa's Offline-First Watchlist & LWW Realtime Sync
 * (Room DB + PendingOpEntity + Supabase PostgREST/Realtime + Custom Collections + Auth).
 */
interface WatchlistSyncRepository {
    val syncState: StateFlow<SyncQueueState>
    val customCollections: StateFlow<List<CustomCollection>>
    val authEmail: StateFlow<String?>
    suspend fun updateWatchStatus(mediaId: String, status: WatchStatus)
    suspend fun incrementEpisode(mediaId: String): Pair<Int, String>?
    suspend fun decrementEpisode(mediaId: String): Pair<Int, String>?
    suspend fun toggleEpisodeWatched(mediaId: String, seasonNumber: Int, episodeNumber: Int)
    suspend fun markSeasonWatched(mediaId: String, seasonNumber: Int)
    suspend fun updateUserRating(mediaId: String, rating: Int?)
    suspend fun updatePersonalNotes(mediaId: String, notes: String)
    suspend fun updateWatchedDate(mediaId: String, watchedDateMillis: Long?)
    suspend fun addCustomMedia(title: String, mediaType: MediaType, year: Int, totalEpisodes: Int, status: WatchStatus): MediaItem
    suspend fun addExternalMediaToLibrary(media: MediaItem, status: WatchStatus, collectionId: String? = null): MediaItem
    suspend fun removeMediaFromLibrary(mediaId: String)
    suspend fun mergeImportedItems(items: List<MediaItem>)
    suspend fun createCollection(name: String, emoji: String = "clapper", accentIndex: Int = 0): CustomCollection
    suspend fun toggleMediaInCollection(collectionId: String, mediaId: String)
    suspend fun deleteCollection(collectionId: String)
    suspend fun setOfflineSimulation(offline: Boolean)
    suspend fun flushPendingOperations(): Int
    suspend fun signIn(email: String, password: String): Result<String?>
    suspend fun signUp(email: String, password: String): Result<String?>
    suspend fun signOut()
    suspend fun syncNow(): Result<Int>
    suspend fun syncUserPreferences(preferences: ThemePreferences)
}

/**
 * Drop-in adapter contract for Loopa's Cloudflare Worker AI Proxy (`loopa-ai-proxy`)
 * routing to Gemini 2.5 Flash Lite / Groq semantic search and recommendations.
 */
interface AiDiscoveryGateway {
    suspend fun semanticVibeSearch(prompt: String, typeFilter: MediaType?): List<AiSearchMatch>
    suspend fun getPersonalizedRecommendations(
        history: List<MediaItem>,
        likedTitles: List<String> = emptyList(),
        dislikedTitles: List<String> = emptyList(),
    ): List<MediaItem>
    fun suggestedVibePrompts(): List<String>
}

/**
 * 1-Click Data Portability codec for Universal JSON, RFC 4180 CSV,
 * and imports from Letterboxd, IMDb, MyAnimeList XML, and Trakt.tv.
 */
interface PortabilityCodec {
    fun exportToJson(items: List<MediaItem>): String
    fun exportToCsv(items: List<MediaItem>): String
    fun parseImportPayload(rawText: String): ImportSummary
}
