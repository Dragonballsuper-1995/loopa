package com.loopa.model

import com.loopa.util.TmdbUrlHelper
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlin.math.absoluteValue

@JsonClass(generateAdapter = true)
data class WatchProvider(
    @param:Json(name = "providerId") val providerId: Int = 0,
    @param:Json(name = "name") val name: String = "",
    @param:Json(name = "logoUrl") val logoUrl: String? = null,
    @param:Json(name = "webUrl") val webUrl: String? = null,
    @param:Json(name = "androidPackage") val androidPackage: String? = null,
)

@JsonClass(generateAdapter = true)
data class WatchProvidersResponse(
    @param:Json(name = "provider") val provider: String? = "tmdb",
    @param:Json(name = "mediaType") val mediaType: String? = null,
    @param:Json(name = "tmdbId") val tmdbId: Int? = null,
    @param:Json(name = "region") val region: String? = null,
    @param:Json(name = "requestedRegion") val requestedRegion: String? = null,
    @param:Json(name = "fallbackUsed") val fallbackUsed: Boolean? = false,
    @param:Json(name = "link") val link: String? = null,
    @param:Json(name = "flatrate") val flatrate: List<WatchProvider>? = emptyList(),
    @param:Json(name = "rent") val rent: List<WatchProvider>? = emptyList(),
    @param:Json(name = "buy") val buy: List<WatchProvider>? = emptyList(),
    @param:Json(name = "free") val free: List<WatchProvider>? = emptyList(),
) {
    val hasAnyProvider: Boolean
        get() = !flatrate.isNullOrEmpty() || !free.isNullOrEmpty() || !rent.isNullOrEmpty() || !buy.isNullOrEmpty()

    /**
     * Returns deduplicated providers ordered flatrate -> free -> rent -> buy.
     */
    fun allOrdered(maxCount: Int = 12): List<WatchProvider> {
        val seen = mutableSetOf<String>()
        val ordered = mutableListOf<WatchProvider>()
        (flatrate.orEmpty() + free.orEmpty() + rent.orEmpty() + buy.orEmpty()).forEach { entry ->
            val key = entry.name.trim().lowercase()
            if (key.isNotEmpty() && seen.add(key)) {
                ordered.add(entry)
            }
        }
        return ordered.take(maxCount)
    }
}

/**
 * Normalized media details payload returned by Cloudflare Worker `/api/media/details`.
 * Mirrors `ai-proxy-worker/src/utils/normalizer.js` -> `normalizeForDetails()`.
 */
