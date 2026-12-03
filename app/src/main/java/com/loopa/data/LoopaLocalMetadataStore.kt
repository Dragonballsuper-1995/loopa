package com.loopa.data

import android.content.Context
import com.loopa.model.ArtworkKey
import com.loopa.model.Episode
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.Season
import com.loopa.model.WatchStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.ConcurrentHashMap

private val metaJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

@Serializable
data class EpisodeMetaTemplate(
    val episodeNumber: Int,
    val title: String,
    val runtimeMinutes: Int,
    val synopsis: String,
)

@Serializable
data class SeasonMetaTemplate(
    val seasonNumber: Int,
    val episodes: List<EpisodeMetaTemplate>,
)

@Serializable
data class LocalMediaMetadata(
    val mediaId: String,
    val synopsis: String? = null,
    val remoteBackdropUrl: String? = null,
    val provider: String? = null,
    val watchedDateMillis: Long? = null,
    val aiMatchPercent: Int? = null,
    val aiReasoning: String? = null,
    val vibeTags: List<String>? = null,
    val artworkKey: String? = null,
    val seasonTemplates: List<SeasonMetaTemplate>? = null,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Serializable
data class CachedRecEntry(
    val id: String,
    val title: String,
    val mediaType: String,
    val releaseYear: Int,
    val genres: List<String> = emptyList(),
    val remotePosterUrl: String? = null,
    val aiReasoning: String = "",
    val communityScore: Double = 8.0,
    val provider: String? = null,
)

/**
 * Lightweight local metadata sidecar preserving fields not present in Room v9 or Supabase `media_items`:
 * - diary watchedDateMillis
 * - distinct remoteBackdropUrl
 * - full synopsis, provider, vibeTags, aiReasoning, artworkKey
 * - hydrated Season/Episode titles & counts (so multi-season shows with uneven episode counts stay exact)
 * - cached personalized AI recommendations for offline resilience
 */
class LoopaLocalMetadataStore(context: Context) {

    private val prefs = context.getSharedPreferences("loopa_local_media_meta", Context.MODE_PRIVATE)
    private val cache = ConcurrentHashMap<String, LocalMediaMetadata>()
    @Volatile
    private var recsCache: List<CachedRecEntry> = emptyList()

    init {
        loadFromPrefs()
    }

    private fun loadFromPrefs() {
        runCatching {
            val raw = prefs.getString(KEY_METADATA_MAP, null)
            if (!raw.isNullOrBlank()) {
                val decoded = metaJson.decodeFromString<Map<String, LocalMediaMetadata>>(raw)
                cache.putAll(decoded)
            }
            val recsRaw = prefs.getString(KEY_CACHED_RECS, null)
            if (!recsRaw.isNullOrBlank()) {
                recsCache = metaJson.decodeFromString<List<CachedRecEntry>>(recsRaw)
            }
        }
    }

    private fun persistMap() {
        runCatching {
            prefs.edit().putString(KEY_METADATA_MAP, metaJson.encodeToString(cache.toMap())).apply()
        }
    }

    fun get(mediaId: String): LocalMediaMetadata? = cache[mediaId]

    fun putFromMediaItem(item: MediaItem, overwriteTemplates: Boolean = true) {
        val existing = cache[item.id]
        val templates = if (item.seasons.isNotEmpty() && (overwriteTemplates || existing?.seasonTemplates.isNullOrEmpty())) {
            item.seasons.map { s ->
                SeasonMetaTemplate(
                    seasonNumber = s.seasonNumber,
                    episodes = s.episodes.map { ep ->
                        EpisodeMetaTemplate(
                            episodeNumber = ep.episodeNumber,
                            title = ep.title,
                            runtimeMinutes = ep.runtimeMinutes,
                            synopsis = ep.synopsis,
                        )
                    }
                )
            }
        } else {
            existing?.seasonTemplates
        }

        val entry = LocalMediaMetadata(
            mediaId = item.id,
            synopsis = item.synopsis.takeIf { it.isNotBlank() && it != "Tracked in Loopa library." } ?: existing?.synopsis,
            remoteBackdropUrl = item.remoteBackdropUrl?.takeIf { it.isNotBlank() && it != item.remotePosterUrl } ?: existing?.remoteBackdropUrl,
            provider = item.provider ?: existing?.provider,
            watchedDateMillis = item.watchedDateMillis ?: existing?.watchedDateMillis,
            aiMatchPercent = item.aiMatchPercent,
            aiReasoning = item.aiReasoning.takeIf { it.isNotBlank() } ?: existing?.aiReasoning,
            vibeTags = item.vibeTags.takeIf { it.isNotEmpty() } ?: existing?.vibeTags,
            artworkKey = item.artworkKey.name,
            seasonTemplates = templates,
            updatedAtMillis = item.updatedAtMillis,
        )
        cache[item.id] = entry
        persistMap()
    }

    fun setWatchedDate(mediaId: String, watchedDateMillis: Long?) {
        val existing = cache[mediaId] ?: LocalMediaMetadata(mediaId = mediaId)
        cache[mediaId] = existing.copy(
            watchedDateMillis = watchedDateMillis,
            updatedAtMillis = System.currentTimeMillis(),
        )
        persistMap()
    }

    fun clearDiaryDates() {
        var changed = false
        cache.keys.toList().forEach { key ->
            val current = cache[key]
            if (current?.watchedDateMillis != null) {
                cache[key] = current.copy(watchedDateMillis = null)
                changed = true
            }
        }
        if (changed) persistMap()
    }

    fun diaryDatesIsoMap(): Map<String, String> =
        cache.values.mapNotNull { meta ->
            val ms = meta.watchedDateMillis ?: return@mapNotNull null
            val isoDate = runCatching {
                Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
            }.getOrNull() ?: return@mapNotNull null
            meta.mediaId to isoDate
        }.toMap()

    fun mergeRemoteDiaryDates(remoteDates: Map<String, String>) {
        var changed = false
        remoteDates.forEach { (mediaId, rawDate) ->
            val millis = rawDate.toLongOrNull()
                ?: runCatching { LocalDate.parse(rawDate.take(10)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
                ?: runCatching { Instant.parse(rawDate).toEpochMilli() }.getOrNull()
            if (millis != null) {
                val existing = cache[mediaId]
                if (existing == null || existing.watchedDateMillis == null) {
                    cache[mediaId] = (existing ?: LocalMediaMetadata(mediaId = mediaId)).copy(
                        watchedDateMillis = millis
                    )
                    changed = true
                }
            }
        }
        if (changed) persistMap()
    }

    fun saveCachedRecommendations(items: List<MediaItem>) {
        val entries = items.map { item ->
            CachedRecEntry(
                id = item.id,
                title = item.title,
                mediaType = item.mediaType.name.lowercase(),
                releaseYear = item.releaseYear,
                genres = item.genres,
                remotePosterUrl = item.remotePosterUrl,
                aiReasoning = item.aiReasoning,
                communityScore = item.communityScore,
                provider = item.provider,
            )
        }
        recsCache = entries
        runCatching {
            prefs.edit().putString(KEY_CACHED_RECS, metaJson.encodeToString(entries)).apply()
        }
    }

    fun getCachedRecommendations(): List<MediaItem> = recsCache.map { entry ->
        val mType = when (entry.mediaType.lowercase()) {
            "tv" -> MediaType.TV
            "anime" -> MediaType.ANIME
            else -> MediaType.MOVIE
        }
        MediaItem(
            id = entry.id,
            title = entry.title,
            mediaType = mType,
            releaseYear = entry.releaseYear,
            creator = entry.provider?.uppercase() ?: "Gemini AI",
            genres = entry.genres.ifEmpty { listOf(mType.name) },
            synopsis = entry.aiReasoning.ifBlank { "Personalized Gemini recommendation." },
            runtimeMinutes = if (mType == MediaType.MOVIE) 120 else if (mType == MediaType.ANIME) 24 else 45,
            communityScore = entry.communityScore,
            watchStatus = WatchStatus.NONE,
            artworkKey = when (mType) {
                MediaType.ANIME -> ArtworkKey.POSTER_ANIME
                MediaType.TV -> ArtworkKey.POSTER_THRILLER
                MediaType.MOVIE -> ArtworkKey.POSTER_ODYSSEY
            },
            remotePosterUrl = entry.remotePosterUrl,
            remoteBackdropUrl = null,
            aiMatchPercent = 95,
            aiReasoning = entry.aiReasoning,
            vibeTags = entry.genres,
            provider = entry.provider,
        )
    }

    fun buildSeasonsFromTemplates(
        mediaId: String,
        templates: List<SeasonMetaTemplate>,
        watchedSet: Set<Pair<Int, Int>>,
        watchedAtMap: Map<Pair<Int, Int>, Long>,
        fallbackTotalWatched: Int,
    ): List<Season> {
        var cumulativeIdx = 0
        return templates.map { s ->
            Season(
                seasonNumber = s.seasonNumber,
                episodes = s.episodes.map { ep ->
                    cumulativeIdx++
                    val key = s.seasonNumber to ep.episodeNumber
                    val isWatched = if (watchedSet.isNotEmpty()) {
                        watchedSet.contains(key)
                    } else {
                        cumulativeIdx <= fallbackTotalWatched
                    }
                    Episode(
                        id = "${mediaId}_s${s.seasonNumber}_e${ep.episodeNumber}",
                        seasonNumber = s.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        title = ep.title,
                        runtimeMinutes = ep.runtimeMinutes,
                        synopsis = ep.synopsis,
                        watched = isWatched,
                        watchedAtMillis = watchedAtMap[key],
                    )
                }
            )
        }
    }

    companion object {
        private const val KEY_METADATA_MAP = "metadata_map_v1"
        private const val KEY_CACHED_RECS = "cached_recs_v1"
    }
}
