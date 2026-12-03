package com.example.data

import com.example.model.ArtworkKey
import com.example.model.Episode
import com.example.model.ImportSummary
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.model.Season
import com.example.model.WatchStatus
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Production-ready client-side Data Portability codec supporting:
 * - Export: Loopa Universal JSON & RFC 4180 CSV
 * - Import: Loopa JSON, Trakt.tv JSON, MyAnimeList XML, Letterboxd CSV, IMDb CSV, Generic CSV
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
        val trimmed = rawText.trim()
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
        val headers = parseCsvRow(lines.first()).map { it.trim().lowercase() }

        val formatLabel = when {
            headers.contains("letterboxd uri") || (headers.contains("name") && headers.contains("year")) -> "Letterboxd CSV"
            headers.contains("const") && headers.contains("title type") -> "IMDb CSV"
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
