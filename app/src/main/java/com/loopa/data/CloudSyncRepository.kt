package com.loopa.data

import android.util.Log
import com.loopa.db.MediaItemDao
import com.loopa.db.MediaItemEntity
import com.loopa.db.PendingOpDao
import com.loopa.db.PendingOpEntity
import com.loopa.db.WatchedEpisodeDao
import com.loopa.db.WatchedEpisodeEntity
import com.loopa.model.CustomCollection
import com.loopa.model.ExpressivePalette
import com.loopa.model.RemoteCollection
import com.loopa.model.RemoteMediaItem
import com.loopa.model.RemoteWatchedEpisode
import com.loopa.model.SyncQueueState
import com.loopa.model.ThemeMode
import com.loopa.model.ThemePreferences
import com.loopa.network.NetworkModule
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant

/**
 * Owns Supabase auth/session state (syncing the JWT into [NetworkModule.cachedAccessToken]
 * for Cloudflare Worker requests), `PendingOp` offline LWW mutation queue,
 * remote snapshot reconciliation, `user_metadata` preferences sync, and Realtime channels.
 */
internal class CloudSyncRepository(
    private val scope: CoroutineScope,
    private val mediaItemDao: MediaItemDao,
    private val watchedEpisodeDao: WatchedEpisodeDao,
    private val pendingOpDao: PendingOpDao,
    private val metadataStore: LoopaLocalMetadataStore,
    private val themeStore: ThemePreferencesStore,
    private val library: LibraryRepository,
    private val enableBackgroundSync: Boolean,
) {
    private val _syncState = MutableStateFlow(SyncQueueState())
    val syncState: StateFlow<SyncQueueState> = _syncState.asStateFlow()

    private val _authEmail = MutableStateFlow<String?>(null)
    val authEmail: StateFlow<String?> = _authEmail.asStateFlow()

    private val syncMutex = Mutex()
    private var realtimeJob: Job? = null
    private var activeRealtimeChannel: RealtimeChannel? = null

    @Volatile
    private var isExplicitSignOut = false

    @Volatile
    private var lastSyncedUserId: String? = null

    fun start() {
        // 1. Initialize Room DB & observe Room changes + initial auth state
        scope.launch {
            val initialUser = if (enableBackgroundSync && NetworkModule.isSupabaseConfigured) {
                runCatchingLogged("await Supabase auth init") { NetworkModule.supabase.auth.awaitInitialization() }
                runCatchingLogged("read initial Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull()
            } else null

            if (initialUser == null) {
                NetworkModule.cachedAccessToken = null
                if (enableBackgroundSync && NetworkModule.isSupabaseConfigured) {
                    library.setCustomCollections(
                        runCatchingLogged("load starter collections") { themeStore.getCustomCollectionsSync() }
                            .getOrDefault(ThemePreferencesStore.defaultStarterCollections())
                    )
                }
            } else {
                syncCachedAccessTokenFromSupabase()
                _authEmail.value = initialUser.email
                lastSyncedUserId = initialUser.id
                library.setCustomCollections(
                    runCatchingLogged("load collections for signed-in user") { themeStore.getCustomCollectionsSync() }
                        .getOrDefault(emptyList())
                )
            }

            library.refreshCatalogFromRoom()

            launch {
                library.observeRoomCatalog()
            }

            if (initialUser != null && enableBackgroundSync && NetworkModule.isSupabaseConfigured) {
                runCatchingLogged("initial syncWithRemote") { syncWithRemote() }
                runCatchingLogged("initial applyRemoteUserMetadata") { applyRemoteUserMetadata(initialUser) }
                startRealtimeObservation()
            }
        }

        // 2. Observe DataStore custom collections only when signed out (signed-in state comes from public.collections)
        scope.launch {
            runCatchingLogged("observe DataStore customCollectionsFlow") {
                themeStore.customCollectionsFlow.collect { cols ->
                    val signedInUser = if (enableBackgroundSync && NetworkModule.isSupabaseConfigured) {
                        runCatchingLogged("check current auth user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull()
                    } else null
                    if (signedInUser == null) {
                        library.setCustomCollections(cols)
                    }
                }
            }
        }

        // 3. Refresh pending ops count on start
        refreshPendingOpsCount()

        // 4. Observe Supabase auth session and trigger remote sync + realtime
        if (enableBackgroundSync && NetworkModule.isSupabaseConfigured) {
            scope.launch {
                runCatchingLogged("observe Supabase sessionStatus") {
                    NetworkModule.supabase.auth.sessionStatus.collect { status ->
                        when (status) {
                            is SessionStatus.Authenticated -> {
                                NetworkModule.cachedAccessToken = status.session.accessToken
                                    .takeIf { it.isNotBlank() }
                                    ?: runCatching { NetworkModule.supabase.auth.currentAccessTokenOrNull() }.getOrNull()
                                val user = status.session.user ?: NetworkModule.supabase.auth.currentUserOrNull()
                                _authEmail.value = user?.email
                                if (user != null && user.id != lastSyncedUserId) {
                                    lastSyncedUserId = user.id
                                    runCatchingLogged("auth syncWithRemote") { syncWithRemote() }
                                    runCatchingLogged("auth applyRemoteUserMetadata") { applyRemoteUserMetadata(user) }
                                    startRealtimeObservation()
                                }
                            }
                            is SessionStatus.NotAuthenticated -> {
                                NetworkModule.cachedAccessToken = null
                                val wasSignedIn = lastSyncedUserId != null
                                lastSyncedUserId = null
                                _authEmail.value = null
                                stopRealtimeObservation()
                                if (wasSignedIn && !isExplicitSignOut) {
                                    runCatchingLogged("auth resetToGuestState") { resetToGuestState() }
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    private fun syncCachedAccessTokenFromSupabase() {
        if (NetworkModule.isSupabaseConfigured) {
            NetworkModule.cachedAccessToken = runCatching {
                NetworkModule.supabase.auth.currentAccessTokenOrNull()?.takeIf { it.isNotBlank() }
            }.getOrNull()
        }
    }

    fun schedulePreferencesSync() {
        scope.launch { runCatchingLogged("sync user preferences") { syncCurrentPreferencesToSupabase() } }
    }

    suspend fun setOfflineSimulation(offline: Boolean) {
        _syncState.update { it.copy(isOfflineSimulated = offline) }
    }

    suspend fun flushPendingOperations(): Int = withContext(Dispatchers.IO) {
        if (_syncState.value.isOfflineSimulated || !enableBackgroundSync) return@withContext 0

        _syncState.update { it.copy(isSyncing = true) }
        var flushedCount = 0

        try {
            val activeUser = if (NetworkModule.isSupabaseConfigured) {
                runCatchingLogged("read auth user during flush") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull()
            } else null

            val ops = pendingOpDao.getAll()
            for (op in ops) {
                if (activeUser == null) {
                    continue
                }
                try {
                    when (op.opType) {
                        "UPSERT_MEDIA" -> {
                            val decoded = loopaRepoJson.decodeFromString<RemoteMediaItem>(op.payload)
                            val remote = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) {
                                decoded.copy(userId = activeUser.id)
                            } else decoded

                            val remoteRow = runCatchingLogged("fetch remote media_item ${remote.id} for LWW") {
                                NetworkModule.supabase.postgrest["media_items"].select {
                                    filter {
                                        eq("id", remote.id)
                                        eq("user_id", remote.userId)
                                        eq("media_type", remote.mediaType)
                                    }
                                }.decodeSingleOrNull<RemoteMediaItem>()
                            }.getOrNull()

                            val remoteTs = parseIsoToEpochMillis(remoteRow?.updatedAt)
                            val localTs = parseIsoToEpochMillis(op.enqueuedAt)
                            if (localTs >= remoteTs) {
                                NetworkModule.supabase.postgrest["media_items"].upsert(remote) {
                                    onConflict = "id,user_id,media_type"
                                }
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        "DELETE_MEDIA" -> {
                            val decoded = loopaRepoJson.decodeFromString<RemoteMediaItem>(op.payload)
                            val uid = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) activeUser.id else decoded.userId
                            NetworkModule.supabase.postgrest["media_items"].delete {
                                filter {
                                    eq("id", decoded.id)
                                    eq("user_id", uid)
                                    eq("media_type", decoded.mediaType)
                                }
                            }
                            runCatchingLogged("delete remote watched_episodes for media ${decoded.id}") {
                                NetworkModule.supabase.postgrest["watched_episodes"].delete {
                                    filter {
                                        eq("user_id", uid)
                                        eq("media_id", decoded.id)
                                        eq("media_type", decoded.mediaType)
                                    }
                                }
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        "UPSERT_EPISODE" -> {
                            val decoded = loopaRepoJson.decodeFromString<RemoteWatchedEpisode>(op.payload)
                            val remoteEp = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) {
                                decoded.copy(userId = activeUser.id)
                            } else decoded
                            NetworkModule.supabase.postgrest["watched_episodes"].upsert(remoteEp) {
                                onConflict = "user_id,media_id,media_type,season_number,episode_number"
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        "DELETE_EPISODE" -> {
                            val decoded = loopaRepoJson.decodeFromString<RemoteWatchedEpisode>(op.payload)
                            val uid = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) activeUser.id else decoded.userId
                            NetworkModule.supabase.postgrest["watched_episodes"].delete {
                                filter {
                                    eq("user_id", uid)
                                    eq("media_id", decoded.mediaId)
                                    eq("media_type", decoded.mediaType)
                                    eq("season_number", decoded.seasonNumber)
                                    eq("episode_number", decoded.episodeNumber)
                                }
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        "UPSERT_COLLECTION" -> {
                            val decoded = loopaRepoJson.decodeFromString<RemoteCollection>(op.payload)
                            val remote = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) {
                                decoded.copy(userId = activeUser.id)
                            } else decoded
                            val remoteRow = runCatchingLogged("fetch remote collection ${remote.id} for LWW") {
                                NetworkModule.supabase.postgrest["collections"].select {
                                    filter {
                                        eq("id", remote.id)
                                        eq("user_id", remote.userId)
                                    }
                                }.decodeSingleOrNull<RemoteCollection>()
                            }.getOrNull()
                            val remoteTs = parseIsoToEpochMillis(remoteRow?.updatedAt)
                            val localTs = parseIsoToEpochMillis(op.enqueuedAt)
                            if (remoteRow == null || localTs >= remoteTs) {
                                NetworkModule.supabase.postgrest["collections"].upsert(remote)
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        "DELETE_COLLECTION" -> {
                            val decoded = loopaRepoJson.decodeFromString<RemoteCollection>(op.payload)
                            val uid = if (decoded.userId == "guest_user" || decoded.userId.isBlank()) activeUser.id else decoded.userId
                            NetworkModule.supabase.postgrest["collections"].delete {
                                filter {
                                    eq("id", decoded.id)
                                    eq("user_id", uid)
                                }
                            }
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                        else -> {
                            pendingOpDao.deleteById(op.localId)
                            flushedCount++
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(LOOPA_REPO_TAG, "Flush op ${op.localId} failed: ${e.message}")
                }
            }
        } finally {
            val remaining = runCatchingLogged("count remaining pending ops") { pendingOpDao.count() }.getOrDefault(0)
            _syncState.update {
                it.copy(
                    isSyncing = false,
                    pendingOperationsCount = remaining,
                    lastSyncedAtMillis = System.currentTimeMillis()
                )
            }
        }

        flushedCount
    }

    // ── Supabase Auth & Preferences Metadata Sync ─────────────────────────────

    private fun friendlyAuthError(err: Throwable): Throwable {
        val raw = err.localizedMessage ?: err.message ?: "Authentication failed."
        val firstLine = raw.lineSequence().firstOrNull()?.trim().orEmpty()
        val cleaned = when {
            raw.contains("Invalid login credentials", ignoreCase = true) -> "Invalid email or password."
            raw.contains("User already registered", ignoreCase = true) -> "User already registered. Try signing in instead."
            raw.contains("Email not confirmed", ignoreCase = true) -> "Please confirm your email address before signing in."
            firstLine.isNotEmpty() -> firstLine
            else -> "Authentication failed."
        }
        return IllegalStateException(cleaned, err)
    }

    suspend fun signIn(email: String, password: String): Result<String?> = withContext(Dispatchers.IO) {
        if (!NetworkModule.isSupabaseConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val cleanEmail = email.trim()
        runCatching {
            NetworkModule.supabase.auth.signInWith(Email) {
                this.email = cleanEmail
                this.password = password
            }
            syncCachedAccessTokenFromSupabase()
            val user = NetworkModule.supabase.auth.currentUserOrNull()
            _authEmail.value = user?.email ?: cleanEmail
            if (user != null) {
                lastSyncedUserId = user.id
                runCatchingLogged("applyRemoteUserMetadata on signIn") { applyRemoteUserMetadata(user) }
                runCatchingLogged("syncWithRemote on signIn") { syncWithRemote() }
                startRealtimeObservation()
            }
            _authEmail.value
        }.recoverCatching { throw friendlyAuthError(it) }
    }

    suspend fun signUp(email: String, password: String): Result<String?> = withContext(Dispatchers.IO) {
        if (!NetworkModule.isSupabaseConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase is not configured."))
        }
        val cleanEmail = email.trim()
        runCatching {
            NetworkModule.supabase.auth.signUpWith(Email) {
                this.email = cleanEmail
                this.password = password
            }
            syncCachedAccessTokenFromSupabase()
            val user = NetworkModule.supabase.auth.currentUserOrNull()
            if (user != null) {
                lastSyncedUserId = user.id
                _authEmail.value = user.email ?: cleanEmail
                runCatchingLogged("syncWithRemote on signUp") { syncWithRemote() }
                startRealtimeObservation()
            }
            user?.email ?: cleanEmail
        }.recoverCatching { throw friendlyAuthError(it) }
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        isExplicitSignOut = true
        try {
            lastSyncedUserId = null
            NetworkModule.cachedAccessToken = null
            stopRealtimeObservation()
            runCatchingLogged("signOut Supabase auth") {
                if (NetworkModule.isSupabaseConfigured && enableBackgroundSync) {
                    NetworkModule.supabase.auth.signOut()
                }
            }
            _authEmail.value = null
            resetToGuestState()
        } finally {
            isExplicitSignOut = false
        }
    }

    suspend fun resetToGuestState() = withContext(Dispatchers.IO) {
        runCatchingLogged("clear pending ops") { pendingOpDao.clearAll() }
        library.resetLocalState()
        _syncState.update { it.copy(pendingOperationsCount = 0) }
    }

    suspend fun syncNow(): Result<Int> = withContext(Dispatchers.IO) {
        if (_syncState.value.isOfflineSimulated) {
            return@withContext Result.success(0)
        }
        runCatching {
            val flushed = flushPendingOperations()
            val user = if (NetworkModule.isSupabaseConfigured) {
                runCatchingLogged("read auth user during syncNow") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull()
            } else null
            if (user != null) {
                runCatchingLogged("syncCurrentPreferencesToSupabase during syncNow") { syncCurrentPreferencesToSupabase() }
                syncWithRemote()
            }
            _syncState.update { it.copy(lastSyncedAtMillis = System.currentTimeMillis()) }
            flushed
        }
    }

    suspend fun syncUserPreferences(preferences: ThemePreferences) {
        withContext(Dispatchers.IO) {
            runCatchingLogged("syncUserPreferences") {
                syncCurrentPreferencesToSupabase(prefsOverride = preferences)
            }
        }
    }

    suspend fun setCollectionsUserClearedFlag(cleared: Boolean) {
        if (!enableBackgroundSync || _syncState.value.isOfflineSimulated || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        val existingFlag = user.userMetadata?.get("collections_user_cleared")?.jsonPrimitive?.booleanOrNull == true
        if (existingFlag == cleared) return
        runCatchingLogged("update collections_user_cleared metadata") {
            val existingMeta = user.userMetadata
            val mergedMeta = buildJsonObject {
                existingMeta?.forEach { (k, v) -> put(k, v) }
                put("collections_user_cleared", cleared)
            }
            NetworkModule.supabase.auth.updateUser {
                data = mergedMeta
            }
        }
    }

    private suspend fun syncCurrentPreferencesToSupabase(
        prefsOverride: ThemePreferences? = null,
    ) {
        if (!enableBackgroundSync || _syncState.value.isOfflineSimulated || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        val prefs = prefsOverride ?: themeStore.getPreferencesSync()
        val diaryDates = metadataStore.diaryDatesIsoMap()
        val existingMeta = user.userMetadata

        val diaryJson = buildJsonObject {
            diaryDates.forEach { (k, v) -> put(k, v) }
        }

        val mergedMeta = buildJsonObject {
            existingMeta?.forEach { (k, v) -> put(k, v) }
            put("color_world", prefs.palette.name.lowercase())
            put("theme_mode", prefs.themeMode.name.lowercase())
            put("duotone_posters", prefs.duotonePosters)
            put("diary_dates", diaryJson)
        }

        NetworkModule.supabase.auth.updateUser {
            data = mergedMeta
        }
    }

    private suspend fun applyRemoteUserMetadata(user: UserInfo) {
        val meta = user.userMetadata ?: return
        val colorWorldRaw = meta["color_world"]?.jsonPrimitive?.contentOrNull
        if (!colorWorldRaw.isNullOrBlank()) {
            val palette = ExpressivePalette.entries.firstOrNull {
                it.name.equals(colorWorldRaw, ignoreCase = true)
            }
            if (palette != null) {
                themeStore.setPalette(palette)
            }
        }

        val themeModeRaw = meta["theme_mode"]?.jsonPrimitive?.contentOrNull
        if (!themeModeRaw.isNullOrBlank()) {
            val mode = ThemeMode.entries.firstOrNull {
                it.name.equals(themeModeRaw, ignoreCase = true)
            }
            if (mode != null) {
                themeStore.setThemeMode(mode)
            }
        }

        meta["duotone_posters"]?.jsonPrimitive?.booleanOrNull?.let { duotone ->
            themeStore.setDuotonePosters(duotone)
        }

        val remoteDiaryEl = meta["diary_dates"]
        if (remoteDiaryEl is JsonObject) {
            val dateMap = remoteDiaryEl.mapNotNull { (k, v) ->
                val str = v.jsonPrimitive.contentOrNull ?: return@mapNotNull null
                k to str
            }.toMap()
            metadataStore.mergeRemoteDiaryDates(dateMap)
        }
    }

    // ── Internal Sync & LWW Queue Helpers ─────────────────────────────────────

    suspend fun syncMediaMutation(entity: MediaItemEntity) {
        if (!enableBackgroundSync || _syncState.value.isOfflineSimulated || !NetworkModule.isSupabaseConfigured) {
            if (_syncState.value.isOfflineSimulated) {
                enqueuePendingMutation("UPSERT_MEDIA", loopaRepoJson.encodeToString(entity.toRemote("guest_user")))
            }
            return
        }

        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return

        val remote = entity.toRemote(user.id)
        try {
            NetworkModule.supabase.postgrest["media_items"].upsert(remote) {
                onConflict = "id,user_id,media_type"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LOOPA_REPO_TAG, "Supabase upsert failed, enqueueing to offline queue: ${e.message}")
            enqueuePendingMutation("UPSERT_MEDIA", loopaRepoJson.encodeToString(remote))
        }
    }

    suspend fun syncMediaDelete(entity: MediaItemEntity) {
        if (_syncState.value.isOfflineSimulated) {
            enqueuePendingMutation("DELETE_MEDIA", loopaRepoJson.encodeToString(entity.toRemote("guest_user")))
            return
        }
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        val remoteStub = entity.toRemote(user.id)
        try {
            NetworkModule.supabase.postgrest["media_items"].delete {
                filter {
                    eq("id", entity.id)
                    eq("user_id", user.id)
                    eq("media_type", entity.mediaType)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LOOPA_REPO_TAG, "Supabase delete failed, enqueueing DELETE_MEDIA: ${e.message}")
            enqueuePendingMutation("DELETE_MEDIA", loopaRepoJson.encodeToString(remoteStub))
        }
    }

    suspend fun syncCollectionUpsert(collection: CustomCollection) {
        if (_syncState.value.isOfflineSimulated) {
            enqueuePendingMutation("UPSERT_COLLECTION", loopaRepoJson.encodeToString(collection.toRemote("guest_user")))
            return
        }
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        val remote = collection.toRemote(user.id)
        try {
            NetworkModule.supabase.postgrest["collections"].upsert(remote)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LOOPA_REPO_TAG, "Supabase collections upsert failed, enqueueing: ${e.message}")
            enqueuePendingMutation("UPSERT_COLLECTION", loopaRepoJson.encodeToString(remote))
        }
    }

    suspend fun syncCollectionDelete(collectionId: String) {
        val stub = RemoteCollection(id = collectionId, userId = "guest_user", name = "")
        if (_syncState.value.isOfflineSimulated) {
            enqueuePendingMutation("DELETE_COLLECTION", loopaRepoJson.encodeToString(stub))
            return
        }
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        try {
            NetworkModule.supabase.postgrest["collections"].delete {
                filter {
                    eq("id", collectionId)
                    eq("user_id", user.id)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LOOPA_REPO_TAG, "Supabase collections delete failed, enqueueing: ${e.message}")
            enqueuePendingMutation("DELETE_COLLECTION", loopaRepoJson.encodeToString(stub.copy(userId = user.id)))
        }
    }

    suspend fun syncEpisodesUpsert(episodes: List<WatchedEpisodeEntity>) {
        if (episodes.isEmpty()) return
        if (_syncState.value.isOfflineSimulated) {
            episodes.forEach { ep ->
                enqueuePendingMutation("UPSERT_EPISODE", loopaRepoJson.encodeToString(ep.toRemote("guest_user")))
            }
            return
        }
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        val remoteRows = episodes.map { it.toRemote(user.id) }
        try {
            NetworkModule.supabase.postgrest["watched_episodes"].upsert(remoteRows) {
                onConflict = "user_id,media_id,media_type,season_number,episode_number"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LOOPA_REPO_TAG, "Supabase watched_episodes upsert failed, enqueueing: ${e.message}")
            remoteRows.forEach { ep ->
                enqueuePendingMutation("UPSERT_EPISODE", loopaRepoJson.encodeToString(ep))
            }
        }
    }

    suspend fun syncEpisodeDelete(
        mediaId: Int,
        mediaType: String,
        seasonNumber: Int,
        episodeNumber: Int,
    ) {
        val stub = RemoteWatchedEpisode(
            mediaId = mediaId,
            userId = "guest_user",
            mediaType = mediaType,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
        )
        if (_syncState.value.isOfflineSimulated) {
            enqueuePendingMutation("DELETE_EPISODE", loopaRepoJson.encodeToString(stub))
            return
        }
        if (!enableBackgroundSync || !NetworkModule.isSupabaseConfigured) return
        val user = runCatchingLogged("read current Supabase user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
        try {
            NetworkModule.supabase.postgrest["watched_episodes"].delete {
                filter {
                    eq("user_id", user.id)
                    eq("media_id", mediaId)
                    eq("media_type", mediaType)
                    eq("season_number", seasonNumber)
                    eq("episode_number", episodeNumber)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LOOPA_REPO_TAG, "Supabase watched_episodes delete failed, enqueueing: ${e.message}")
            enqueuePendingMutation("DELETE_EPISODE", loopaRepoJson.encodeToString(stub.copy(userId = user.id)))
        }
    }

    private suspend fun enqueuePendingMutation(opType: String, payload: String) {
        pendingOpDao.enqueue(
            PendingOpEntity(
                opType = opType,
                payload = payload
            )
        )
        val count = runCatchingLogged("count pending ops after enqueue") { pendingOpDao.count() }.getOrDefault(0)
        _syncState.update { it.copy(pendingOperationsCount = count) }
    }

    private fun refreshPendingOpsCount() {
        scope.launch {
            val count = runCatchingLogged("refresh pending ops count") { pendingOpDao.count() }.getOrDefault(0)
            _syncState.update { it.copy(pendingOperationsCount = count) }
        }
    }

    private suspend fun syncWithRemote() = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            if (!NetworkModule.isSupabaseConfigured || _syncState.value.isOfflineSimulated) return@withContext
            val user = runCatchingLogged("read auth user for syncWithRemote") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return@withContext

            flushPendingOperations()

            val remoteItems = runCatchingLogged("fetch remote media_items") {
                NetworkModule.supabase.postgrest["media_items"].select {
                    filter { eq("user_id", user.id) }
                }.decodeList<RemoteMediaItem>()
            }.getOrNull() ?: return@withContext

            val remoteEpisodes = runCatchingLogged("fetch remote watched_episodes") {
                NetworkModule.supabase.postgrest["watched_episodes"].select {
                    filter { eq("user_id", user.id) }
                }.decodeList<RemoteWatchedEpisode>()
            }.getOrNull()

            var remoteCollections = runCatchingLogged("fetch remote collections") {
                NetworkModule.supabase.postgrest["collections"].select {
                    filter { eq("user_id", user.id) }
                }.decodeList<RemoteCollection>()
            }.getOrNull()

            if (remoteCollections != null && remoteCollections.isEmpty()) {
                val userCleared = user.userMetadata?.get("collections_user_cleared")?.jsonPrimitive?.booleanOrNull == true
                val hasPendingColDeletes = runCatchingLogged("check pending collection deletes") {
                    pendingOpDao.getAll().any { it.opType == "DELETE_COLLECTION" }
                }.getOrDefault(false)
                if (!userCleared && !hasPendingColDeletes) {
                    val now = System.currentTimeMillis()
                    val starterRemote = ThemePreferencesStore.defaultStarterCollections().map {
                        it.copy(updatedAtMillis = now).toRemote(user.id)
                    }
                    runCatchingLogged("seed remote starter collections") {
                        NetworkModule.supabase.postgrest["collections"].upsert(starterRemote)
                    }.onSuccess {
                        remoteCollections = starterRemote
                    }
                }
            }

            reconcileWithRemoteSnapshot(
                remoteItems = remoteItems,
                remoteEpisodes = remoteEpisodes,
                remoteCollections = remoteCollections,
            )
        }
    }

    suspend fun reconcileWithRemoteSnapshot(
        remoteItems: List<RemoteMediaItem>,
        remoteEpisodes: List<RemoteWatchedEpisode>?,
        remoteCollections: List<RemoteCollection>?,
    ) = withContext(Dispatchers.IO) {
        val pendingOps = runCatchingLogged("read pending ops for reconcile") { pendingOpDao.getAll() }.getOrDefault(emptyList())
        val pendingUpsertMediaKeys = mutableSetOf<String>()
        val pendingDeleteMediaKeys = mutableSetOf<String>()
        val pendingUpsertEpisodeKeys = mutableSetOf<String>()
        val pendingDeleteEpisodeKeys = mutableSetOf<String>()
        val pendingUpsertCollections = linkedMapOf<String, Pair<CustomCollection, Long>>()
        val pendingDeleteCollectionIds = mutableSetOf<String>()

        pendingOps.forEach { op ->
            when (op.opType) {
                "UPSERT_MEDIA" -> runCatchingLogged("decode pending UPSERT_MEDIA ${op.localId}") {
                    loopaRepoJson.decodeFromString<RemoteMediaItem>(op.payload)
                }.getOrNull()?.let {
                    pendingUpsertMediaKeys.add("${it.id}_${it.mediaType}")
                }
                "DELETE_MEDIA" -> runCatchingLogged("decode pending DELETE_MEDIA ${op.localId}") {
                    loopaRepoJson.decodeFromString<RemoteMediaItem>(op.payload)
                }.getOrNull()?.let {
                    pendingDeleteMediaKeys.add("${it.id}_${it.mediaType}")
                }
                "UPSERT_EPISODE" -> runCatchingLogged("decode pending UPSERT_EPISODE ${op.localId}") {
                    loopaRepoJson.decodeFromString<RemoteWatchedEpisode>(op.payload)
                }.getOrNull()?.let {
                    pendingUpsertEpisodeKeys.add("${it.mediaId}_${it.mediaType}_${it.seasonNumber}_${it.episodeNumber}")
                    pendingUpsertMediaKeys.add("${it.mediaId}_${it.mediaType}")
                }
                "DELETE_EPISODE" -> runCatchingLogged("decode pending DELETE_EPISODE ${op.localId}") {
                    loopaRepoJson.decodeFromString<RemoteWatchedEpisode>(op.payload)
                }.getOrNull()?.let {
                    pendingDeleteEpisodeKeys.add("${it.mediaId}_${it.mediaType}_${it.seasonNumber}_${it.episodeNumber}")
                    pendingUpsertMediaKeys.add("${it.mediaId}_${it.mediaType}")
                }
                "UPSERT_COLLECTION" -> runCatchingLogged("decode pending UPSERT_COLLECTION ${op.localId}") {
                    loopaRepoJson.decodeFromString<RemoteCollection>(op.payload)
                }.getOrNull()?.let {
                    val ts = parseIsoToEpochMillis(op.enqueuedAt).takeIf { t -> t > 0L } ?: parseIsoToEpochMillis(it.updatedAt)
                    pendingUpsertCollections[it.id] = it.toCustomCollection() to ts
                    pendingDeleteCollectionIds.remove(it.id)
                }
                "DELETE_COLLECTION" -> runCatchingLogged("decode pending DELETE_COLLECTION ${op.localId}") {
                    loopaRepoJson.decodeFromString<RemoteCollection>(op.payload)
                }.getOrNull()?.let {
                    pendingDeleteCollectionIds.add(it.id)
                    pendingUpsertCollections.remove(it.id)
                }
            }
        }

        val allPendingMediaKeys = pendingUpsertMediaKeys + pendingDeleteMediaKeys
        val remoteMediaKeys = remoteItems.map { "${it.id}_${it.mediaType}" }.toSet()

        val localItems = mediaItemDao.getAllMediaItemsSync()
        val localMap = localItems.associateBy { "${it.id}_${it.mediaType}" }

        // 1. Insert/update authoritative remote media_items
        remoteItems.forEach { remote ->
            val key = "${remote.id}_${remote.mediaType}"
            if (key in pendingDeleteMediaKeys) return@forEach
            val local = localMap[key]
            val remoteTs = parseIsoToEpochMillis(remote.updatedAt)
            val localTs = parseIsoToEpochMillis(local?.updatedAt)
            val shouldApply = local == null ||
                (key !in pendingUpsertMediaKeys && (remoteTs >= localTs || localTs <= GUEST_SEED_EPOCH_MS))
            if (shouldApply) {
                mediaItemDao.insertMediaItem(remote.toEntity())
            }
        }

        // 2. Reconcile deletions: delete local media_items not in Supabase (unless pending in pendingOpDao)
        localItems.forEach { local ->
            val key = "${local.id}_${local.mediaType}"
            if (key !in remoteMediaKeys && key !in allPendingMediaKeys) {
                watchedEpisodeDao.deleteAllForMedia(local.id, local.mediaType)
                mediaItemDao.deleteMediaItem(local.id, local.mediaType)
            }
        }

        // 3. Reconcile watched_episodes safely after media_items (satisfying Foreign Key)
        if (remoteEpisodes != null) {
            val validMediaKeys = mediaItemDao.getAllMediaItemsSync()
                .map { "${it.id}_${it.mediaType}" }
                .toSet()
            val remoteEpKeys = remoteEpisodes.map {
                "${it.mediaId}_${it.mediaType}_${it.seasonNumber}_${it.episodeNumber}"
            }.toSet()

            val validEntities = remoteEpisodes
                .filter { ep ->
                    val mediaKey = "${ep.mediaId}_${ep.mediaType}"
                    val epKey = "${ep.mediaId}_${ep.mediaType}_${ep.seasonNumber}_${ep.episodeNumber}"
                    mediaKey in validMediaKeys && epKey !in pendingDeleteEpisodeKeys
                }
                .map { ep ->
                    WatchedEpisodeEntity(
                        mediaId = ep.mediaId,
                        mediaType = ep.mediaType,
                        seasonNumber = ep.seasonNumber,
                        episodeNumber = ep.episodeNumber,
                        watchedAt = ep.watchedAt,
                    )
                }
            if (validEntities.isNotEmpty()) {
                runCatchingLogged("insert reconciled watched episodes") { watchedEpisodeDao.insertWatchedEpisodes(validEntities) }
            }

            val allPendingEpKeys = pendingUpsertEpisodeKeys + pendingDeleteEpisodeKeys
            val localEpisodes = watchedEpisodeDao.getAllWatchedEpisodesSync()
            localEpisodes.forEach { localEp ->
                val epKey = "${localEp.mediaId}_${localEp.mediaType}_${localEp.seasonNumber}_${localEp.episodeNumber}"
                val mediaKey = "${localEp.mediaId}_${localEp.mediaType}"
                if (epKey !in remoteEpKeys && epKey !in allPendingEpKeys && mediaKey !in allPendingMediaKeys) {
                    watchedEpisodeDao.deleteWatchedEpisode(
                        localEp.mediaId,
                        localEp.mediaType,
                        localEp.seasonNumber,
                        localEp.episodeNumber,
                    )
                }
            }
        }

        // 4. Reconcile public.collections (Cloud-First; do not mix starter guest collections when signed in)
        if (remoteCollections != null) {
            val byId = linkedMapOf<String, CustomCollection>()
            remoteCollections.forEach { remoteCol ->
                if (remoteCol.id !in pendingDeleteCollectionIds) {
                    byId[remoteCol.id] = remoteCol.toCustomCollection()
                }
            }
            pendingUpsertCollections.forEach { (id, pair) ->
                val (pendingCol, pendingTs) = pair
                val existing = byId[id]
                if (existing == null || pendingTs >= existing.updatedAtMillis) {
                    byId[id] = pendingCol
                }
            }
            val reconciledCollections = byId.values.toList()
            library.setCustomCollections(reconciledCollections)
            themeStore.setCustomCollections(reconciledCollections)
        }

        library.refreshCatalogFromRoom()
    }

    private suspend fun reconcileWatchedEpisodesFromRemote(userId: String) {
        val remoteEpisodes = runCatchingLogged("fetch remote watched_episodes for reconcile") {
            NetworkModule.supabase.postgrest["watched_episodes"].select {
                filter { eq("user_id", userId) }
            }.decodeList<RemoteWatchedEpisode>()
        }.getOrNull() ?: return

        val validMediaKeys = mediaItemDao.getAllMediaItemsSync()
            .map { "${it.id}_${it.mediaType}" }
            .toSet()
        val remoteEpKeys = remoteEpisodes.map {
            "${it.mediaId}_${it.mediaType}_${it.seasonNumber}_${it.episodeNumber}"
        }.toSet()

        val validEntities = remoteEpisodes
            .filter { "${it.mediaId}_${it.mediaType}" in validMediaKeys }
            .map { ep ->
                WatchedEpisodeEntity(
                    mediaId = ep.mediaId,
                    mediaType = ep.mediaType,
                    seasonNumber = ep.seasonNumber,
                    episodeNumber = ep.episodeNumber,
                    watchedAt = ep.watchedAt,
                )
            }
        if (validEntities.isNotEmpty()) {
            runCatchingLogged("insert watched episodes from remote") { watchedEpisodeDao.insertWatchedEpisodes(validEntities) }
        }
        watchedEpisodeDao.getAllWatchedEpisodesSync().forEach { localEp ->
            val epKey = "${localEp.mediaId}_${localEp.mediaType}_${localEp.seasonNumber}_${localEp.episodeNumber}"
            if (epKey !in remoteEpKeys) {
                watchedEpisodeDao.deleteWatchedEpisode(
                    localEp.mediaId,
                    localEp.mediaType,
                    localEp.seasonNumber,
                    localEp.episodeNumber,
                )
            }
        }
    }

    private suspend fun syncCollectionsFromRemote(userId: String) {
        val remoteCollections = runCatchingLogged("fetch remote collections for sync") {
            NetworkModule.supabase.postgrest["collections"].select {
                filter { eq("user_id", userId) }
            }.decodeList<RemoteCollection>()
        }.getOrNull() ?: return
        val mapped = remoteCollections.map { it.toCustomCollection() }
        library.setCustomCollections(mapped)
        themeStore.setCustomCollections(mapped)
    }

    // ── Supabase Realtime Observation ─────────────────────────────────────────

    private fun startRealtimeObservation() {
        realtimeJob?.cancel()
        realtimeJob = scope.launch {
            observeRealtimeChanges()
        }
    }

    private fun stopRealtimeObservation() {
        realtimeJob?.cancel()
        realtimeJob = null
        val ch = activeRealtimeChannel
        activeRealtimeChannel = null
        if (ch != null) {
            scope.launch {
                runCatchingLogged("unsubscribe realtime channel") { ch.unsubscribe() }
            }
        }
    }

    private suspend fun observeRealtimeChanges() {
        try {
            if (!NetworkModule.isSupabaseConfigured) return
            val user = runCatchingLogged("read realtime auth user") { NetworkModule.supabase.auth.currentUserOrNull() }.getOrNull() ?: return
            activeRealtimeChannel?.let { old -> runCatchingLogged("unsubscribe previous realtime channel") { old.unsubscribe() } }

            val channel = NetworkModule.supabase.channel("loopa_realtime_${user.id.take(8)}")
            activeRealtimeChannel = channel

            val mediaFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "media_items"
                filter("user_id", FilterOperator.EQ, user.id)
            }
            val episodeFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "watched_episodes"
                filter("user_id", FilterOperator.EQ, user.id)
            }
            val collectionsFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "collections"
                filter("user_id", FilterOperator.EQ, user.id)
            }

            runCatchingLogged("connect Supabase realtime") { NetworkModule.supabase.realtime.connect() }
            coroutineScope {
                launch { mediaFlow.collect { action -> handleMediaRealtimeAction(user.id, action) } }
                launch { episodeFlow.collect { action -> handleEpisodeRealtimeAction(user.id, action) } }
                launch { collectionsFlow.collect { action -> handleCollectionRealtimeAction(user.id, action) } }
                channel.subscribe()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LOOPA_REPO_TAG, "Realtime observation notice: ${e.message}")
        }
    }

    private suspend fun handleMediaRealtimeAction(userId: String, action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val record = if (action is PostgresAction.Insert) action.record else (action as PostgresAction.Update).record
                val remote = runCatchingLogged("decode realtime media_items record") {
                    loopaRepoJson.decodeFromJsonElement(RemoteMediaItem.serializer(), record)
                }.getOrNull()
                if (remote != null && remote.userId == userId) {
                    mediaItemDao.insertMediaItem(remote.toEntity())
                }
            }
            is PostgresAction.Delete -> {
                val id = action.oldRecord.intField("id")
                val mediaType = action.oldRecord.stringField("media_type")
                if (id != null && !mediaType.isNullOrBlank()) {
                    watchedEpisodeDao.deleteAllForMedia(id, mediaType)
                    mediaItemDao.deleteMediaItem(id, mediaType)
                } else {
                    runCatchingLogged("syncWithRemote after realtime delete") { syncWithRemote() }
                }
            }
            else -> Unit
        }
    }

    private suspend fun handleEpisodeRealtimeAction(userId: String, action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val record = if (action is PostgresAction.Insert) action.record else (action as PostgresAction.Update).record
                val mediaId = record.intField("media_id")
                val mediaType = record.stringField("media_type")
                val seasonNumber = record.intField("season_number")
                val episodeNumber = record.intField("episode_number")
                val watchedAt = record.stringField("watched_at") ?: Instant.now().toString()
                if (mediaId != null && !mediaType.isNullOrBlank() && seasonNumber != null && episodeNumber != null) {
                    ensureParentMediaItemExistsInRoom(userId, mediaId, mediaType)
                    if (mediaItemDao.getMediaItem(mediaId, mediaType) != null) {
                        watchedEpisodeDao.insertWatchedEpisode(
                            WatchedEpisodeEntity(
                                mediaId = mediaId,
                                mediaType = mediaType,
                                seasonNumber = seasonNumber,
                                episodeNumber = episodeNumber,
                                watchedAt = watchedAt,
                            )
                        )
                        updateCurrentEpisodeCountInRoom(mediaId, mediaType)
                    }
                } else {
                    reconcileWatchedEpisodesFromRemote(userId)
                }
            }
            is PostgresAction.Delete -> {
                val old = action.oldRecord
                val mediaId = old.intField("media_id")
                val mediaType = old.stringField("media_type")
                val seasonNumber = old.intField("season_number")
                val episodeNumber = old.intField("episode_number")
                if (mediaId != null && !mediaType.isNullOrBlank() && seasonNumber != null && episodeNumber != null) {
                    watchedEpisodeDao.deleteWatchedEpisode(mediaId, mediaType, seasonNumber, episodeNumber)
                    updateCurrentEpisodeCountInRoom(mediaId, mediaType)
                } else {
                    reconcileWatchedEpisodesFromRemote(userId)
                }
            }
            else -> Unit
        }
    }

    private suspend fun handleCollectionRealtimeAction(userId: String, action: PostgresAction) {
        when (action) {
            is PostgresAction.Insert,
            is PostgresAction.Update -> {
                val record = if (action is PostgresAction.Insert) action.record else (action as PostgresAction.Update).record
                val colId = record.stringField("id")
                if (!colId.isNullOrBlank()) {
                    val remote = runCatchingLogged("fetch realtime collection $colId") {
                        NetworkModule.supabase.postgrest["collections"].select {
                            filter {
                                eq("id", colId)
                                eq("user_id", userId)
                            }
                        }.decodeSingleOrNull<RemoteCollection>()
                    }.getOrNull() ?: parseRemoteCollectionFromRecord(record, userId)
                    if (remote != null) {
                        val mapped = remote.toCustomCollection()
                        val next = library.customCollections.value.let { existing ->
                            if (existing.any { it.id == mapped.id }) {
                                existing.map { if (it.id == mapped.id) mapped else it }
                            } else {
                                listOf(mapped) + existing
                            }
                        }
                        library.setCustomCollections(next)
                        themeStore.setCustomCollections(next)
                    }
                } else {
                    syncCollectionsFromRemote(userId)
                }
            }
            is PostgresAction.Delete -> {
                val colId = action.oldRecord.stringField("id")
                if (!colId.isNullOrBlank()) {
                    val next = library.customCollections.value.filterNot { it.id == colId }
                    library.setCustomCollections(next)
                    themeStore.setCustomCollections(next)
                } else {
                    syncCollectionsFromRemote(userId)
                }
            }
            else -> Unit
        }
    }

    private suspend fun ensureParentMediaItemExistsInRoom(userId: String, mediaId: Int, mediaType: String) {
        if (mediaItemDao.getMediaItem(mediaId, mediaType) != null) return
        val remoteParent = runCatchingLogged("fetch parent media_item $mediaId") {
            NetworkModule.supabase.postgrest["media_items"].select {
                filter {
                    eq("id", mediaId)
                    eq("user_id", userId)
                    eq("media_type", mediaType)
                }
            }.decodeSingleOrNull<RemoteMediaItem>()
        }.getOrNull()
        if (remoteParent != null) {
            mediaItemDao.insertMediaItem(remoteParent.toEntity())
        }
    }

    private suspend fun updateCurrentEpisodeCountInRoom(mediaId: Int, mediaType: String) {
        val existing = mediaItemDao.getMediaItem(mediaId, mediaType) ?: return
        val count = watchedEpisodeDao.countWatchedForMedia(mediaId, mediaType)
        if (existing.currentEpisode != count) {
            mediaItemDao.insertMediaItem(existing.copy(currentEpisode = count))
        }
    }

    private fun parseRemoteCollectionFromRecord(record: JsonObject, fallbackUserId: String): RemoteCollection? {
        val id = record.stringField("id") ?: return null
        val name = record.stringField("name") ?: "Collection"
        val emoji = record.stringField("emoji") ?: "clapper"
        val accentIndex = record.intField("accent_index") ?: 0
        val userId = record.stringField("user_id") ?: fallbackUserId
        val updatedAt = record.stringField("updated_at")
        val mediaIdsEl = record["media_ids"]
        val mediaIds = when (mediaIdsEl) {
            is JsonArray -> mediaIdsEl.mapNotNull { it.jsonPrimitive.contentOrNull }
            is JsonPrimitive -> mediaIdsEl.contentOrNull
                ?.trim()
                ?.removePrefix("{")
                ?.removeSuffix("}")
                ?.split(",")
                ?.map { it.trim().trim('"') }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
            else -> emptyList()
        }
        return RemoteCollection(
            id = id,
            userId = userId,
            name = name,
            emoji = emoji,
            accentIndex = accentIndex,
            mediaIds = mediaIds,
            updatedAt = updatedAt,
        )
    }
}
