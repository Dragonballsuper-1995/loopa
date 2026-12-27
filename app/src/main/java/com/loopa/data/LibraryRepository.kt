package com.loopa.data

import android.util.Log
import com.loopa.db.MediaItemDao
import com.loopa.db.MediaItemEntity
import com.loopa.db.WatchedEpisodeDao
import com.loopa.db.WatchedEpisodeEntity
import com.loopa.model.ArtworkKey
import com.loopa.model.CustomCollection
import com.loopa.model.Episode
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.RemoteCollection
import com.loopa.model.RemoteMediaItem
import com.loopa.model.RemoteWatchedEpisode
import com.loopa.model.Season
import com.loopa.model.WatchStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.math.absoluteValue

internal const val LOOPA_REPO_TAG = "LoopaProductionRepo"
internal const val GUEST_SEED_EPOCH_MS = 1_704_067_200_000L
internal val loopaRepoJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * Runs a repository side effect with structured [Log.w] reporting while preserving
 * coroutine cancellation semantics (LOOPA-079).
 */
internal inline fun <T> runCatchingLogged(operation: String, block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(LOOPA_REPO_TAG, "$operation failed: ${e.message}")
        Result.failure(e)
    }

internal fun resolveNumericId(mediaId: String): Int =
    mediaId.substringAfterLast('_').toIntOrNull()?.takeIf { it > 0 }
        ?: (mediaId.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)

