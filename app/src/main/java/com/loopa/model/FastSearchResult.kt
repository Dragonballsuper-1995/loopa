package com.loopa.model

import com.loopa.util.TmdbUrlHelper
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlin.math.absoluteValue

@JsonClass(generateAdapter = true)
data class FastSearchResult(
    @param:Json(name = "id") val id: Int,
    @param:Json(name = "mediaType") val mediaType: String?,
    @param:Json(name = "provider") val provider: String?,
    @param:Json(name = "title") val title: String?,
    @param:Json(name = "posterUrl") val posterUrl: String?,
    @param:Json(name = "year") val year: String?,
    @param:Json(name = "score") val score: Double?,
    @param:Json(name = "isAiMatch") val isAiMatch: Boolean? = false,
    @param:Json(name = "aiReason") val aiReason: String? = null
) {
    fun toTmdbMovie(): TmdbMovie {
        val cleanPosterPath = TmdbUrlHelper.cleanPath(posterUrl)

        return TmdbMovie(
            id = id,
            title = title,
            name = title,
            overview = if (isAiMatch == true) "[AI Match] ${aiReason ?: ""}" else null,
            posterPath = if (cleanPosterPath.isNullOrEmpty()) null else cleanPosterPath,
            backdropPath = null,
            voteAverage = score,
            releaseDate = year,
            firstAirDate = year,
            mediaType = mediaType,
            popularity = 0.0,
            genreIds = null
        )
    }

    fun toMediaItem(): MediaItem {
        val resolvedType = when (mediaType?.lowercase()?.trim()) {
            "tv" -> MediaType.TV
            "anime" -> MediaType.ANIME
            else -> MediaType.MOVIE
        }
        val cleanPoster = TmdbUrlHelper.posterUrl(posterUrl, "w342")
        val resolvedYear = year?.trim()?.take(4)?.toIntOrNull() ?: 2024
        val resolvedProvider = provider?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            ?: if (resolvedType == MediaType.ANIME) "anilist" else "tmdb"

        return MediaItem(
            id = "${resolvedType.name.lowercase()}_$id",
            title = title?.trim()?.takeIf { it.isNotEmpty() } ?: "Unknown Title",
            mediaType = resolvedType,
            releaseYear = resolvedYear,
            creator = resolvedProvider.uppercase(),
            genres = listOf(resolvedType.name.lowercase().replaceFirstChar { it.uppercase() }),
            synopsis = aiReason?.takeIf { it.isNotBlank() } ?: "Tap to hydrate full metadata and episodes.",
            runtimeMinutes = when (resolvedType) {
                MediaType.MOVIE -> 120
                MediaType.ANIME -> 24
                MediaType.TV -> 45
            },
            communityScore = score ?: 0.0,
            watchStatus = WatchStatus.NONE,
            artworkKey = when (resolvedType) {
                MediaType.ANIME -> ArtworkKey.POSTER_ANIME
                MediaType.TV -> ArtworkKey.POSTER_THRILLER
                MediaType.MOVIE -> ArtworkKey.POSTER_ODYSSEY
            },
            remotePosterUrl = cleanPoster,
            remoteBackdropUrl = null,
            aiMatchPercent = if (isAiMatch == true) 96 else 88,
            aiReasoning = aiReason?.takeIf { it.isNotBlank() } ?: "",
            vibeTags = listOfNotNull(resolvedType.name, resolvedProvider.uppercase()),
            accentTintIndex = (id % 5).absoluteValue,
            updatedAtMillis = System.currentTimeMillis(),
            totalSeasons = if (resolvedType == MediaType.MOVIE) 0 else 1,
            provider = resolvedProvider,
        )
    }
}
