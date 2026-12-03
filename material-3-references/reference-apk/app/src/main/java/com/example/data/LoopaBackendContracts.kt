package com.example.data

import com.example.model.AiSearchMatch
import com.example.model.ImportSummary
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.model.SyncQueueState
import com.example.model.WatchStatus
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
}

/**
 * Drop-in adapter contract for Loopa's Offline-First Watchlist & LWW Realtime Sync
 * (Room DB + PendingOpEntity + Supabase PostgREST/Realtime).
 */
interface WatchlistSyncRepository {
    val syncState: StateFlow<SyncQueueState>
    suspend fun updateWatchStatus(mediaId: String, status: WatchStatus)
    suspend fun incrementEpisode(mediaId: String): Pair<Int, String>?
    suspend fun decrementEpisode(mediaId: String): Pair<Int, String>?
    suspend fun toggleEpisodeWatched(mediaId: String, seasonNumber: Int, episodeNumber: Int)
    suspend fun markSeasonWatched(mediaId: String, seasonNumber: Int)
    suspend fun updateUserRating(mediaId: String, rating: Int?)
    suspend fun updatePersonalNotes(mediaId: String, notes: String)
    suspend fun addCustomMedia(title: String, mediaType: MediaType, year: Int, totalEpisodes: Int, status: WatchStatus): MediaItem
    suspend fun mergeImportedItems(items: List<MediaItem>)
    suspend fun setOfflineSimulation(offline: Boolean)
    suspend fun flushPendingOperations(): Int
}

/**
 * Drop-in adapter contract for Loopa's Cloudflare Worker AI Proxy (`loopa-ai-proxy`)
 * routing to Gemini 2.5 Flash Lite / Groq semantic search and recommendations.
 */
interface AiDiscoveryGateway {
    suspend fun semanticVibeSearch(prompt: String, typeFilter: MediaType?): List<AiSearchMatch>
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