internal fun parseIsoToEpochMillis(iso: String?): Long {
    if (iso.isNullOrBlank()) return 0L
    return runCatching { OffsetDateTime.parse(iso).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull()
        ?: 0L
}

internal fun statusToListName(status: WatchStatus): String = when (status) {
    WatchStatus.WATCHING -> "Watching"
    WatchStatus.COMPLETED -> "Completed"
    WatchStatus.PLAN_TO_WATCH -> "Plan to Watch"
    WatchStatus.ON_HOLD -> "On Hold"
    WatchStatus.DROPPED -> "Dropped"
    WatchStatus.NONE -> "None"
}

internal fun JsonObject.intField(key: String): Int? =
    this[key]?.jsonPrimitive?.intOrNull
        ?: this[key]?.jsonPrimitive?.doubleOrNull?.toInt()
        ?: this[key]?.jsonPrimitive?.contentOrNull?.toIntOrNull()

internal fun JsonObject.stringField(key: String): String? =
    this[key]?.jsonPrimitive?.contentOrNull

internal fun MediaItemEntity.toMediaItem(
    metadataStore: LoopaLocalMetadataStore,
    watchedEpisodes: List<WatchedEpisodeEntity> = emptyList(),
): MediaItem {
    val mType = when (mediaType.lowercase()) {
        "movie" -> MediaType.MOVIE
        "tv" -> MediaType.TV
        "anime" -> MediaType.ANIME
        else -> MediaType.MOVIE
    }
    val wStatus = when (listName.lowercase()) {
        "watching" -> WatchStatus.WATCHING
        "completed", "watched" -> WatchStatus.COMPLETED
        "plan to watch", "plan_to_watch", "want to watch" -> WatchStatus.PLAN_TO_WATCH
        "on hold", "on_hold" -> WatchStatus.ON_HOLD
        "dropped" -> WatchStatus.DROPPED
        else -> WatchStatus.NONE
    }

    val stableId = progressBackup?.takeIf { it.isNotBlank() } ?: "${mediaType}_$id"
    val sidecar = metadataStore.get(stableId) ?: metadataStore.get("${mediaType}_$id")
    val year = date?.take(4)?.toIntOrNull() ?: 2024
    val genreList = genres?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
    val watchedSet = watchedEpisodes.map { it.seasonNumber to it.episodeNumber }.toSet()
    val watchedAtMap = watchedEpisodes.associate {
        (it.seasonNumber to it.episodeNumber) to parseIsoToEpochMillis(it.watchedAt)
    }

    val builtSeasons = when {
        mType == MediaType.MOVIE -> emptyList()
        !sidecar?.seasonTemplates.isNullOrEmpty() -> {
            metadataStore.buildSeasonsFromTemplates(
                mediaId = stableId,
                templates = sidecar!!.seasonTemplates!!,
                watchedSet = watchedSet,
                watchedAtMap = watchedAtMap,
                fallbackTotalWatched = currentEpisode,
            )
        }
        else -> {
            val maxWatchedSeason = watchedEpisodes.maxOfOrNull { it.seasonNumber } ?: 1
            val sCount = maxOf(if (totalSeasons > 0) totalSeasons else 1, maxWatchedSeason)
            val maxWatchedEp = watchedEpisodes.maxOfOrNull { it.episodeNumber } ?: 0
            val epCount = if (totalEpisodes > 0) totalEpisodes else maxOf(currentEpisode, maxWatchedEp, 1)
            val epsPerSeason = (epCount / sCount).coerceAtLeast(1)
            var cumulativeIdx = 0

            (1..sCount).map { sNum ->
                val seasonEps = if (sNum == sCount) (epCount - (sCount - 1) * epsPerSeason).coerceAtLeast(1) else epsPerSeason
                val epList = (1..seasonEps).map { epNum ->
                    cumulativeIdx++
                    val key = sNum to epNum
                    val isWatched = if (watchedSet.isNotEmpty()) {
                        watchedSet.contains(key)
                    } else {
                        cumulativeIdx <= currentEpisode
                    }
                    Episode(
                        id = "${mediaType}_${id}_s${sNum}_e${epNum}",
                        seasonNumber = sNum,
                        episodeNumber = epNum,
                        title = "Episode $epNum",
                        runtimeMinutes = runtime ?: 24,
                        synopsis = "Season $sNum Episode $epNum",
                        watched = isWatched,
                        watchedAtMillis = watchedAtMap[key],
                    )
                }
                Season(seasonNumber = sNum, episodes = epList)
            }
        }
    }

    val resolvedArtwork = sidecar?.artworkKey?.let { key ->
        runCatching { ArtworkKey.valueOf(key) }.getOrNull()
    } ?: when (mType) {
        MediaType.MOVIE -> ArtworkKey.POSTER_ODYSSEY
        MediaType.TV -> ArtworkKey.POSTER_THRILLER
        MediaType.ANIME -> ArtworkKey.POSTER_ANIME
    }

    return MediaItem(
        id = stableId,
        title = title,
        mediaType = mType,
        releaseYear = year,
        creator = directorStudio ?: "Creator",
        genres = genreList,
        synopsis = sidecar?.synopsis?.takeIf { it.isNotBlank() }
            ?: personalNotes?.takeIf { it.isNotBlank() }
            ?: "Tracked in Loopa library.",
        runtimeMinutes = runtime ?: if (mType == MediaType.MOVIE) 120 else 24,
        communityScore = score ?: 8.0,
        userRating = userRating,
        watchStatus = wStatus,
        seasons = builtSeasons,
        personalNotes = personalNotes ?: "",
        artworkKey = resolvedArtwork,
        remotePosterUrl = imageUrl,
        remoteBackdropUrl = sidecar?.remoteBackdropUrl,
        aiMatchPercent = sidecar?.aiMatchPercent ?: 90,
        aiReasoning = sidecar?.aiReasoning ?: "Matches your ${mType.name.lowercase()} preferences.",
        vibeTags = sidecar?.vibeTags ?: genreList,
        accentTintIndex = (id % 5).absoluteValue,
        updatedAtMillis = parseIsoToEpochMillis(updatedAt).takeIf { it > 0L } ?: System.currentTimeMillis(),
        watchedDateMillis = sidecar?.watchedDateMillis,
        totalSeasons = if (mType == MediaType.MOVIE) 0 else maxOf(totalSeasons, builtSeasons.size),
        provider = sidecar?.provider,
    )
}

internal fun MediaItem.toEntity(): MediaItemEntity {
    val numericId = resolveNumericId(id)
    val mTypeString = mediaType.name.lowercase()
    val sCount = maxOf(seasons.size, totalSeasons)
    val epCount = totalEpisodes
    val currEp = seasons.sumOf { s -> s.episodes.count { it.watched } }
    val currSeason = seasons.firstOrNull { s -> s.episodes.any { !it.watched } }?.seasonNumber
        ?: seasons.lastOrNull()?.seasonNumber ?: 1
    val isoTimestamp = runCatching { Instant.ofEpochMilli(updatedAtMillis).toString() }.getOrDefault(Instant.now().toString())

    return MediaItemEntity(
        id = numericId,
        title = title,
        imageUrl = remotePosterUrl,
        date = "$releaseYear-01-01",
        score = communityScore,
        listName = statusToListName(watchStatus),
        mediaType = mTypeString,
        currentSeason = currSeason,
        currentEpisode = currEp,
        totalEpisodes = epCount,
        totalSeasons = sCount,
        progressBackup = id,
        userRating = userRating,
        personalNotes = personalNotes.ifBlank { null },
        runtime = runtimeMinutes,
        genres = genres.joinToString(","),
        directorStudio = creator,
        updatedAt = isoTimestamp
    )
}

internal fun MediaItemEntity.toRemote(userId: String): RemoteMediaItem = RemoteMediaItem(
    id = id,
    userId = userId,
    title = title,
    imageUrl = imageUrl,
    date = date,
    score = score,
    listName = listName,
    mediaType = mediaType,
    currentSeason = currentSeason,
    currentEpisode = currentEpisode,
    totalEpisodes = totalEpisodes,
    totalSeasons = totalSeasons,
    progressString = progressString,
    userRating = userRating,
    personalNotes = personalNotes,
    runtime = runtime,
    genres = genres,
    directorStudio = directorStudio,
    progressBackup = progressBackup,
    updatedAt = updatedAt ?: Instant.now().toString()
)

internal fun RemoteMediaItem.toEntity(): MediaItemEntity = MediaItemEntity(
    id = id,
    title = title,
    imageUrl = imageUrl,
    date = date,
    score = score,
    listName = listName,
    mediaType = mediaType,
    currentSeason = currentSeason,
    currentEpisode = currentEpisode,
    totalEpisodes = totalEpisodes,
    totalSeasons = totalSeasons,
    progressString = progressString,
    userRating = userRating,
    personalNotes = personalNotes,
    runtime = runtime,
    genres = genres,
    directorStudio = directorStudio,
    progressBackup = progressBackup,
    updatedAt = updatedAt
)

internal fun WatchedEpisodeEntity.toRemote(userId: String): RemoteWatchedEpisode = RemoteWatchedEpisode(
    mediaId = mediaId,
    userId = userId,
    mediaType = mediaType,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    watchedAt = watchedAt,
    updatedAt = Instant.now().toString(),
)

internal fun RemoteCollection.toCustomCollection(): CustomCollection = CustomCollection(
    id = id,
    name = name.ifBlank { "Collection" },
    emoji = emoji.ifBlank { "clapper" },
    accentIndex = accentIndex,
    mediaIds = mediaIds.distinct(),
    updatedAtMillis = parseIsoToEpochMillis(updatedAt).takeIf { it > 0L } ?: System.currentTimeMillis(),
)

internal fun CustomCollection.toRemote(userId: String): RemoteCollection = RemoteCollection(
    id = id,
    userId = userId,
    name = name,
    emoji = emoji,
    accentIndex = accentIndex,
    mediaIds = mediaIds.distinct(),
    updatedAt = runCatching { Instant.ofEpochMilli(updatedAtMillis).toString() }.getOrDefault(Instant.now().toString()),
)

/**
 * Owns local Room DB CRUD, watched-episode tracking, ratings, notes, diary dates,
 * and custom collections state (backed by Room + DataStore cache). Delegates remote
 * synchronization through [CloudSyncRepository] callbacks.
 */
internal class LibraryRepository(
    private val mediaItemDao: MediaItemDao,
    private val watchedEpisodeDao: WatchedEpisodeDao,
    private val metadataStore: LoopaLocalMetadataStore,
    private val themeStore: ThemePreferencesStore,
    initialCollections: List<CustomCollection>,
) {
    private val _catalog = MutableStateFlow<List<MediaItem>>(emptyList())
    val catalog: StateFlow<List<MediaItem>> = _catalog.asStateFlow()

    private val _customCollections = MutableStateFlow(initialCollections)
    val customCollections: StateFlow<List<CustomCollection>> = _customCollections.asStateFlow()

    lateinit var cloudSync: CloudSyncRepository
    lateinit var fetchDetails: suspend (MediaItem) -> MediaItem

    fun getById(id: String): MediaItem? = _catalog.value.firstOrNull { it.id == id }

    fun setCustomCollections(collections: List<CustomCollection>) {
        _customCollections.value = collections
    }

    fun updateCatalogItem(item: MediaItem) {
        _catalog.update { list -> list.map { if (it.id == item.id) item else it } }
    }

    suspend fun refreshCatalogFromRoom() {
        val entities = runCatchingLogged("query Room media items") {
            mediaItemDao.getAllMediaItemsSync()
        }.getOrDefault(emptyList())
        val allWatched = runCatchingLogged("query Room watched episodes") {
            watchedEpisodeDao.getAllWatchedEpisodesSync()
        }.getOrDefault(emptyList())
        val watchedMap = allWatched.groupBy { "${it.mediaId}_${it.mediaType}" }
        _catalog.value = entities.map { entity ->
            val key = "${entity.id}_${entity.mediaType}"
            val epList = watchedMap[key] ?: emptyList()
            entity.toMediaItem(metadataStore, epList)
        }
    }

    suspend fun observeRoomCatalog() {
        combine(
            mediaItemDao.getAllMediaItems(),
            watchedEpisodeDao.getAllWatchedEpisodes(),
        ) { entities, allWatched ->
            val watchedMap = allWatched.groupBy { "${it.mediaId}_${it.mediaType}" }
            entities.map { entity ->
                val key = "${entity.id}_${entity.mediaType}"
                val epList = watchedMap[key] ?: emptyList()
                entity.toMediaItem(metadataStore, epList)
            }
        }.collect { mappedItems ->
            _catalog.update { current ->
                val currentById = current.associateBy { it.id }
                mappedItems.map { mapped ->
                    val inMem = currentById[mapped.id]
                    if (inMem != null && inMem.updatedAtMillis > mapped.updatedAtMillis) inMem else mapped
                }
            }
        }
    }

    suspend fun resetLocalState() {
        runCatchingLogged("clear watched episodes") { watchedEpisodeDao.deleteAllWatchedEpisodes() }
        runCatchingLogged("clear media items") { mediaItemDao.deleteAllMediaItems() }
        metadataStore.clearDiaryDates()
        refreshCatalogFromRoom()
        runCatchingLogged("reset custom collections") { themeStore.resetCustomCollectionsToStarter() }
        _customCollections.value = ThemePreferencesStore.defaultStarterCollections()
    }

    suspend fun updateWatchStatus(mediaId: String, status: WatchStatus) = withContext(Dispatchers.IO) {
        val target = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
        val now = maxOf(System.currentTimeMillis(), target.updatedAtMillis + 1L)
        val numericId = resolveNumericId(target.id)
        val mTypeString = target.mediaType.name.lowercase()

        val updatedSeasons = if (status == WatchStatus.COMPLETED && target.seasons.isNotEmpty()) {
            target.seasons.map { s ->
                s.copy(episodes = s.episodes.map { it.copy(watched = true, watchedAtMillis = it.watchedAtMillis ?: now) })
            }
        } else {
            target.seasons
        }

        val nextWatchedDate = if (status == WatchStatus.COMPLETED) {
            target.watchedDateMillis ?: now
        } else {
            target.watchedDateMillis
        }

        val updated = target.copy(
            watchStatus = status,
            seasons = updatedSeasons,
            watchedDateMillis = nextWatchedDate,
            updatedAtMillis = now
        )

        metadataStore.putFromMediaItem(updated, overwriteTemplates = false)
        val entity = updated.toEntity()
        mediaItemDao.insertMediaItem(entity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updated else it } }
        cloudSync.syncMediaMutation(entity)

        if (status == WatchStatus.COMPLETED && updatedSeasons.isNotEmpty()) {
            val epsToMark = updatedSeasons.flatMap { s ->
                s.episodes.map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = numericId,
                        mediaType = mTypeString,
                        seasonNumber = s.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = Instant.ofEpochMilli(now).toString(),
                    )
                }
            }
            if (epsToMark.isNotEmpty()) {
                runCatchingLogged("insert completed episodes for $mediaId") {
                    watchedEpisodeDao.insertWatchedEpisodes(epsToMark)
                }
                cloudSync.syncEpisodesUpsert(epsToMark)
            }
        }
    }

    suspend fun incrementEpisode(mediaId: String): Pair<Int, String>? = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext null
        if (item.mediaType == MediaType.MOVIE) {
            updateWatchStatus(mediaId, WatchStatus.COMPLETED)
            return@withContext 1 to item.title
        }

        var nextEpNum: Int? = null
        var nextSeasonNum: Int? = null

        for (season in item.seasons) {
            val unwatched = season.episodes.firstOrNull { !it.watched }
            if (unwatched != null) {
                nextEpNum = unwatched.episodeNumber
                nextSeasonNum = season.seasonNumber
                break
            }
        }

        if (nextEpNum == null || nextSeasonNum == null) {
            return@withContext null
        }

        val epToMark = nextEpNum
        val seasonToMark = nextSeasonNum
        val now = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val nowIso = Instant.ofEpochMilli(now).toString()
        val numericId = resolveNumericId(item.id)
        val mTypeString = item.mediaType.name.lowercase()

        // 1. Ensure parent MediaItem exists in Room to satisfy Foreign Key constraint
        mediaItemDao.insertMediaItem(item.toEntity())

        // 2. Ensure prior watched episodes exist in Room
        ensurePriorWatchedEpisodesInRoom(item, numericId, mTypeString, nowIso)

        // 3. Insert watched episode record into Room & sync to Supabase
        val newWatchedEp = WatchedEpisodeEntity(
            mediaId = numericId,
            mediaType = mTypeString,
            seasonNumber = seasonToMark,
            episodeNumber = epToMark,
            watchedAt = nowIso
        )
        watchedEpisodeDao.insertWatchedEpisode(newWatchedEp)
        cloudSync.syncEpisodesUpsert(listOf(newWatchedEp))

        val totalWatched = watchedEpisodeDao.countWatchedForMedia(numericId, mTypeString)
        val isAllCompleted = item.totalEpisodes > 0 && totalWatched >= item.totalEpisodes
        val newStatus = if (isAllCompleted) WatchStatus.COMPLETED else WatchStatus.WATCHING

        val updatedSeasons = item.seasons.map { season ->
            if (season.seasonNumber == seasonToMark) {
                season.copy(
                    episodes = season.episodes.map { ep ->
                        if (ep.episodeNumber == epToMark) ep.copy(watched = true, watchedAtMillis = now) else ep
                    }
                )
            } else season
        }
        val updatedItem = item.copy(
            watchStatus = newStatus,
            seasons = updatedSeasons,
            watchedDateMillis = if (isAllCompleted) item.watchedDateMillis ?: now else item.watchedDateMillis,
            updatedAtMillis = now
        )
        metadataStore.putFromMediaItem(updatedItem, overwriteTemplates = false)
        val updatedEntity = updatedItem.toEntity().copy(
            currentSeason = seasonToMark,
            currentEpisode = totalWatched,
            updatedAt = nowIso
        )
        mediaItemDao.insertMediaItem(updatedEntity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updatedItem else it } }
        cloudSync.syncMediaMutation(updatedEntity)

        epToMark to item.title
    }

    suspend fun decrementEpisode(mediaId: String): Pair<Int, String>? = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext null
        if (item.mediaType == MediaType.MOVIE) {
            updateWatchStatus(mediaId, WatchStatus.WATCHING)
            return@withContext 0 to item.title
        }

        val numericId = resolveNumericId(item.id)
        val mTypeString = item.mediaType.name.lowercase()
        val now = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val nowIso = Instant.ofEpochMilli(now).toString()

        mediaItemDao.insertMediaItem(item.toEntity())
        ensurePriorWatchedEpisodesInRoom(item, numericId, mTypeString, nowIso)

        val allWatched = watchedEpisodeDao.getWatchedEpisodesForMediaSync(numericId, mTypeString)
        val last = allWatched.lastOrNull() ?: return@withContext null

        watchedEpisodeDao.deleteWatchedEpisode(
            mediaId = numericId,
            mediaType = mTypeString,
            seasonNumber = last.seasonNumber,
            episodeNumber = last.episodeNumber
        )
        cloudSync.syncEpisodeDelete(numericId, mTypeString, last.seasonNumber, last.episodeNumber)

        val remainingWatched = watchedEpisodeDao.getWatchedEpisodesForMediaSync(numericId, mTypeString)
        val newCurrentSeason = remainingWatched.lastOrNull()?.seasonNumber ?: 1
        val newCurrentEpisode = remainingWatched.size

        val updatedSeasons = item.seasons.map { season ->
            if (season.seasonNumber == last.seasonNumber) {
                season.copy(
                    episodes = season.episodes.map { ep ->
                        if (ep.episodeNumber == last.episodeNumber) ep.copy(watched = false, watchedAtMillis = null) else ep
                    }
                )
            } else season
        }
        val nextStatus = if (item.watchStatus == WatchStatus.COMPLETED) WatchStatus.WATCHING else item.watchStatus

        val updatedItem = item.copy(
            watchStatus = nextStatus,
            seasons = updatedSeasons,
            updatedAtMillis = now
        )
        metadataStore.putFromMediaItem(updatedItem, overwriteTemplates = false)
        val updatedEntity = updatedItem.toEntity().copy(
            currentSeason = newCurrentSeason,
            currentEpisode = newCurrentEpisode,
            updatedAt = nowIso
        )
        mediaItemDao.insertMediaItem(updatedEntity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updatedItem else it } }
        cloudSync.syncMediaMutation(updatedEntity)

        last.episodeNumber to item.title
    }

    suspend fun toggleEpisodeWatched(mediaId: String, seasonNumber: Int, episodeNumber: Int) =
        withContext(Dispatchers.IO) {
            val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
            val numericId = resolveNumericId(item.id)
            val mTypeString = item.mediaType.name.lowercase()
            val now = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
            val nowIso = Instant.ofEpochMilli(now).toString()

            mediaItemDao.insertMediaItem(item.toEntity())
            ensurePriorWatchedEpisodesInRoom(item, numericId, mTypeString, nowIso)

            val existing = watchedEpisodeDao.getWatchedEpisodeSync(
                numericId,
                mTypeString,
                seasonNumber,
                episodeNumber,
            )

            if (existing != null) {
                watchedEpisodeDao.deleteWatchedEpisode(numericId, mTypeString, seasonNumber, episodeNumber)
                cloudSync.syncEpisodeDelete(numericId, mTypeString, seasonNumber, episodeNumber)
            } else {
                val epEntity = WatchedEpisodeEntity(
                    mediaId = numericId,
                    mediaType = mTypeString,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    watchedAt = nowIso
                )
                watchedEpisodeDao.insertWatchedEpisode(epEntity)
                cloudSync.syncEpisodesUpsert(listOf(epEntity))
            }

            val remainingWatched = watchedEpisodeDao.getWatchedEpisodesForMediaSync(numericId, mTypeString)
            val totalWatched = remainingWatched.size
            val isAllCompleted = item.totalEpisodes > 0 && totalWatched >= item.totalEpisodes
            val newStatus = when {
                isAllCompleted -> WatchStatus.COMPLETED
                totalWatched > 0 && (item.watchStatus == WatchStatus.NONE || item.watchStatus == WatchStatus.PLAN_TO_WATCH || item.watchStatus == WatchStatus.COMPLETED) -> WatchStatus.WATCHING
                else -> item.watchStatus
            }

            val latestWatched = remainingWatched.lastOrNull()
            val newCurrentSeason = latestWatched?.seasonNumber ?: seasonNumber

            val updatedSeasons = item.seasons.map { season ->
                if (season.seasonNumber == seasonNumber) {
                    season.copy(
                        episodes = season.episodes.map { ep ->
                            if (ep.episodeNumber == episodeNumber) {
                                ep.copy(
                                    watched = existing == null,
                                    watchedAtMillis = if (existing == null) now else null,
                                )
                            } else ep
                        }
                    )
                } else season
            }
            val updatedItem = item.copy(
                watchStatus = newStatus,
                seasons = updatedSeasons,
                watchedDateMillis = if (isAllCompleted) item.watchedDateMillis ?: now else item.watchedDateMillis,
                updatedAtMillis = now
            )
            metadataStore.putFromMediaItem(updatedItem, overwriteTemplates = false)
            val entity = updatedItem.toEntity().copy(
                currentSeason = newCurrentSeason,
                currentEpisode = totalWatched,
                updatedAt = nowIso
            )
            mediaItemDao.insertMediaItem(entity)
            _catalog.update { current -> current.map { if (it.id == mediaId) updatedItem else it } }
            cloudSync.syncMediaMutation(entity)
        }

    suspend fun markSeasonWatched(mediaId: String, seasonNumber: Int) = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
        val numericId = resolveNumericId(item.id)
        val mTypeString = item.mediaType.name.lowercase()
        val now = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val nowIso = Instant.ofEpochMilli(now).toString()

        val season = item.seasons.firstOrNull { it.seasonNumber == seasonNumber } ?: return@withContext

        mediaItemDao.insertMediaItem(item.toEntity())

        val entities = season.episodes.map { ep ->
            WatchedEpisodeEntity(
                mediaId = numericId,
                mediaType = mTypeString,
                seasonNumber = seasonNumber,
                episodeNumber = ep.episodeNumber,
                watchedAt = nowIso
            )
        }
        watchedEpisodeDao.insertWatchedEpisodes(entities)
        cloudSync.syncEpisodesUpsert(entities)

        val totalWatched = watchedEpisodeDao.countWatchedForMedia(numericId, mTypeString)
        val isAllCompleted = item.totalEpisodes > 0 && totalWatched >= item.totalEpisodes
        val newStatus = if (isAllCompleted) WatchStatus.COMPLETED else WatchStatus.WATCHING

        val updatedSeasons = item.seasons.map { s ->
            if (s.seasonNumber == seasonNumber) {
                s.copy(episodes = s.episodes.map { it.copy(watched = true, watchedAtMillis = it.watchedAtMillis ?: now) })
            } else s
        }
        val updatedItem = item.copy(
            watchStatus = newStatus,
            seasons = updatedSeasons,
            watchedDateMillis = if (isAllCompleted) item.watchedDateMillis ?: now else item.watchedDateMillis,
            updatedAtMillis = now
        )
        metadataStore.putFromMediaItem(updatedItem, overwriteTemplates = false)
        val entity = updatedItem.toEntity().copy(
            currentSeason = seasonNumber,
            currentEpisode = totalWatched,
            updatedAt = nowIso
        )
        mediaItemDao.insertMediaItem(entity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updatedItem else it } }
        cloudSync.syncMediaMutation(entity)
    }

    suspend fun updateUserRating(mediaId: String, rating: Int?) = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
        val nextTs = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val updated = item.copy(
            userRating = rating,
            updatedAtMillis = nextTs
        )
        val entity = updated.toEntity()
        mediaItemDao.insertMediaItem(entity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updated else it } }
        cloudSync.syncMediaMutation(entity)
    }

    suspend fun updatePersonalNotes(mediaId: String, notes: String) = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
        val nextTs = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val updated = item.copy(
            personalNotes = notes,
            updatedAtMillis = nextTs
        )
        val entity = updated.toEntity()
        mediaItemDao.insertMediaItem(entity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updated else it } }
        cloudSync.syncMediaMutation(entity)
    }

    suspend fun updateWatchedDate(mediaId: String, watchedDateMillis: Long?) = withContext(Dispatchers.IO) {
        val item = _catalog.value.firstOrNull { it.id == mediaId } ?: return@withContext
        val now = maxOf(System.currentTimeMillis(), item.updatedAtMillis + 1L)
        val updated = item.copy(
            watchedDateMillis = watchedDateMillis,
            updatedAtMillis = now,
        )
        metadataStore.setWatchedDate(mediaId, watchedDateMillis)
        val entity = updated.toEntity()
        mediaItemDao.insertMediaItem(entity)
        _catalog.update { current -> current.map { if (it.id == mediaId) updated else it } }
        cloudSync.syncMediaMutation(entity)
        cloudSync.schedulePreferencesSync()
    }

    suspend fun addCustomMedia(
        title: String,
        mediaType: MediaType,
        year: Int,
        totalEpisodes: Int,
        status: WatchStatus,
    ): MediaItem = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val generatedId = ((now and 0x7FFFFFFF).toInt()).coerceAtLeast(1)
        val mTypeString = mediaType.name.lowercase()
        val customKey = "${mTypeString}_$generatedId"
        val epCount = if (mediaType == MediaType.MOVIE) 0 else totalEpisodes.coerceIn(1, 200)

        val seasons = if (epCount == 0) emptyList() else listOf(
            Season(
                seasonNumber = 1,
                episodes = (1..epCount).map { num ->
                    Episode(
                        id = "${customKey}_s1e$num",
                        seasonNumber = 1,
                        episodeNumber = num,
                        title = "Episode $num",
                        runtimeMinutes = if (mediaType == MediaType.ANIME) 24 else 48,
                        synopsis = "Tracked episode ready for live backend sync.",
                        watched = status == WatchStatus.COMPLETED,
                        watchedAtMillis = if (status == WatchStatus.COMPLETED) now else null,
                    )
                }
            )
        )

        val created = MediaItem(
            id = customKey,
            title = title.trim(),
            mediaType = mediaType,
            releaseYear = year,
            creator = "Custom Entry",
            genres = listOf(mediaType.name.lowercase().replaceFirstChar { it.uppercase() }, "Personal"),
            synopsis = "Logged manually in Loopa. Ready for automatic TMDB & Jikan metadata enrichment upon sync.",
            runtimeMinutes = if (mediaType == MediaType.MOVIE) 120 else if (mediaType == MediaType.ANIME) 24 else 45,
            communityScore = 8.5,
            watchStatus = status,
            seasons = seasons,
            artworkKey = when (mediaType) {
                MediaType.ANIME -> ArtworkKey.POSTER_ANIME
                MediaType.TV -> ArtworkKey.POSTER_THRILLER
                MediaType.MOVIE -> ArtworkKey.POSTER_ODYSSEY
            },
            aiMatchPercent = 91,
            aiReasoning = "Hand-picked directly by you.",
            vibeTags = listOf("Curated", "Personal Log"),
            watchedDateMillis = if (status == WatchStatus.COMPLETED) now else null,
            totalSeasons = seasons.size,
            updatedAtMillis = now,
        )

        metadataStore.putFromMediaItem(created, overwriteTemplates = true)
        val entity = created.toEntity()
        mediaItemDao.insertMediaItem(entity)
        if (status == WatchStatus.COMPLETED && seasons.isNotEmpty()) {
            val nowIso = Instant.ofEpochMilli(now).toString()
            val eps = seasons.flatMap { s ->
                s.episodes.map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = generatedId,
                        mediaType = mTypeString,
                        seasonNumber = s.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = nowIso,
                    )
                }
            }
            watchedEpisodeDao.insertWatchedEpisodes(eps)
            cloudSync.syncEpisodesUpsert(eps)
        }
        cloudSync.syncMediaMutation(entity)

        _catalog.update { listOf(created) + it.filter { i -> i.id != created.id } }
        created
    }

    suspend fun addExternalMediaToLibrary(
        media: MediaItem,
        status: WatchStatus,
        collectionId: String? = null,
    ): MediaItem = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val hydrated = if (media.synopsis.startsWith("Tap to hydrate") || (media.mediaType != MediaType.MOVIE && media.seasons.isEmpty())) {
            runCatchingLogged("hydrate external media ${media.id}") { fetchDetails(media) }.getOrDefault(media)
        } else {
            media
        }

        val updatedSeasons = if (status == WatchStatus.COMPLETED && hydrated.seasons.isNotEmpty()) {
            hydrated.seasons.map { s ->
                s.copy(episodes = s.episodes.map { it.copy(watched = true, watchedAtMillis = it.watchedAtMillis ?: now) })
            }
        } else {
            hydrated.seasons
        }

        val persisted = hydrated.copy(
            watchStatus = status,
            seasons = updatedSeasons,
            watchedDateMillis = if (status == WatchStatus.COMPLETED) hydrated.watchedDateMillis ?: now else hydrated.watchedDateMillis,
            updatedAtMillis = now,
        )

        if (collectionId != null) {
            addMediaToCollectionIfAbsent(collectionId, persisted.id)
        }

        metadataStore.putFromMediaItem(persisted, overwriteTemplates = persisted.seasons.isNotEmpty())
        val entity = persisted.toEntity()
        mediaItemDao.insertMediaItem(entity)

        if (status == WatchStatus.COMPLETED && updatedSeasons.isNotEmpty()) {
            val numericId = resolveNumericId(persisted.id)
            val mType = persisted.mediaType.name.lowercase()
            val nowIso = Instant.ofEpochMilli(now).toString()
            val eps = updatedSeasons.flatMap { s ->
                s.episodes.map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = numericId,
                        mediaType = mType,
                        seasonNumber = s.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = nowIso,
                    )
                }
            }
            if (eps.isNotEmpty()) {
                runCatchingLogged("insert external completed episodes") {
                    watchedEpisodeDao.insertWatchedEpisodes(eps)
                }
                cloudSync.syncEpisodesUpsert(eps)
            }
        }

        cloudSync.syncMediaMutation(entity)
        _catalog.update { list -> listOf(persisted) + list.filterNot { it.id == persisted.id } }

        persisted
    }

    suspend fun removeMediaFromLibrary(mediaId: String) = withContext(Dispatchers.IO) {
        val target = _catalog.value.firstOrNull { it.id == mediaId }
        val localEntity = if (target != null) {
            target.toEntity()
        } else {
            mediaItemDao.getAllMediaItemsSync().firstOrNull { entity ->
                val stable = entity.progressBackup?.takeIf { it.isNotBlank() } ?: "${entity.mediaType}_${entity.id}"
                stable == mediaId
            }
        } ?: return@withContext

        watchedEpisodeDao.deleteAllForMedia(localEntity.id, localEntity.mediaType)
        mediaItemDao.deleteMediaItem(localEntity.id, localEntity.mediaType)
        metadataStore.setWatchedDate(mediaId, null)
        _catalog.update { list -> list.filterNot { it.id == mediaId } }

        // Remove deleted mediaId from any custom collections that reference it
        val affectedCols = mutableListOf<CustomCollection>()
        val now = System.currentTimeMillis()
        val updatedCollections = _customCollections.value.map { col ->
            if (mediaId in col.mediaIds) {
                val updated = col.copy(mediaIds = col.mediaIds - mediaId, updatedAtMillis = now)
                affectedCols.add(updated)
                updated
            } else col
        }
        if (affectedCols.isNotEmpty()) {
            _customCollections.value = updatedCollections
            themeStore.setCustomCollections(updatedCollections)
            affectedCols.forEach { cloudSync.syncCollectionUpsert(it) }
        }

        cloudSync.syncMediaDelete(localEntity)
    }

    suspend fun mergeImportedItems(items: List<MediaItem>) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val existingEntities = mediaItemDao.getAllMediaItemsSync().associateBy { "${it.id}_${it.mediaType}" }

        val merged = items.map { incoming ->
            metadataStore.putFromMediaItem(incoming, overwriteTemplates = false)
            val incEntity = incoming.toEntity()
            val key = "${incEntity.id}_${incEntity.mediaType}"
            val existing = existingEntities[key]

            if (existing != null) {
                existing.copy(
                    currentEpisode = maxOf(existing.currentEpisode, incEntity.currentEpisode),
                    totalEpisodes = maxOf(existing.totalEpisodes, incEntity.totalEpisodes),
                    userRating = incoming.userRating ?: existing.userRating,
                    personalNotes = buildString {
                        append(existing.personalNotes ?: "")
                        if (incoming.personalNotes.isNotBlank() && incoming.personalNotes != existing.personalNotes) {
                            if (isNotEmpty()) append(" | ")
                            append(incoming.personalNotes)
                        }
                    }.ifBlank { null },
                    listName = if (incoming.watchStatus != WatchStatus.NONE) statusToListName(incoming.watchStatus) else existing.listName,
                    updatedAt = Instant.now().toString()
                )
            } else {
                incEntity
            }
        }

        mediaItemDao.insertMediaItems(merged)
        merged.forEach { cloudSync.syncMediaMutation(it) }

        val episodesToInsert = items.flatMap { incoming ->
            val numericId = resolveNumericId(incoming.id)
            val mType = incoming.mediaType.name.lowercase()
            incoming.seasons.flatMap { season ->
                season.episodes.filter { it.watched }.map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = numericId,
                        mediaType = mType,
                        seasonNumber = season.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = Instant.now().toString()
                    )
                }
            }
        }
        if (episodesToInsert.isNotEmpty()) {
            runCatchingLogged("insert imported episodes") { watchedEpisodeDao.insertWatchedEpisodes(episodesToInsert) }
            cloudSync.syncEpisodesUpsert(episodesToInsert)
        }

        val allWatched = runCatchingLogged("reload watched episodes after import") {
            watchedEpisodeDao.getAllWatchedEpisodesSync()
        }.getOrDefault(emptyList())
        val watchedMap = allWatched.groupBy { "${it.mediaId}_${it.mediaType}" }
        val mergedMediaItems = merged.map { entity ->
            val key = "${entity.id}_${entity.mediaType}"
            val epList = watchedMap[key] ?: emptyList()
            entity.toMediaItem(metadataStore, epList)
        }
        val mergedMap = mergedMediaItems.associateBy { it.id }

        _catalog.update { current ->
            val currentMap = current.associateBy { it.id }.toMutableMap()
            mergedMap.forEach { (id, item) -> currentMap[id] = item }
            currentMap.values.toList()
        }
    }

    // ── Custom Collections CRUD (Local DataStore Cache + Supabase public.collections) ──

    suspend fun createCollection(name: String, emoji: String, accentIndex: Int): CustomCollection =
        withContext(Dispatchers.IO) {
            val cleanName = name.trim().ifEmpty { "Untitled Collection" }
            val collection = CustomCollection(
                id = "col_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                emoji = emoji.trim().ifEmpty { "clapper" },
                accentIndex = accentIndex,
                mediaIds = emptyList(),
                updatedAtMillis = System.currentTimeMillis(),
            )
            val next = listOf(collection) + _customCollections.value
            _customCollections.value = next
            themeStore.setCustomCollections(next)
            cloudSync.setCollectionsUserClearedFlag(false)
            cloudSync.syncCollectionUpsert(collection)
            collection
        }

    suspend fun toggleMediaInCollection(collectionId: String, mediaId: String): Unit = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        var updatedTarget: CustomCollection? = null
        val next = _customCollections.value.map { col ->
            if (col.id != collectionId) col
            else {
                val updatedIds = if (mediaId in col.mediaIds) col.mediaIds - mediaId else col.mediaIds + mediaId
                col.copy(mediaIds = updatedIds, updatedAtMillis = now).also { updatedTarget = it }
            }
        }
        _customCollections.value = next
        themeStore.setCustomCollections(next)
        updatedTarget?.let { cloudSync.syncCollectionUpsert(it) }
    }

    private suspend fun addMediaToCollectionIfAbsent(collectionId: String, mediaId: String) {
        val now = System.currentTimeMillis()
        var updatedTarget: CustomCollection? = null
        val next = _customCollections.value.map { col ->
            if (col.id == collectionId && mediaId !in col.mediaIds) {
                col.copy(mediaIds = col.mediaIds + mediaId, updatedAtMillis = now).also { updatedTarget = it }
            } else col
        }
        _customCollections.value = next
        themeStore.setCustomCollections(next)
        updatedTarget?.let { cloudSync.syncCollectionUpsert(it) }
    }

    suspend fun deleteCollection(collectionId: String) = withContext(Dispatchers.IO) {
        val next = _customCollections.value.filterNot { it.id == collectionId }
        _customCollections.value = next
        themeStore.setCustomCollections(next)
        if (next.isEmpty()) {
            cloudSync.setCollectionsUserClearedFlag(true)
        }
        cloudSync.syncCollectionDelete(collectionId)
    }

    private suspend fun ensurePriorWatchedEpisodesInRoom(
        item: MediaItem,
        numericId: Int,
        mTypeString: String,
        nowIso: String,
    ) {
        val existingWatched = watchedEpisodeDao.getWatchedEpisodesForMediaSync(numericId, mTypeString)
        if (existingWatched.isEmpty()) {
            val priorWatched = item.seasons.flatMap { season ->
                season.episodes.filter { it.watched }.map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = numericId,
                        mediaType = mTypeString,
                        seasonNumber = season.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = ep.watchedAtMillis?.let { Instant.ofEpochMilli(it).toString() } ?: nowIso
                    )
                }
            }
            if (priorWatched.isNotEmpty()) {
                watchedEpisodeDao.insertWatchedEpisodes(priorWatched)
            }
        }
    }
}