@JsonClass(generateAdapter = true)
data class MediaDetailsResponse(
    @param:Json(name = "id") val id: Int,
    @param:Json(name = "provider") val provider: String? = "tmdb",
    @param:Json(name = "mediaType") val mediaType: String? = "movie",
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "posterUrl") val posterUrl: String? = null,
    @param:Json(name = "backdropUrl") val backdropUrl: String? = null,
    @param:Json(name = "year") val year: String? = null,
    @param:Json(name = "score") val score: Double? = null,
    @param:Json(name = "synopsis") val synopsis: String? = null,
    @param:Json(name = "genres") val genres: List<String>? = emptyList(),
    @param:Json(name = "totalEpisodes") val totalEpisodes: Int? = 0,
    @param:Json(name = "totalSeasons") val totalSeasons: Int? = 0,
    @param:Json(name = "status") val status: String? = null,
    @param:Json(name = "tagline") val tagline: String? = null,
    @param:Json(name = "runtime") val runtime: String? = null,
    @param:Json(name = "watchProviders") val watchProviders: WatchProvidersResponse? = null,
) {
    fun parsedRuntimeMinutes(defaultMinutes: Int): Int {
        val digits = runtime?.replace(Regex("\\D+"), "")?.toIntOrNull()
        return digits?.takeIf { it > 0 } ?: defaultMinutes
    }

    fun toMediaItem(existing: MediaItem? = null): MediaItem {
        val resolvedType = when (mediaType?.lowercase()?.trim()) {
            "tv" -> MediaType.TV
            "anime" -> MediaType.ANIME
            "movie" -> MediaType.MOVIE
            else -> existing?.mediaType ?: MediaType.MOVIE
        }
        val defaultRuntime = when (resolvedType) {
            MediaType.MOVIE -> 120
            MediaType.ANIME -> 24
            MediaType.TV -> 45
        }
        val resolvedRuntime = parsedRuntimeMinutes(existing?.runtimeMinutes ?: defaultRuntime)
        val resolvedPoster = TmdbUrlHelper.posterUrl(posterUrl, "w500") ?: existing?.remotePosterUrl
        val resolvedBackdrop = TmdbUrlHelper.backdropUrl(backdropUrl, "w1280") ?: existing?.remoteBackdropUrl
        val resolvedYear = year?.trim()?.take(4)?.toIntOrNull() ?: existing?.releaseYear ?: 2024
        val resolvedGenres = genres?.map { it.trim() }?.filter { it.isNotEmpty() }?.takeIf { it.isNotEmpty() }
            ?: existing?.genres
            ?: listOf(resolvedType.name.lowercase().replaceFirstChar { it.uppercase() })
        val resolvedSeasonsCount = (totalSeasons ?: 0).coerceAtLeast(existing?.totalSeasons ?: 0)
        val epCount = (totalEpisodes ?: 0).coerceAtLeast(existing?.totalEpisodes ?: 0)

        val builtSeasons = when {
            resolvedType == MediaType.MOVIE -> emptyList()
            existing != null && existing.seasons.isNotEmpty() && existing.totalEpisodes >= epCount -> existing.seasons
            epCount > 0 -> {
                val sCount = resolvedSeasonsCount.coerceAtLeast(1)
                val epsPerSeason = (epCount / sCount).coerceAtLeast(1)
                val existingWatched = existing?.seasons
                    ?.flatMap { s -> s.episodes.filter { it.watched }.map { s.seasonNumber to it.episodeNumber } }
                    ?.toSet()
                    ?: emptySet()
                (1..sCount).map { sNum ->
                    val countForSeason = if (sNum == sCount) (epCount - (sCount - 1) * epsPerSeason).coerceAtLeast(1) else epsPerSeason
                    Season(
                        seasonNumber = sNum,
                        episodes = (1..countForSeason).map { epNum ->
                            Episode(
                                id = "${resolvedType.name.lowercase()}_${id}_s${sNum}_e${epNum}",
                                seasonNumber = sNum,
                                episodeNumber = epNum,
                                title = "Episode $epNum",
                                runtimeMinutes = resolvedRuntime,
                                synopsis = "Season $sNum Episode $epNum",
                                watched = existingWatched.contains(sNum to epNum),
                            )
                        }
                    )
                }
            }
            else -> existing?.seasons ?: emptyList()
        }

        val resolvedSynopsis = synopsis?.takeIf { it.isNotBlank() }
            ?: existing?.synopsis
            ?: "No synopsis available."
        val resolvedCreator = existing?.creator?.takeIf {
            it.isNotBlank() && it !in listOf("TMDB", "ANILIST", "KITSU", "JIKAN", "TMDB / AI", "Creator")
        } ?: (provider?.uppercase() ?: "Loopa")

        return MediaItem(
            id = existing?.id ?: "${resolvedType.name.lowercase()}_$id",
            title = title?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.title ?: "Unknown Title",
            mediaType = resolvedType,
            releaseYear = resolvedYear,
            creator = resolvedCreator,
            genres = resolvedGenres,
            synopsis = resolvedSynopsis,
            runtimeMinutes = resolvedRuntime,
            communityScore = score ?: existing?.communityScore ?: 0.0,
            userRating = existing?.userRating,
            watchStatus = existing?.watchStatus ?: WatchStatus.NONE,
            seasons = builtSeasons,
            personalNotes = existing?.personalNotes ?: "",
            artworkKey = existing?.artworkKey ?: when (resolvedType) {
                MediaType.ANIME -> ArtworkKey.POSTER_ANIME
                MediaType.TV -> ArtworkKey.POSTER_THRILLER
                MediaType.MOVIE -> ArtworkKey.POSTER_ODYSSEY
            },
            remotePosterUrl = resolvedPoster,
            remoteBackdropUrl = resolvedBackdrop,
            aiMatchPercent = existing?.aiMatchPercent ?: 92,
            aiReasoning = existing?.aiReasoning?.takeIf { it.isNotBlank() } ?: tagline.orEmpty(),
            vibeTags = existing?.vibeTags?.takeIf { it.isNotEmpty() } ?: resolvedGenres,
            accentTintIndex = existing?.accentTintIndex ?: (id % 5).absoluteValue,
            updatedAtMillis = existing?.updatedAtMillis ?: System.currentTimeMillis(),
            watchedDateMillis = existing?.watchedDateMillis,
            totalSeasons = if (resolvedType == MediaType.MOVIE) 0 else maxOf(resolvedSeasonsCount, builtSeasons.size),
            provider = provider?.lowercase() ?: existing?.provider,
        )
    }
}
