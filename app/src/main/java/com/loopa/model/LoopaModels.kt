package com.loopa.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

enum class MediaType {
    MOVIE,
    TV,
    ANIME,
}

enum class WatchStatus {
    NONE,
    WATCHING,
    PLAN_TO_WATCH,
    COMPLETED,
    ON_HOLD,
    DROPPED,
}

enum class ArtworkKey {
    HERO_SYNTHWAVE,
    POSTER_ANIME,
    POSTER_THRILLER,
    POSTER_ODYSSEY,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class ExpressivePalette {
    ELECTRIC_LAVENDER,
    COBALT_CORAL,
    ACID_CARDFOLIO,
    SOLAR_AMBER,
    CYAN_SURGE,
}

enum class SearchMode {
    FAST,
    AI_VIBE,
}

enum class RepositoryMode {
    PRODUCTION,
    PREVIEW,
}

@Immutable
data class ThemePreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val palette: ExpressivePalette = ExpressivePalette.ELECTRIC_LAVENDER,
    val useDynamicColor: Boolean = false,
    val duotonePosters: Boolean = false,
)

@Immutable
@Serializable
data class CustomCollection(
    val id: String,
    val name: String,
    val emoji: String = "clapper",
    val accentIndex: Int = 0,
    val mediaIds: List<String> = emptyList(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Immutable
data class Episode(
    val id: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val runtimeMinutes: Int,
    val synopsis: String,
    val watched: Boolean = false,
    val watchedAtMillis: Long? = null,
)

@Immutable
data class Season(
    val seasonNumber: Int,
    val episodes: List<Episode>,
) {
    val watchedCount: Int get() = episodes.count { it.watched }
    val progress: Float get() = if (episodes.isEmpty()) 0f else watchedCount.toFloat() / episodes.size
}

@Immutable
data class CastMember(
    val name: String,
    val character: String = "",
    val profileUrl: String? = null,
)

@Immutable
data class MediaItem(
    val id: String,
    val title: String,
    val mediaType: MediaType,
    val releaseYear: Int,
    val creator: String,
    val genres: List<String>,
    val synopsis: String,
    val runtimeMinutes: Int,
    val communityScore: Double,
    val userRating: Int? = null,
    val watchStatus: WatchStatus = WatchStatus.NONE,
    val seasons: List<Season> = emptyList(),
    val personalNotes: String = "",
    val artworkKey: ArtworkKey = ArtworkKey.POSTER_ODYSSEY,
    val remotePosterUrl: String? = null,
    val remoteBackdropUrl: String? = null,
    val aiMatchPercent: Int = 92,
    val aiReasoning: String = "",
    val vibeTags: List<String> = emptyList(),
    val accentTintIndex: Int = 0,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val watchedDateMillis: Long? = null,
    val totalSeasons: Int = seasons.size,
    val provider: String? = null,
    val cast: List<CastMember> = emptyList(),
) {
    val totalEpisodes: Int
        get() = seasons.sumOf { it.episodes.size }

    val watchedEpisodes: Int
        get() = seasons.sumOf { it.watchedCount }

    val progressFraction: Float
        get() = when {
            mediaType == MediaType.MOVIE -> if (watchStatus == WatchStatus.COMPLETED) 1f else if (watchStatus == WatchStatus.WATCHING) 0.45f else 0f
            totalEpisodes == 0 -> 0f
            else -> (watchedEpisodes.toFloat() / totalEpisodes.toFloat()).coerceIn(0f, 1f)
        }

    val currentSeasonNumber: Int
        get() = seasons.firstOrNull { s -> s.episodes.any { !it.watched } }?.seasonNumber
            ?: seasons.lastOrNull()?.seasonNumber
            ?: 1

    val nextEpisodeNumber: Int
        get() {
            val activeSeason = seasons.firstOrNull { s -> s.episodes.any { !it.watched } }
            return activeSeason?.episodes?.firstOrNull { !it.watched }?.episodeNumber
                ?: seasons.lastOrNull()?.episodes?.size
                ?: 1
        }
}

@Immutable
data class AiSearchMatch(
    val media: MediaItem,
    val matchPercent: Int,
    val reasoning: String,
)

@Immutable
data class SyncQueueState(
    val isOfflineSimulated: Boolean = false,
    val pendingOperationsCount: Int = 0,
    val isSyncing: Boolean = false,
    val lastSyncedAtMillis: Long = System.currentTimeMillis(),
)

@Immutable
data class UserStats(
    val totalHoursLogged: Int = 0,
    val activeTitles: Int = 0,
    val totalEpisodesWatched: Int = 0,
    val averageUserRating: Double = 0.0,
)

data class ImportSummary(
    val importedItems: List<MediaItem>,
    val detectedFormat: String,
)
