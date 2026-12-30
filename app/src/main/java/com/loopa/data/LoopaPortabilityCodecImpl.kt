package com.loopa.data

import com.loopa.model.ArtworkKey
import com.loopa.model.Episode
import com.loopa.model.ImportSummary
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.Season
import com.loopa.model.WatchStatus
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Production-ready client-side Data Portability codec supporting:
 * - Export: Loopa Universal JSON & RFC 4180 CSV
 * - Import: Loopa JSON, Trakt.tv JSON, MyAnimeList XML, Netflix ViewingActivity.csv,
 *   TV Time GDPR CSV, Letterboxd CSV, IMDb CSV, Generic CSV
 */
class LoopaPortabilityCodecImpl : PortabilityCodec {

    override fun exportToJson(items: List<MediaItem>): String {
        val root = JSONObject()
        root.put("schema", "loopa.export.v2.3")
        root.put("exportedAt", System.currentTimeMillis())
        val array = JSONArray()
        items.filter { it.watchStatus != WatchStatus.NONE }.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("mediaType", item.mediaType.name.lowercase())
                    put("releaseYear", item.releaseYear)
                    put("watchStatus", item.watchStatus.name.lowercase())
                    put("userRating", item.userRating ?: JSONObject.NULL)
                    put("watchedEpisodes", item.watchedEpisodes)
                    put("totalEpisodes", item.totalEpisodes)
                    put("personalNotes", item.personalNotes)
                    put("updatedAt", item.updatedAtMillis)
                }
            )
        }
        root.put("items", array)
        return root.toString(2)
    }

    override fun exportToCsv(items: List<MediaItem>): String {
        val sb = StringBuilder()
        sb.appendLine("id,title,media_type,release_year,status,user_rating,watched_episodes,total_episodes,notes,updated_at")
        items.filter { it.watchStatus != WatchStatus.NONE }.forEach { item ->
            sb.append(escapeCsv(item.id)).append(',')
            sb.append(escapeCsv(item.title)).append(',')
            sb.append(escapeCsv(item.mediaType.name.lowercase())).append(',')
            sb.append(item.releaseYear).append(',')
            sb.append(escapeCsv(item.watchStatus.name.lowercase())).append(',')
            sb.append(item.userRating?.toString().orEmpty()).append(',')
            sb.append(item.watchedEpisodes).append(',')
            sb.append(item.totalEpisodes).append(',')
            sb.append(escapeCsv(item.personalNotes)).append(',')
            sb.appendLine(item.updatedAtMillis)
        }
        return sb.toString()
    }

    override fun parseImportPayload(rawText: String): ImportSummary {
        val trimmed = rawText.removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) return ImportSummary(emptyList(), "Empty File")

        return when {
            trimmed.startsWith("<") && trimmed.contains("<myanimelist", ignoreCase = true) ->
                parseMalXml(trimmed)
            trimmed.startsWith("{") || trimmed.startsWith("[") ->
                parseJsonOrTrakt(trimmed)
            else ->
                parseCsvFormats(trimmed)
        }
    }

    private fun parseJsonOrTrakt(raw: String): ImportSummary {
        val parsed = mutableListOf<MediaItem>()
        if (raw.startsWith("{")) {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("items") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val entry = arr.optJSONObject(i) ?: continue
                val title = entry.optString("title").takeIf { it.isNotBlank() } ?: continue
                val type = parseMediaType(entry.optString("mediaType", "movie"))
                val status = parseStatus(entry.optString("watchStatus", "plan_to_watch"))
                val year = entry.optInt("releaseYear", 2024)
                val totalEps = entry.optInt("totalEpisodes", if (type == MediaType.MOVIE) 0 else 12)
                val watchedEps = entry.optInt("watchedEpisodes", 0)
                val rating = if (entry.isNull("userRating")) null else entry.optInt("userRating").takeIf { it in 1..10 }
                parsed.add(
                    buildImportedMedia(
                        id = entry.optString("id").ifBlank { "imp_${UUID.randomUUID().toString().take(8)}" },
                        title = title,
                        mediaType = type,
                        year = year,
                        status = status,
                        rating = rating,
                        totalEpisodes = totalEps,
                        watchedEpisodes = watchedEps,
                        notes = entry.optString("personalNotes", ""),
                    )
                )
            }
            return ImportSummary(parsed, "Loopa JSON")
        }

        // Trakt.tv JSON Array
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val entry = arr.optJSONObject(i) ?: continue
            val movieObj = entry.optJSONObject("movie")
            val showObj = entry.optJSONObject("show")
            val target = movieObj ?: showObj ?: entry
            val title = target.optString("title").takeIf { it.isNotBlank() } ?: continue
            val type = if (showObj != null) MediaType.TV else parseMediaType(entry.optString("type", "movie"))
            val year = target.optInt("year", 2023)
            val rating = entry.optInt("rating", 0).takeIf { it in 1..10 }
            parsed.add(
                buildImportedMedia(
                    id = "trakt_${UUID.randomUUID().toString().take(8)}",
                    title = title,
                    mediaType = type,
                    year = year,
                    status = WatchStatus.COMPLETED,
                    rating = rating,
                    totalEpisodes = if (type == MediaType.MOVIE) 0 else 10,
                    watchedEpisodes = if (type == MediaType.MOVIE) 0 else 10,
                    notes = "Imported from Trakt.tv",
                )
            )
        }
        return ImportSummary(parsed, "Trakt.tv JSON")
    }

    private fun parseMalXml(raw: String): ImportSummary {
        val animeBlocks = Regex("<anime>(.*?)</anime>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .findAll(raw)
        val parsed = animeBlocks.mapNotNull { match ->
            val block = match.groupValues[1]
            val title = extractXmlTag(block, "series_title") ?: return@mapNotNull null
            val statusStr = extractXmlTag(block, "my_status") ?: "Plan to Watch"
            val score = extractXmlTag(block, "my_score")?.toIntOrNull()?.takeIf { it in 1..10 }
            val watched = extractXmlTag(block, "my_watched_episodes")?.toIntOrNull() ?: 0
            val total = extractXmlTag(block, "series_episodes")?.toIntOrNull()?.coerceAtLeast(watched).let {
                if (it == null || it == 0) 12 else it
            }
            buildImportedMedia(
                id = "mal_${UUID.randomUUID().toString().take(8)}",
                title = title,
                mediaType = MediaType.ANIME,
                year = 2024,
                status = parseStatus(statusStr),
                rating = score,
                totalEpisodes = total,
                watchedEpisodes = watched,
                notes = "Imported from MyAnimeList XML",
            )
        }.toList()
        return ImportSummary(parsed, "MyAnimeList XML")
    }

    private fun parseCsvFormats(raw: String): ImportSummary {
        val lines = raw.lines().filter { it.isNotBlank() }
        if (lines.size < 2) return ImportSummary(emptyList(), "CSV")
        val rawHeaders = parseCsvRow(lines.first()).map { it.removePrefix("\uFEFF").trim().lowercase(Locale.US) }
        val normalizedHeaders = rawHeaders.map { it.replace(Regex("[\\s-]+"), "_") }

        val isLoopaCsv = normalizedHeaders.contains("id") && normalizedHeaders.contains("media_type")
        val isLetterboxd = rawHeaders.contains("letterboxd uri") || (rawHeaders.contains("name") && rawHeaders.contains("year"))
        val isImdb = rawHeaders.contains("const") && rawHeaders.contains("title type")
        val isTvTime = !isLoopaCsv && !isLetterboxd && !isImdb && (
            normalizedHeaders.contains("show_name") ||
                normalizedHeaders.contains("series_name") ||
                normalizedHeaders.contains("tv_show_name") ||
                normalizedHeaders.contains("movie_name") ||
                (normalizedHeaders.contains("episode_number") && normalizedHeaders.contains("season_number")) ||
                (normalizedHeaders.contains("watched_at") && (
                    normalizedHeaders.contains("episode") ||
                        normalizedHeaders.contains("show") ||
                        normalizedHeaders.contains("series") ||
                        normalizedHeaders.contains("type") ||
                        normalizedHeaders.contains("entity_type")
                    ))
            )
        val isNetflix = !isLoopaCsv && !isLetterboxd && !isImdb && !isTvTime &&
            (rawHeaders == listOf("title", "date") || (
                rawHeaders.contains("title") &&
                    rawHeaders.contains("date") &&
                    rawHeaders.size <= 3 &&
                    normalizedHeaders.none { it in setOf("year", "release_year", "type", "media_type", "status", "rating") }
                ))

        if (isNetflix) return parseNetflixCsv(lines, rawHeaders)
        if (isTvTime) return parseTvTimeCsv(lines, normalizedHeaders)

        val headers = rawHeaders
        val formatLabel = when {
            isLetterboxd -> "Letterboxd CSV"
            isImdb -> "IMDb CSV"
            else -> "Loopa CSV"
        }

        val titleIdx = headers.indexOfFirst { it == "title" || it == "name" }.coerceAtLeast(0)
        val yearIdx = headers.indexOfFirst { it == "release_year" || it == "year" }
        val typeIdx = headers.indexOfFirst { it == "media_type" || it == "title type" || it == "type" }
        val statusIdx = headers.indexOfFirst { it == "status" || it == "watch_status" }
        val ratingIdx = headers.indexOfFirst { it == "user_rating" || it == "your rating" || it == "rating" }

        val parsed = lines.drop(1).mapNotNull { line ->
            val cols = parseCsvRow(line)
            val title = cols.getOrNull(titleIdx)?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val year = cols.getOrNull(yearIdx)?.trim()?.toIntOrNull() ?: 2024
            val type = parseMediaType(cols.getOrNull(typeIdx).orEmpty())
            val status = parseStatus(cols.getOrNull(statusIdx) ?: "completed")
            val rawRating = cols.getOrNull(ratingIdx)?.trim()?.toDoubleOrNull()
            val normalizedRating = rawRating?.let {
                if (formatLabel == "Letterboxd CSV" && it <= 5.0) (it * 2).toInt().coerceIn(1, 10)
                else it.toInt().coerceIn(1, 10)
            }
            buildImportedMedia(
                id = "csv_${UUID.randomUUID().toString().take(8)}",
                title = title,
                mediaType = type,
                year = year,
                status = status,
                rating = normalizedRating,
                totalEpisodes = if (type == MediaType.MOVIE) 0 else 10,
                watchedEpisodes = if (status == WatchStatus.COMPLETED && type != MediaType.MOVIE) 10 else 0,
                notes = "Imported via $formatLabel",
            )
        }
        return ImportSummary(parsed, formatLabel)
    }

    /**
     * Parses Netflix `ViewingActivity.csv` exports (`Title,Date`).
     * Supports `"Show Name: Season 1: Episode Title"`, `"Show Name: Limited Series: Episode Title"`,
     * shows with colons in their name, and standalone movie titles (including `"Dune: Part Two"`).
     * Deduplicates episodes per show and movies by normalized title.
     */
    private fun parseNetflixCsv(lines: List<String>, headers: List<String>): ImportSummary {
        val titleIdx = headers.indexOfFirst { it == "title" }.takeIf { it >= 0 } ?: 0
        val dateIdx = headers.indexOfFirst { it == "date" }.takeIf { it >= 0 } ?: 1

        data class ShowAccum(
            val title: String,
            val episodes: LinkedHashMap<Pair<Int, String>, Pair<String, Long?>> = linkedMapOf(),
            var latestDateMillis: Long? = null,
            var earliestYear: Int? = null,
        )

        data class MovieAccum(
            val title: String,
            var latestDateMillis: Long? = null,
            var earliestYear: Int? = null,
        )

        val shows = linkedMapOf<String, ShowAccum>()
        val movies = linkedMapOf<String, MovieAccum>()

        lines.drop(1).forEach { line ->
            val cols = parseCsvRow(line)
            val rawTitle = cols.getOrNull(titleIdx)?.trim()?.takeIf { it.isNotBlank() } ?: return@forEach
            val dateMillis = parseFlexibleDateMillis(cols.getOrNull(dateIdx))
            val parsedYear = dateMillis?.let(::extractYear)

            val parsedSeries = parseNetflixSeriesEntry(rawTitle)
            if (parsedSeries != null) {
                val (showTitle, seasonNumber, episodeTitle) = parsedSeries
                val showKey = showTitle.lowercase(Locale.US)
                val accum = shows.getOrPut(showKey) { ShowAccum(title = showTitle) }
                val epKey = seasonNumber to episodeTitle.lowercase(Locale.US)
                val existingEp = accum.episodes[epKey]
                if (existingEp == null) {
                    accum.episodes[epKey] = episodeTitle to dateMillis
                } else if (dateMillis != null && (existingEp.second == null || dateMillis > existingEp.second!!)) {
                    accum.episodes[epKey] = episodeTitle to dateMillis
                }
                if (dateMillis != null && (accum.latestDateMillis == null || dateMillis > accum.latestDateMillis!!)) {
                    accum.latestDateMillis = dateMillis
                }
                if (parsedYear != null && (accum.earliestYear == null || parsedYear < accum.earliestYear!!)) {
                    accum.earliestYear = parsedYear
                }
            } else {
                val movieKey = rawTitle.lowercase(Locale.US)
                val accum = movies.getOrPut(movieKey) { MovieAccum(title = rawTitle) }
                if (dateMillis != null && (accum.latestDateMillis == null || dateMillis > accum.latestDateMillis!!)) {
                    accum.latestDateMillis = dateMillis
                }
                if (parsedYear != null && (accum.earliestYear == null || parsedYear < accum.earliestYear!!)) {
                    accum.earliestYear = parsedYear
                }
            }
        }

        val items = mutableListOf<MediaItem>()
        shows.values.forEach { show ->
            val id = "nflx_tv_${UUID.randomUUID().toString().take(8)}"
            val groupedBySeason = show.episodes.entries
                .groupBy { it.key.first }
                .toSortedMap()
            val seasons = groupedBySeason.map { (seasonNum, epEntries) ->
                Season(
                    seasonNumber = seasonNum,
                    episodes = epEntries.take(100).mapIndexed { index, entry ->
                        val epNum = index + 1
                        Episode(
                            id = "${id}_s${seasonNum}e$epNum",
                            seasonNumber = seasonNum,
                            episodeNumber = epNum,
                            title = entry.value.first.ifBlank { "Episode $epNum" },
                            runtimeMinutes = 48,
                            synopsis = "Imported from Netflix ViewingActivity.csv.",
                            watched = true,
                            watchedAtMillis = entry.value.second,
                        )
                    }
                )
            }
            val totalWatched = show.episodes.size
            items.add(
                MediaItem(
                    id = id,
                    title = show.title,
                    mediaType = MediaType.TV,
                    releaseYear = show.earliestYear ?: 2024,
                    creator = "Netflix Import",
                    genres = listOf("Tv"),
                    synopsis = "Imported from Netflix ViewingActivity.csv ($totalWatched episodes watched).",
                    runtimeMinutes = 48,
                    communityScore = 8.4,
                    userRating = null,
                    watchStatus = WatchStatus.WATCHING,
                    seasons = seasons,
                    personalNotes = "Imported via Netflix CSV ($totalWatched episodes watched)",
                    artworkKey = ArtworkKey.POSTER_THRILLER,
                    aiMatchPercent = 88,
                    aiReasoning = "Added from your Netflix viewing activity export.",
                    vibeTags = listOf("Imported", "Netflix"),
                    watchedDateMillis = show.latestDateMillis,
                    totalSeasons = seasons.size,
                )
            )
        }

        movies.values.forEach { movie ->
            items.add(
                buildImportedMedia(
                    id = "nflx_mov_${UUID.randomUUID().toString().take(8)}",
                    title = movie.title,
                    mediaType = MediaType.MOVIE,
                    year = movie.earliestYear ?: 2024,
                    status = WatchStatus.COMPLETED,
                    rating = null,
                    totalEpisodes = 0,
                    watchedEpisodes = 0,
                    notes = "Imported via Netflix CSV",
                    watchedDateMillis = movie.latestDateMillis,
                )
            )
        }

        return ImportSummary(items, "Netflix CSV")
    }

    /**
     * Parses a Netflix ViewingActivity title string into `(showTitle, seasonNumber, episodeTitle)`
     * or returns null if the entry represents a standalone movie.
     */
    private fun parseNetflixSeriesEntry(rawTitle: String): Triple<String, Int, String>? {
        val parts = rawTitle.split(":").map { it.trim() }
        if (parts.size < 2) return null

        val seasonMarkerRegex = Regex(
            "^(?:season|series|part|volume|vol\\.?|book|collection)\\s+\\d+(?:\\s+.*)?$|^(?:limited\\s+series|miniseries|mini-series)$",
            RegexOption.IGNORE_CASE,
        )
        val looseSeasonRegex = Regex("^(?:season|series|book|volume|vol\\.?|collection)\\b", RegexOption.IGNORE_CASE)

        // Find a middle segment that marks a season/limited series (supports colons in show title).
        val midSeasonIdx = (1 until parts.lastIndex).firstOrNull { idx ->
            seasonMarkerRegex.matches(parts[idx]) || looseSeasonRegex.matches(parts[idx])
        }
        if (midSeasonIdx != null) {
            val showTitle = parts.take(midSeasonIdx).joinToString(": ").trim()
            if (showTitle.isBlank()) return null
            val seasonNumber = Regex("\\d+").find(parts[midSeasonIdx])?.value?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val episodeTitle = parts.drop(midSeasonIdx + 1).joinToString(": ").trim().ifBlank { "Episode" }
            return Triple(showTitle, seasonNumber, episodeTitle)
        }

        // Handle rare 2-part `"Show Name: Limited Series"` or `"Show Name: Season 1"` entries.
        if (parts.size == 2 && Regex("^(?:season\\s+\\d+|limited\\s+series|miniseries|mini-series)$", RegexOption.IGNORE_CASE).matches(parts[1])) {
            val showTitle = parts[0].trim()
            if (showTitle.isBlank()) return null
            val seasonNumber = Regex("\\d+").find(parts[1])?.value?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            return Triple(showTitle, seasonNumber, "Episode 1")
        }

        return null
    }

    /**
     * Parses TV Time GDPR export CSVs (`tracking-prod-records.csv` and common variants).
     * Supports both TV/anime episode tracking rows and movie rows.
     */
    private fun parseTvTimeCsv(lines: List<String>, headers: List<String>): ImportSummary {
        fun colIndex(vararg names: String): Int =
            headers.indexOfFirst { it in names }

        val showIdx = colIndex("show_name", "series_name", "tv_show_name", "show", "series")
        val movieIdx = colIndex("movie_name", "film_name")
        val titleIdx = colIndex("title", "name", "media_title")
        val typeIdx = colIndex("type", "entity_type", "media_type", "record_type")
        val seasonIdx = colIndex("season_number", "season", "season_num")
        val episodeIdx = colIndex("episode_number", "episode", "episode_num")
        val epTitleIdx = colIndex("episode_name", "episode_title")
        val watchedAtIdx = colIndex("watched_at", "date", "updated_at", "created_at", "first_aired")
        val statusIdx = colIndex("status", "watch_status", "state")
        val ratingIdx = colIndex("rating", "user_rating", "score")
        val yearIdx = colIndex("year", "release_year")

        val ignoredEventTypes = setOf("comment", "follow", "user", "emotion", "character", "profile", "list")

        data class TvShowAccum(
            val title: String,
            val episodes: LinkedHashMap<Pair<Int, String>, Triple<Int, String, Long?>> = linkedMapOf(),
            var status: WatchStatus = WatchStatus.WATCHING,
            var rating: Int? = null,
            var year: Int? = null,
            var latestDateMillis: Long? = null,
        )

        data class TvMovieAccum(
            val title: String,
            var status: WatchStatus = WatchStatus.COMPLETED,
            var rating: Int? = null,
            var year: Int? = null,
            var latestDateMillis: Long? = null,
        )

        val shows = linkedMapOf<String, TvShowAccum>()
        val movies = linkedMapOf<String, TvMovieAccum>()

        lines.drop(1).forEach { line ->
            val cols = parseCsvRow(line)
            val rawType = cols.getOrNull(typeIdx)?.trim()?.lowercase(Locale.US).orEmpty()
            if (rawType in ignoredEventTypes) return@forEach

            val showName = cols.getOrNull(showIdx)?.trim().orEmpty()
            val movieName = cols.getOrNull(movieIdx)?.trim().orEmpty()
            val genericTitle = cols.getOrNull(titleIdx)?.trim().orEmpty()
            val rawSeason = cols.getOrNull(seasonIdx)?.trim()
            val rawEpisode = cols.getOrNull(episodeIdx)?.trim()
            val rawEpTitle = cols.getOrNull(epTitleIdx)?.trim().orEmpty()
            val dateMillis = parseFlexibleDateMillis(cols.getOrNull(watchedAtIdx))
            val parsedYear = cols.getOrNull(yearIdx)?.trim()?.take(4)?.toIntOrNull()
                ?: dateMillis?.let(::extractYear)
            val parsedRating = cols.getOrNull(ratingIdx)?.trim()?.toDoubleOrNull()?.let { r ->
                when {
                    r <= 0.0 -> null
                    r <= 5.0 -> (r * 2).toInt().coerceIn(1, 10)
                    else -> r.toInt().coerceIn(1, 10)
                }
            }
            val rawStatus = cols.getOrNull(statusIdx)?.trim().orEmpty()

            val isEpisodeRow = showName.isNotBlank() ||
                rawType.contains("episode") ||
                rawType.contains("show") ||
                rawType.contains("series") ||
                rawType.contains("tv") ||
                rawType.contains("anime") ||
                !rawSeason.isNullOrBlank() ||
                !rawEpisode.isNullOrBlank()

            if (isEpisodeRow) {
                val resolvedTitle = showName.ifBlank { genericTitle }
                if (resolvedTitle.isBlank()) return@forEach
                val key = resolvedTitle.lowercase(Locale.US)
                val accum = shows.getOrPut(key) { TvShowAccum(title = resolvedTitle) }
                val seasonNum = rawSeason?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                val epNum = rawEpisode?.toIntOrNull()?.coerceAtLeast(1)
                val epDedupId = epNum?.toString() ?: rawEpTitle.lowercase(Locale.US).ifBlank { "1" }
                val epKey = seasonNum to epDedupId
                val resolvedEpTitle = rawEpTitle.ifBlank {
                    epNum?.let { "Episode $it" } ?: "Episode"
                }
                accum.episodes[epKey] = Triple(epNum ?: (accum.episodes.size + 1), resolvedEpTitle, dateMillis)
                if (rawStatus.isNotBlank()) accum.status = parseStatus(rawStatus)
                if (parsedRating != null) accum.rating = parsedRating
                if (parsedYear != null && (accum.year == null || parsedYear < accum.year!!)) accum.year = parsedYear
                if (dateMillis != null && (accum.latestDateMillis == null || dateMillis > accum.latestDateMillis!!)) {
                    accum.latestDateMillis = dateMillis
                }
            } else {
                val resolvedTitle = movieName.ifBlank { genericTitle }
                if (resolvedTitle.isBlank()) return@forEach
                val key = resolvedTitle.lowercase(Locale.US)
                val accum = movies.getOrPut(key) { TvMovieAccum(title = resolvedTitle) }
                if (rawStatus.isNotBlank()) accum.status = parseStatus(rawStatus)
                if (parsedRating != null) accum.rating = parsedRating
                if (parsedYear != null && (accum.year == null || parsedYear < accum.year!!)) accum.year = parsedYear
                if (dateMillis != null && (accum.latestDateMillis == null || dateMillis > accum.latestDateMillis!!)) {
                    accum.latestDateMillis = dateMillis
                }
            }
        }

        val items = mutableListOf<MediaItem>()
        shows.values.forEach { show ->
            val id = "tvt_tv_${UUID.randomUUID().toString().take(8)}"
            val groupedBySeason = show.episodes.entries
                .groupBy { it.key.first }
                .toSortedMap()
            val seasons = groupedBySeason.map { (seasonNum, epEntries) ->
                Season(
                    seasonNumber = seasonNum,
                    episodes = epEntries
                        .sortedBy { it.value.first }
                        .take(100)
                        .mapIndexed { idx, entry ->
                            val epNum = entry.value.first.takeIf { it > 0 } ?: (idx + 1)
                            Episode(
                                id = "${id}_s${seasonNum}e$epNum",
                                seasonNumber = seasonNum,
                                episodeNumber = epNum,
                                title = entry.value.second,
                                runtimeMinutes = 45,
                                synopsis = "Imported from TV Time GDPR CSV.",
                                watched = true,
                                watchedAtMillis = entry.value.third,
                            )
                        }
                )
            }
            val totalWatched = show.episodes.size
            items.add(
                MediaItem(
                    id = id,
                    title = show.title,
                    mediaType = MediaType.TV,
                    releaseYear = show.year ?: 2024,
                    creator = "TV Time Import",
                    genres = listOf("Tv"),
                    synopsis = "Imported from TV Time export ($totalWatched episodes watched).",
                    runtimeMinutes = 45,
                    communityScore = 8.4,
                    userRating = show.rating,
                    watchStatus = show.status,
                    seasons = seasons,
                    personalNotes = "Imported via TV Time CSV ($totalWatched episodes watched)",
                    artworkKey = ArtworkKey.POSTER_THRILLER,
                    aiMatchPercent = 88,
                    aiReasoning = "Added from your TV Time GDPR export.",
                    vibeTags = listOf("Imported", "TV Time"),
                    watchedDateMillis = show.latestDateMillis,
                    totalSeasons = seasons.size,
                )
            )
        }

        movies.values.forEach { movie ->
            items.add(
                buildImportedMedia(
                    id = "tvt_mov_${UUID.randomUUID().toString().take(8)}",
                    title = movie.title,
                    mediaType = MediaType.MOVIE,
                    year = movie.year ?: 2024,
                    status = movie.status,
                    rating = movie.rating,
                    totalEpisodes = 0,
                    watchedEpisodes = 0,
                    notes = "Imported via TV Time CSV",
                    watchedDateMillis = movie.latestDateMillis,
                )
            )
        }

        return ImportSummary(items, "TV Time CSV")
    }

    private fun parseFlexibleDateMillis(raw: String?): Long? {
        val clean = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd",
            "M/d/yy",
            "M/d/yyyy",
            "dd/MM/yyyy",
        )
        val normalized = if (clean.contains('T') && clean.contains('.')) {
            clean.substringBefore('.') + if (clean.endsWith("Z")) "Z" else ""
        } else {
            clean
        }
        for (pattern in patterns) {
            val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = runCatching { fmt.parse(normalized) }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }

    private fun extractYear(millis: Long): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = millis
        return cal.get(Calendar.YEAR)
    }

    private fun extractXmlTag(block: String, tag: String): String? {
        val regex = Regex("<$tag>(?:<!\\[CDATA\\[)?(.*?)(?:]]>)?</$tag>", RegexOption.IGNORE_CASE)
        return regex.find(block)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun parseMediaType(raw: String): MediaType = when {
        raw.contains("anime", ignoreCase = true) -> MediaType.ANIME
        raw.contains("tv", ignoreCase = true) || raw.contains("series", ignoreCase = true) || raw.contains("show", ignoreCase = true) -> MediaType.TV
        else -> MediaType.MOVIE
    }

    private fun parseStatus(raw: String): WatchStatus = when {
        raw.contains("watch", ignoreCase = true) && !raw.contains("plan", ignoreCase = true) -> WatchStatus.WATCHING
        raw.contains("plan", ignoreCase = true) || raw.contains("up", ignoreCase = true) -> WatchStatus.PLAN_TO_WATCH
        raw.contains("complete", ignoreCase = true) -> WatchStatus.COMPLETED
        raw.contains("hold", ignoreCase = true) -> WatchStatus.ON_HOLD
        raw.contains("drop", ignoreCase = true) -> WatchStatus.DROPPED
        else -> WatchStatus.PLAN_TO_WATCH
    }

    private fun buildImportedMedia(
        id: String,
        title: String,
        mediaType: MediaType,
        year: Int,
        status: WatchStatus,
        rating: Int?,
        totalEpisodes: Int,
        watchedEpisodes: Int,
        notes: String,
        watchedDateMillis: Long? = null,
    ): MediaItem {
        val seasons = if (mediaType == MediaType.MOVIE || totalEpisodes <= 0) {
            emptyList()
        } else {
            listOf(
                Season(
                    seasonNumber = 1,
                    episodes = (1..totalEpisodes.coerceAtMost(24)).map { ep ->
                        Episode(
                            id = "${id}_s1e$ep",
                            seasonNumber = 1,
                            episodeNumber = ep,
                            title = "Episode $ep",
                            runtimeMinutes = if (mediaType == MediaType.ANIME) 24 else 48,
                            synopsis = "Imported episode entry ready for metadata enrichment.",
                            watched = ep <= watchedEpisodes,
                        )
                    }
                )
            )
        }
        val artwork = when (mediaType) {
            MediaType.ANIME -> ArtworkKey.POSTER_ANIME
            MediaType.TV -> ArtworkKey.POSTER_THRILLER
            MediaType.MOVIE -> ArtworkKey.POSTER_ODYSSEY
        }
        return MediaItem(
            id = id,
            title = title,
            mediaType = mediaType,
            releaseYear = year,
            creator = "Imported Library",
            genres = listOf(mediaType.name.lowercase().replaceFirstChar { it.uppercase() }),
            synopsis = "Imported into your Loopa watchlist. Ready for live TMDB / Jikan metadata enrichment.",
            runtimeMinutes = if (mediaType == MediaType.MOVIE) 118 else if (mediaType == MediaType.ANIME) 24 else 48,
            communityScore = 8.4,
            userRating = rating,
            watchStatus = status,
            seasons = seasons,
            personalNotes = notes,
            artworkKey = artwork,
            aiMatchPercent = 88,
            aiReasoning = "Added from your personal archive import.",
            vibeTags = listOf("Imported", "Archive"),
            watchedDateMillis = watchedDateMillis,
        )
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    private fun parseCsvRow(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }
}
