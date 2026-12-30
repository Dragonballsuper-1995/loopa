package com.loopa.data

import com.loopa.model.ArtworkKey
import com.loopa.model.Episode
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.Season
import com.loopa.model.WatchStatus
import com.loopa.network.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

data class PkcePair(
    val codeVerifier: String,
    val codeChallenge: String,
    val state: String,
)

data class OAuthCallbackResult(
    val provider: TrackerProvider,
    val code: String? = null,
    val accessToken: String? = null,
    val state: String? = null,
    val error: String? = null,
    val expiresInSeconds: Long? = null,
)

data class SyncResult(
    val success: Boolean,
    val provider: TrackerProvider,
    val pulledItems: List<MediaItem> = emptyList(),
    val pushedCount: Int = 0,
    val message: String,
    val requiresConfiguration: Boolean = false,
)

data class WebhookEndpoints(
    val baseUrl: String,
    val genericUrl: String,
    val jellyfinUrl: String,
    val kodiUrl: String,
    val plexUrl: String,
    val stremioUrl: String,
    val webhookKey: String,
)

/**
 * Manages OAuth authorize URLs, PKCE generation, deep-link callbacks (`app://loopa.sync/callback`),
 * media-server webhook URL generation, and two-way sync calls for AniList, MAL, Kitsu, SIMKL, and TMDB.
 */
class TrackerSyncManager(
    private val store: ConnectedAccountsStore,
    private val httpClient: OkHttpClient = NetworkModule.okHttpClient,
    private val proxyBaseUrlProvider: () -> String = NetworkModule::resolveAiProxyBaseUrl,
) {

    /**
     * Generates and persists a PKCE verifier/challenge/state tuple for [provider],
     * then returns the OAuth authorization URL ready to open in a browser.
     */
    fun prepareOAuthUrl(
        provider: TrackerProvider,
        clientId: String,
        redirectUri: String = OAUTH_REDIRECT_URI,
    ): String? {
        val cleanClientId = clientId.trim()
        if (cleanClientId.isEmpty()) return null
        val pkce = generatePkcePair(provider)
        store.savePendingPkce(provider, pkce.codeVerifier, pkce.state)
        return buildAuthorizeUrl(provider, cleanClientId, redirectUri, pkce)
    }

    /**
     * Builds webhook URLs for Jellyfin, Kodi, Plex, and Stremio scrobbling.
     */
    fun buildWebhookEndpoints(): WebhookEndpoints =
        buildWebhookEndpoints(
            proxyBaseUrl = proxyBaseUrlProvider(),
            webhookKey = store.getOrCreateWebhookKey(),
        )

    /**
     * Stores a personal access token (works immediately for AniList, TMDB, Kitsu, SIMKL, MAL).
     */
    fun connectWithPersonalToken(
        provider: TrackerProvider,
        token: String,
        accountId: String? = null,
        username: String? = null,
        clientId: String? = null,
    ): SyncResult {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) {
            return SyncResult(
                success = false,
                provider = provider,
                message = "Please enter a valid access token.",
            )
        }
        store.saveConnection(
            provider = provider,
            accessToken = cleanToken,
            accountId = accountId,
            username = username,
            clientId = clientId,
        )
        return SyncResult(
            success = true,
            provider = provider,
            message = "Connected to ${provider.displayName}. Tap Sync Now to import your list.",
        )
    }

    /**
     * Handles an incoming `app://loopa.sync/callback` deep link URI string.
     * Implicit-flow access tokens (AniList) are saved immediately; auth codes are exchanged
     * via the Loopa Cloudflare Worker `/api/sync/oauth/exchange`.
     */
    suspend fun handleCallback(uriString: String): SyncResult = withContext(Dispatchers.IO) {
        val parsed = parseOAuthCallback(uriString)
            ?: return@withContext SyncResult(
                success = false,
                provider = TrackerProvider.ANILIST,
                message = "Unrecognized sync callback URI.",
            )

        if (!parsed.error.isNullOrBlank()) {
            return@withContext SyncResult(
                success = false,
                provider = parsed.provider,
                message = "${parsed.provider.displayName} authorization failed: ${parsed.error}",
            )
        }

        val pendingPkce = store.consumePendingPkce(parsed.provider)
        if (pendingPkce != null && !parsed.state.isNullOrBlank() && pendingPkce.second.isNotBlank() &&
            pendingPkce.second != parsed.state
        ) {
            return@withContext SyncResult(
                success = false,
                provider = parsed.provider,
                message = "${parsed.provider.displayName} state verification failed. Please retry.",
            )
        }

        if (!parsed.accessToken.isNullOrBlank()) {
            val expiresAt = parsed.expiresInSeconds?.let { System.currentTimeMillis() + it * 1000L }
            store.saveConnection(
                provider = parsed.provider,
                accessToken = parsed.accessToken,
                expiresAtMillis = expiresAt,
            )
            return@withContext SyncResult(
                success = true,
                provider = parsed.provider,
                message = "Connected to ${parsed.provider.displayName}.",
            )
        }

        val code = parsed.code?.takeIf { it.isNotBlank() }
            ?: return@withContext SyncResult(
                success = false,
                provider = parsed.provider,
                message = "Missing authorization code from ${parsed.provider.displayName}.",
            )

        exchangeCodeWithBackend(
            provider = parsed.provider,
            code = code,
            codeVerifier = pendingPkce?.first,
        )
    }

    /**
     * Performs a pull (and supported push) sync against the connected tracker API.
     * Gracefully reports missing configuration, offline errors, or HTTP errors without crashing.
     */
    suspend fun syncProvider(
        provider: TrackerProvider,
        localLibrary: List<MediaItem> = emptyList(),
    ): SyncResult = withContext(Dispatchers.IO) {
        if (provider == TrackerProvider.MEDIA_SERVER_WEBHOOK) {
            val endpoints = buildWebhookEndpoints()
            val now = System.currentTimeMillis()
            val msg = "Webhook ready for Jellyfin, Kodi, Plex & Stremio (${endpoints.genericUrl.substringBefore('?')})."
            store.updateSyncStatus(provider, now, msg)
            return@withContext SyncResult(success = true, provider = provider, message = msg)
        }

        val account = store.getAccount(provider)
        val token = account?.accessToken?.takeIf { it.isNotBlank() }
        if (account == null || !account.isConnected || token == null) {
            return@withContext SyncResult(
                success = false,
                provider = provider,
                message = "${provider.displayName} is not connected yet. Connect with OAuth or paste a personal token.",
                requiresConfiguration = true,
            )
        }

        val result = try {
            when (provider) {
                TrackerProvider.ANILIST -> syncAniList(token, localLibrary)
                TrackerProvider.MAL -> syncMal(token)
                TrackerProvider.KITSU -> syncKitsu(token, account.accountId)
                TrackerProvider.SIMKL -> syncSimkl(token, account.clientId)
                TrackerProvider.TMDB -> syncTmdb(token, account.accountId)
                TrackerProvider.MEDIA_SERVER_WEBHOOK -> SyncResult(true, provider, message = "Webhook ready.")
            }
        } catch (e: IOException) {
            SyncResult(
                success = false,
                provider = provider,
                message = "Network error while syncing ${provider.displayName}. Check your connection and try again.",
            )
        } catch (_: Exception) {
            SyncResult(
                success = false,
                provider = provider,
                message = "Could not parse ${provider.displayName} response.",
            )
        }

        if (result.success) {
            store.updateSyncStatus(provider, System.currentTimeMillis(), result.message)
        }
        result
    }

    private fun exchangeCodeWithBackend(
        provider: TrackerProvider,
        code: String,
        codeVerifier: String?,
    ): SyncResult {
        val baseUrl = proxyBaseUrlProvider().trimEnd('/') + "/"
        val payload = JSONObject().apply {
            put("provider", provider.id)
            put("code", code)
            put("redirectUri", OAUTH_REDIRECT_URI)
            if (!codeVerifier.isNullOrBlank()) {
                put("codeVerifier", codeVerifier)
            }
        }
        val request = Request.Builder()
            .url("${baseUrl}api/sync/oauth/exchange")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (response.code == 501) {
                    val serverMsg = runCatching { JSONObject(bodyStr).optString("message") }
                        .getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "${provider.displayName} OAuth isn't configured on the server yet. You can paste a personal token instead."
                    return SyncResult(
                        success = false,
                        provider = provider,
                        message = serverMsg,
                        requiresConfiguration = true,
                    )
                }
                if (!response.isSuccessful) {
                    return SyncResult(
                        success = false,
                        provider = provider,
                        message = "Token exchange failed (${response.code}). Try connecting with a personal token.",
                    )
                }
                val json = JSONObject(bodyStr)
                val accessToken = json.optString("accessToken")
                    .ifBlank { json.optString("access_token") }
                    .takeIf { it.isNotBlank() }
                    ?: return SyncResult(
                        success = false,
                        provider = provider,
                        message = "Token exchange did not return an access token.",
                    )
                val refreshToken = json.optString("refreshToken")
                    .ifBlank { json.optString("refresh_token") }
                    .takeIf { it.isNotBlank() }
                val expiresIn = json.optLong("expiresIn", json.optLong("expires_in", 0L)).takeIf { it > 0L }
                val username = json.optString("username").takeIf { it.isNotBlank() }
                val accountId = json.optString("accountId").takeIf { it.isNotBlank() }

                store.saveConnection(
                    provider = provider,
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    username = username,
                    accountId = accountId,
                    expiresAtMillis = expiresIn?.let { System.currentTimeMillis() + it * 1000L },
                )
                SyncResult(
                    success = true,
                    provider = provider,
                    message = "Connected to ${provider.displayName}.",
                )
            }
        } catch (_: IOException) {
            SyncResult(
                success = false,
                provider = provider,
                message = "Could not reach sync server to finish ${provider.displayName} OAuth.",
            )
        }
    }

    private fun syncAniList(token: String, localLibrary: List<MediaItem>): SyncResult {
        val viewerQuery = JSONObject().apply {
            put("query", "query { Viewer { id name } }")
        }
        val viewerReq = Request.Builder()
            .url("https://graphql.anilist.co/")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .post(viewerQuery.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        var userId = 0
        var userName: String? = null
        httpClient.newCall(viewerReq).execute().use { res ->
            if (!res.isSuccessful) {
                return SyncResult(
                    success = false,
                    provider = TrackerProvider.ANILIST,
                    message = "AniList auth failed (HTTP ${res.code}). Check your token.",
                )
            }
            val viewer = JSONObject(res.body?.string().orEmpty())
                .optJSONObject("data")
                ?.optJSONObject("Viewer")
                ?: return SyncResult(false, TrackerProvider.ANILIST, message = "Could not load AniList profile.")
            userId = viewer.optInt("id", 0)
            userName = viewer.optString("name").takeIf { it.isNotBlank() }
        }

        if (userId <= 0) {
            return SyncResult(false, TrackerProvider.ANILIST, message = "Invalid AniList user profile.")
        }

        store.saveConnection(
            provider = TrackerProvider.ANILIST,
            accountId = userId.toString(),
            username = userName,
        )

        val listQuery = """
            query (${'$'}userId: Int) {
              MediaListCollection(userId: ${'$'}userId, type: ANIME) {
                lists {
                  entries {
                    status
                    score(format: POINT_10)
                    progress
                    media {
                      id
                      episodes
                      seasonYear
                      averageScore
                      title { english romaji }
                      coverImage { large }
                    }
                  }
                }
              }
            }
        """.trimIndent()
        val listBody = JSONObject().apply {
            put("query", listQuery)
            put("variables", JSONObject().put("userId", userId))
        }
        val listReq = Request.Builder()
            .url("https://graphql.anilist.co/")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .post(listBody.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val pulled = mutableListOf<MediaItem>()
        httpClient.newCall(listReq).execute().use { res ->
            if (!res.isSuccessful) {
                return SyncResult(
                    success = false,
                    provider = TrackerProvider.ANILIST,
                    message = "AniList list sync failed (HTTP ${res.code}).",
                )
            }
            val lists = JSONObject(res.body?.string().orEmpty())
                .optJSONObject("data")
                ?.optJSONObject("MediaListCollection")
                ?.optJSONArray("lists")
                ?: JSONArray()
            for (i in 0 until lists.length()) {
                val entries = lists.optJSONObject(i)?.optJSONArray("entries") ?: continue
                for (j in 0 until entries.length()) {
                    val entry = entries.optJSONObject(j) ?: continue
                    val media = entry.optJSONObject("media") ?: continue
                    val anilistId = media.optInt("id", 0).takeIf { it > 0 } ?: continue
                    val titleObj = media.optJSONObject("title")
                    val title = titleObj?.optString("english")?.takeIf { it.isNotBlank() }
                        ?: titleObj?.optString("romaji")?.takeIf { it.isNotBlank() }
                        ?: continue
                    val totalEps = media.optInt("episodes", 0).coerceAtLeast(entry.optInt("progress", 0))
                    val progress = entry.optInt("progress", 0).coerceAtLeast(0)
                    val score = entry.optInt("score", 0).takeIf { it in 1..10 }
                    val status = mapAniListStatus(entry.optString("status"))
                    val year = media.optInt("seasonYear", 2024).takeIf { it > 1900 } ?: 2024
                    val avgScore = media.optInt("averageScore", 80).toDouble() / 10.0
                    val poster = media.optJSONObject("coverImage")?.optString("large")?.takeIf { it.isNotBlank() }
                    pulled.add(
                        buildSyncedItem(
                            id = "anime_$anilistId",
                            title = title,
                            mediaType = MediaType.ANIME,
                            year = year,
                            status = status,
                            rating = score,
                            communityScore = avgScore,
                            totalEpisodes = totalEps,
                            watchedEpisodes = progress,
                            provider = "anilist",
                            posterUrl = poster,
                            notes = "Synced from AniList",
                        )
                    )
                }
            }
        }

        // Push local AniList items with known numeric IDs (capped at 10 per sync for rate safety)
        val pushed = pushAniListEntries(token, localLibrary.filter { it.provider.equals("anilist", ignoreCase = true) }.take(10))
        val msg = "Synced ${pulled.size} anime from AniList" + if (pushed > 0) " and pushed $pushed updates." else "."
        return SyncResult(success = true, provider = TrackerProvider.ANILIST, pulledItems = pulled, pushedCount = pushed, message = msg)
    }

    private fun pushAniListEntries(token: String, items: List<MediaItem>): Int {
        val mutation = """
            mutation (${'$'}mediaId: Int, ${'$'}status: MediaListStatus, ${'$'}progress: Int) {
              SaveMediaListEntry(mediaId: ${'$'}mediaId, status: ${'$'}status, progress: ${'$'}progress) { id }
            }
        """.trimIndent()
        var count = 0
        items.forEach { item ->
            val numericId = item.id.substringAfterLast('_').toIntOrNull()?.takeIf { it > 0 } ?: return@forEach
            val alStatus = when (item.watchStatus) {
                WatchStatus.WATCHING -> "CURRENT"
                WatchStatus.COMPLETED -> "COMPLETED"
                WatchStatus.ON_HOLD -> "PAUSED"
                WatchStatus.DROPPED -> "DROPPED"
                WatchStatus.PLAN_TO_WATCH -> "PLANNING"
                WatchStatus.NONE -> return@forEach
            }
            val body = JSONObject().apply {
                put("query", mutation)
                put(
                    "variables",
                    JSONObject()
                        .put("mediaId", numericId)
                        .put("status", alStatus)
                        .put("progress", item.watchedEpisodes)
                )
            }
            val req = Request.Builder()
                .url("https://graphql.anilist.co/")
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
            runCatching {
                httpClient.newCall(req).execute().use { res ->
                    if (res.isSuccessful) count++
                }
            }
        }
        return count
    }

    private fun syncMal(token: String): SyncResult {
        val req = Request.Builder()
            .url("https://api.myanimelist.net/v2/users/@me/animelist?fields=list_status,num_episodes,mean,start_season&limit=100")
            .header("Authorization", "Bearer $token")
            .build()

        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                return SyncResult(
                    success = false,
                    provider = TrackerProvider.MAL,
                    message = "MyAnimeList sync failed (HTTP ${res.code}). Check your token.",
                )
            }
            val data = JSONObject(res.body?.string().orEmpty()).optJSONArray("data") ?: JSONArray()
            val pulled = mutableListOf<MediaItem>()
            for (i in 0 until data.length()) {
                val entry = data.optJSONObject(i) ?: continue
                val node = entry.optJSONObject("node") ?: continue
                val malId = node.optInt("id", 0).takeIf { it > 0 } ?: continue
                val title = node.optString("title").takeIf { it.isNotBlank() } ?: continue
                val listStatus = entry.optJSONObject("list_status")
                val status = mapMalStatus(listStatus?.optString("status").orEmpty())
                val watched = listStatus?.optInt("num_episodes_watched", 0) ?: 0
                val total = node.optInt("num_episodes", 0).coerceAtLeast(watched)
                val score = listStatus?.optInt("score", 0)?.takeIf { it in 1..10 }
                val year = node.optJSONObject("start_season")?.optInt("year", 2024) ?: 2024
                val mean = node.optDouble("mean", 8.0).takeIf { !it.isNaN() && it > 0 } ?: 8.0
                val poster = node.optJSONObject("main_picture")?.optString("medium")?.takeIf { it.isNotBlank() }
                pulled.add(
                    buildSyncedItem(
                        id = "mal_$malId",
                        title = title,
                        mediaType = MediaType.ANIME,
                        year = year,
                        status = status,
                        rating = score,
                        communityScore = mean,
                        totalEpisodes = total,
                        watchedEpisodes = watched,
                        provider = "mal",
                        posterUrl = poster,
                        notes = "Synced from MyAnimeList",
                    )
                )
            }
            return SyncResult(
                success = true,
                provider = TrackerProvider.MAL,
                pulledItems = pulled,
                message = "Synced ${pulled.size} anime from MyAnimeList.",
            )
        }
    }

    private fun syncKitsu(token: String, existingAccountId: String?): SyncResult {
        var userId = existingAccountId?.takeIf { it.isNotBlank() }
        if (userId == null) {
            val meReq = Request.Builder()
                .url("https://kitsu.io/api/edge/users?filter[self]=true")
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.api+json")
                .build()
            httpClient.newCall(meReq).execute().use { res ->
                if (!res.isSuccessful) {
                    return SyncResult(false, TrackerProvider.KITSU, message = "Kitsu auth failed (HTTP ${res.code}).")
                }
                val firstUser = JSONObject(res.body?.string().orEmpty()).optJSONArray("data")?.optJSONObject(0)
                userId = firstUser?.optString("id")?.takeIf { it.isNotBlank() }
                val name = firstUser?.optJSONObject("attributes")?.optString("name")?.takeIf { it.isNotBlank() }
                if (userId != null) {
                    store.saveConnection(TrackerProvider.KITSU, accountId = userId, username = name)
                }
            }
        }
        val resolvedUserId = userId
            ?: return SyncResult(false, TrackerProvider.KITSU, message = "Could not determine Kitsu user ID.")

        val req = Request.Builder()
            .url("https://kitsu.io/api/edge/library-entries?filter[userId]=$resolvedUserId&filter[kind]=anime&include=anime&page[limit]=50")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.api+json")
            .build()

        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                return SyncResult(false, TrackerProvider.KITSU, message = "Kitsu library sync failed (HTTP ${res.code}).")
            }
            val root = JSONObject(res.body?.string().orEmpty())
            val included = root.optJSONArray("included") ?: JSONArray()
            val animeById = mutableMapOf<String, JSONObject>()
            for (i in 0 until included.length()) {
                val inc = included.optJSONObject(i) ?: continue
                if (inc.optString("type") == "anime") {
                    animeById[inc.optString("id")] = inc.optJSONObject("attributes") ?: JSONObject()
                }
            }
            val entries = root.optJSONArray("data") ?: JSONArray()
            val pulled = mutableListOf<MediaItem>()
            for (i in 0 until entries.length()) {
                val entry = entries.optJSONObject(i) ?: continue
                val attrs = entry.optJSONObject("attributes") ?: continue
                val animeId = entry.optJSONObject("relationships")
                    ?.optJSONObject("anime")
                    ?.optJSONObject("data")
                    ?.optString("id")
                    ?.takeIf { it.isNotBlank() } ?: continue
                val animeAttrs = animeById[animeId] ?: continue
                val title = animeAttrs.optString("canonicalTitle").takeIf { it.isNotBlank() } ?: continue
                val progress = attrs.optInt("progress", 0).coerceAtLeast(0)
                val total = animeAttrs.optInt("episodeCount", 0).coerceAtLeast(progress)
                val ratingTwenty = attrs.optInt("ratingTwenty", 0).takeIf { it > 0 }
                val ratingTen = ratingTwenty?.let { ((it + 1) / 2).coerceIn(1, 10) }
                val status = mapKitsuStatus(attrs.optString("status"))
                val year = animeAttrs.optString("startDate").take(4).toIntOrNull() ?: 2024
                val poster = animeAttrs.optJSONObject("posterImage")?.optString("medium")?.takeIf { it.isNotBlank() }
                pulled.add(
                    buildSyncedItem(
                        id = "kitsu_$animeId",
                        title = title,
                        mediaType = MediaType.ANIME,
                        year = year,
                        status = status,
                        rating = ratingTen,
                        communityScore = 8.2,
                        totalEpisodes = total,
                        watchedEpisodes = progress,
                        provider = "kitsu",
                        posterUrl = poster,
                        notes = "Synced from Kitsu",
                    )
                )
            }
            return SyncResult(
                success = true,
                provider = TrackerProvider.KITSU,
                pulledItems = pulled,
                message = "Synced ${pulled.size} anime from Kitsu.",
            )
        }
    }

    private fun syncSimkl(token: String, clientId: String?): SyncResult {
        val builder = Request.Builder()
            .url("https://api.simkl.com/sync/all-items")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
        if (!clientId.isNullOrBlank()) {
            builder.header("simkl-api-key", clientId)
        }
        httpClient.newCall(builder.build()).execute().use { res ->
            if (!res.isSuccessful) {
                val hint = if (clientId.isNullOrBlank()) " Add a SIMKL client ID if required." else ""
                return SyncResult(
                    success = false,
                    provider = TrackerProvider.SIMKL,
                    message = "SIMKL sync failed (HTTP ${res.code}).$hint",
                    requiresConfiguration = res.code == 401 || res.code == 403,
                )
            }
            val root = JSONObject(res.body?.string().orEmpty())
            val pulled = mutableListOf<MediaItem>()
            parseSimklBucket(root.optJSONArray("movies"), "movie", MediaType.MOVIE, pulled)
            parseSimklBucket(root.optJSONArray("shows"), "show", MediaType.TV, pulled)
            parseSimklBucket(root.optJSONArray("anime"), "show", MediaType.ANIME, pulled)
            return SyncResult(
                success = true,
                provider = TrackerProvider.SIMKL,
                pulledItems = pulled,
                message = "Synced ${pulled.size} titles from SIMKL.",
            )
        }
    }

    private fun parseSimklBucket(array: JSONArray?, objKey: String, type: MediaType, out: MutableList<MediaItem>) {
        if (array == null) return
        for (i in 0 until array.length()) {
            val entry = array.optJSONObject(i) ?: continue
            val mediaObj = entry.optJSONObject(objKey) ?: continue
            val title = mediaObj.optString("title").takeIf { it.isNotBlank() } ?: continue
            val year = mediaObj.optInt("year", 2024).takeIf { it > 1900 } ?: 2024
            val simklId = mediaObj.optJSONObject("ids")?.optInt("simkl", 0) ?: 0
            val tmdbId = mediaObj.optJSONObject("ids")?.optInt("tmdb", 0) ?: 0
            val id = if (tmdbId > 0) "${type.name.lowercase(Locale.US)}_$tmdbId" else "simkl_${simklId}_${i}"
            val watched = entry.optInt("watched_episodes_count", 0).coerceAtLeast(0)
            val total = entry.optInt("total_episodes_count", 0).coerceAtLeast(watched)
            val status = mapSimklStatus(entry.optString("status"))
            val rating = entry.optInt("user_rating", 0).takeIf { it in 1..10 }
            out.add(
                buildSyncedItem(
                    id = id,
                    title = title,
                    mediaType = type,
                    year = year,
                    status = status,
                    rating = rating,
                    communityScore = 8.0,
                    totalEpisodes = if (type == MediaType.MOVIE) 0 else total,
                    watchedEpisodes = if (type == MediaType.MOVIE) 0 else watched,
                    provider = if (tmdbId > 0) "tmdb" else "simkl",
                    posterUrl = null,
                    notes = "Synced from SIMKL",
                )
            )
        }
    }

    private fun syncTmdb(token: String, existingAccountId: String?): SyncResult {
        var accountId = existingAccountId?.takeIf { it.isNotBlank() }
        if (accountId == null) {
            val acctReq = Request.Builder()
                .url("https://api.themoviedb.org/3/account")
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(acctReq).execute().use { res ->
                if (!res.isSuccessful) {
                    return SyncResult(
                        success = false,
                        provider = TrackerProvider.TMDB,
                        message = "TMDB auth failed (HTTP ${res.code}). Check your read access token.",
                    )
                }
                val json = JSONObject(res.body?.string().orEmpty())
                accountId = json.optInt("id", 0).takeIf { it > 0 }?.toString()
                val username = json.optString("username").takeIf { it.isNotBlank() }
                if (accountId != null) {
                    store.saveConnection(TrackerProvider.TMDB, accountId = accountId, username = username)
                }
            }
        }
        val resolvedId = accountId
            ?: return SyncResult(false, TrackerProvider.TMDB, message = "Could not load TMDB account ID.")

        val pulled = mutableListOf<MediaItem>()
        listOf("movies" to MediaType.MOVIE, "tv" to MediaType.TV).forEach { (bucket, mediaType) ->
            val req = Request.Builder()
                .url("https://api.themoviedb.org/3/account/$resolvedId/watchlist/$bucket?page=1")
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use
                val results = JSONObject(res.body?.string().orEmpty()).optJSONArray("results") ?: return@use
                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    val tmdbId = obj.optInt("id", 0).takeIf { it > 0 } ?: continue
                    val title = obj.optString("title").ifBlank { obj.optString("name") }.takeIf { it.isNotBlank() } ?: continue
                    val date = obj.optString("release_date").ifBlank { obj.optString("first_air_date") }
                    val year = date.take(4).toIntOrNull() ?: 2024
                    val vote = obj.optDouble("vote_average", 8.0).takeIf { !it.isNaN() && it > 0 } ?: 8.0
                    val posterPath = obj.optString("poster_path").takeIf { it.isNotBlank() }
                    pulled.add(
                        buildSyncedItem(
                            id = "${mediaType.name.lowercase(Locale.US)}_$tmdbId",
                            title = title,
                            mediaType = mediaType,
                            year = year,
                            status = WatchStatus.PLAN_TO_WATCH,
                            rating = null,
                            communityScore = vote,
                            totalEpisodes = if (mediaType == MediaType.MOVIE) 0 else 10,
                            watchedEpisodes = 0,
                            provider = "tmdb",
                            posterUrl = posterPath?.let { "https://image.tmdb.org/t/p/w342$it" },
                            notes = "Synced from TMDB Watchlist",
                        )
                    )
                }
            }
        }
        return SyncResult(
            success = true,
            provider = TrackerProvider.TMDB,
            pulledItems = pulled,
            message = "Synced ${pulled.size} watchlist titles from TMDB.",
        )
    }

    private fun buildSyncedItem(
        id: String,
        title: String,
        mediaType: MediaType,
        year: Int,
        status: WatchStatus,
        rating: Int?,
        communityScore: Double,
        totalEpisodes: Int,
        watchedEpisodes: Int,
        provider: String,
        posterUrl: String?,
        notes: String,
    ): MediaItem {
        val safeTotal = if (mediaType == MediaType.MOVIE) 0 else totalEpisodes.coerceAtLeast(watchedEpisodes)
        val seasons = if (mediaType == MediaType.MOVIE || safeTotal <= 0) {
            emptyList()
        } else {
            val capped = safeTotal.coerceAtMost(60)
            listOf(
                Season(
                    seasonNumber = 1,
                    episodes = (1..capped).map { ep ->
                        Episode(
                            id = "${id}_s1e$ep",
                            seasonNumber = 1,
                            episodeNumber = ep,
                            title = "Episode $ep",
                            runtimeMinutes = if (mediaType == MediaType.ANIME) 24 else 45,
                            synopsis = "Synced from ${provider.uppercase(Locale.US)}",
                            watched = ep <= watchedEpisodes,
                        )
                    }
                )
            )
        }
        return MediaItem(
            id = id,
            title = title,
            mediaType = mediaType,
            releaseYear = year,
            creator = provider.uppercase(Locale.US),
            genres = listOf(mediaType.name.lowercase(Locale.US).replaceFirstChar { it.uppercase() }),
            synopsis = "Synced into Loopa from your connected ${provider.uppercase(Locale.US)} account.",
            runtimeMinutes = if (mediaType == MediaType.MOVIE) 115 else if (mediaType == MediaType.ANIME) 24 else 45,
            communityScore = communityScore,
            userRating = rating,
            watchStatus = status,
            seasons = seasons,
            personalNotes = notes,
            artworkKey = when (mediaType) {
                MediaType.ANIME -> ArtworkKey.POSTER_ANIME
                MediaType.TV -> ArtworkKey.POSTER_THRILLER
                MediaType.MOVIE -> ArtworkKey.POSTER_ODYSSEY
            },
            remotePosterUrl = posterUrl,
            provider = provider,
        )
    }

    private fun mapAniListStatus(raw: String): WatchStatus = when (raw.uppercase(Locale.US)) {
        "CURRENT", "REPEATING" -> WatchStatus.WATCHING
        "COMPLETED" -> WatchStatus.COMPLETED
        "PAUSED" -> WatchStatus.ON_HOLD
        "DROPPED" -> WatchStatus.DROPPED
        "PLANNING" -> WatchStatus.PLAN_TO_WATCH
        else -> WatchStatus.PLAN_TO_WATCH
    }

    private fun mapMalStatus(raw: String): WatchStatus = when (raw.lowercase(Locale.US)) {
        "watching" -> WatchStatus.WATCHING
        "completed" -> WatchStatus.COMPLETED
        "on_hold" -> WatchStatus.ON_HOLD
        "dropped" -> WatchStatus.DROPPED
        "plan_to_watch" -> WatchStatus.PLAN_TO_WATCH
        else -> WatchStatus.PLAN_TO_WATCH
    }

    private fun mapKitsuStatus(raw: String): WatchStatus = when (raw.lowercase(Locale.US)) {
        "current" -> WatchStatus.WATCHING
        "completed" -> WatchStatus.COMPLETED
        "on_hold" -> WatchStatus.ON_HOLD
        "dropped" -> WatchStatus.DROPPED
        "planned" -> WatchStatus.PLAN_TO_WATCH
        else -> WatchStatus.PLAN_TO_WATCH
    }

    private fun mapSimklStatus(raw: String): WatchStatus = when (raw.lowercase(Locale.US)) {
        "watching" -> WatchStatus.WATCHING
        "completed" -> WatchStatus.COMPLETED
        "hold" -> WatchStatus.ON_HOLD
        "dropped" -> WatchStatus.DROPPED
        "plantowatch" -> WatchStatus.PLAN_TO_WATCH
        else -> WatchStatus.PLAN_TO_WATCH
    }

    companion object {
        const val OAUTH_SCHEME = "app"
        const val OAUTH_HOST = "loopa.sync"
        const val OAUTH_PATH = "/callback"
        const val OAUTH_REDIRECT_URI = "app://loopa.sync/callback"

        const val TRAKT_API_LIMITS_NOTE =
            "Trakt introduced stricter free-tier API limits and a Developer Premium tier in 2025–2026. " +
                "Loopa keeps full Trakt JSON file import free and offline-ready instead of requiring paid OAuth access."

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val BASE64_URL_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

        /**
         * Pure-JVM RFC 7636 PKCE pair generator safe on Android API 24+.
         */
        fun generatePkcePair(provider: TrackerProvider? = null): PkcePair {
            val random = SecureRandom()
            val verifierBytes = ByteArray(48)
            random.nextBytes(verifierBytes)
            val codeVerifier = base64UrlEncode(verifierBytes)
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(codeVerifier.toByteArray(StandardCharsets.US_ASCII))
            val codeChallenge = base64UrlEncode(digest)
            val nonceBytes = ByteArray(12)
            random.nextBytes(nonceBytes)
            val prefix = provider?.id?.let { "${it}_" }.orEmpty()
            val state = "$prefix${base64UrlEncode(nonceBytes)}"
            return PkcePair(
                codeVerifier = codeVerifier,
                codeChallenge = codeChallenge,
                state = state,
            )
        }

        /**
         * Pure-JVM OAuth authorize URL builder.
         * - AniList: implicit token flow (`response_type=token`)
         * - MAL: v2 OAuth2 PKCE (`code_challenge_method=plain` as required by MAL)
         * - Kitsu / SIMKL: authorization code flow
         */
        fun buildAuthorizeUrl(
            provider: TrackerProvider,
            clientId: String,
            redirectUri: String = OAUTH_REDIRECT_URI,
            pkce: PkcePair? = null,
        ): String? {
            val cleanClientId = clientId.trim()
            if (cleanClientId.isEmpty()) return null
            val encodedClient = urlEncode(cleanClientId)
            val encodedRedirect = urlEncode(redirectUri)
            val stateParam = pkce?.state?.takeIf { it.isNotBlank() }?.let { "&state=${urlEncode(it)}" }.orEmpty()
            return when (provider) {
                TrackerProvider.ANILIST ->
                    "https://anilist.co/api/v2/oauth/authorize?client_id=$encodedClient&response_type=token$stateParam"
                TrackerProvider.MAL -> {
                    val activePkce = pkce ?: generatePkcePair(TrackerProvider.MAL)
                    // MAL v2 OAuth2 accepts code_challenge_method=plain with verifier as challenge
                    "https://myanimelist.net/v1/oauth2/authorize?response_type=code" +
                        "&client_id=$encodedClient" +
                        "&redirect_uri=$encodedRedirect" +
                        "&code_challenge=${urlEncode(activePkce.codeVerifier)}" +
                        "&code_challenge_method=plain" +
                        "&state=${urlEncode(activePkce.state)}"
                }
                TrackerProvider.KITSU ->
                    "https://kitsu.io/api/oauth/authorize?client_id=$encodedClient&redirect_uri=$encodedRedirect&response_type=code$stateParam"
                TrackerProvider.SIMKL ->
                    "https://simkl.com/oauth/authorize?response_type=code&client_id=$encodedClient&redirect_uri=$encodedRedirect$stateParam"
                TrackerProvider.TMDB,
                TrackerProvider.MEDIA_SERVER_WEBHOOK -> null
            }
        }

        /**
         * Parses `app://loopa.sync/callback?provider=...&code=...` and implicit fragment callbacks
         * (`#access_token=...&expires_in=...`). Returns null for unrelated URIs like Supabase Auth.
         */
        fun parseOAuthCallback(uriString: String): OAuthCallbackResult? {
            val uri = runCatching { URI(uriString.trim()) }.getOrNull() ?: return null
            if (!OAUTH_SCHEME.equals(uri.scheme, ignoreCase = true) ||
                !OAUTH_HOST.equals(uri.host, ignoreCase = true)
            ) {
                return null
            }
            val path = uri.rawPath.orEmpty()
            if (path.isNotEmpty() && !path.startsWith(OAUTH_PATH)) {
                return null
            }

            val params = linkedMapOf<String, String>()
            parseQueryParams(uri.rawQuery, params)
            parseQueryParams(uri.rawFragment, params)

            val state = params["state"]?.takeIf { it.isNotBlank() }
            val explicitProvider = TrackerProvider.fromId(params["provider"])
            val inferredProvider = explicitProvider
                ?: state?.substringBefore('_')?.let { TrackerProvider.fromId(it) }
                ?: if (params.containsKey("access_token")) TrackerProvider.ANILIST else null
                ?: return null

            return OAuthCallbackResult(
                provider = inferredProvider,
                code = params["code"]?.takeIf { it.isNotBlank() },
                accessToken = params["access_token"]?.takeIf { it.isNotBlank() },
                state = state,
                error = params["error_description"] ?: params["error"],
                expiresInSeconds = params["expires_in"]?.toLongOrNull(),
            )
        }

        /**
         * Builds scrobble webhook URLs for Jellyfin, Kodi, Plex, and Stremio.
         */
        fun buildWebhookEndpoints(proxyBaseUrl: String, webhookKey: String): WebhookEndpoints {
            val normalizedBase = proxyBaseUrl.trim().trimEnd('/') + "/"
            val encodedKey = urlEncode(webhookKey.trim())
            val generic = "${normalizedBase}api/webhook/scrobble?key=$encodedKey"
            return WebhookEndpoints(
                baseUrl = normalizedBase,
                genericUrl = generic,
                jellyfinUrl = "$generic&source=jellyfin",
                kodiUrl = "$generic&source=kodi",
                plexUrl = "$generic&source=plex",
                stremioUrl = "$generic&source=stremio",
                webhookKey = webhookKey.trim(),
            )
        }

        private fun parseQueryParams(raw: String?, out: MutableMap<String, String>) {
            if (raw.isNullOrBlank()) return
            raw.split('&').forEach { pair ->
                if (pair.isBlank()) return@forEach
                val idx = pair.indexOf('=')
                if (idx <= 0) return@forEach
                val key = urlDecode(pair.substring(0, idx)).lowercase(Locale.US)
                val value = urlDecode(pair.substring(idx + 1))
                out[key] = value
            }
        }

        private fun urlEncode(value: String): String =
            URLEncoder.encode(value, StandardCharsets.UTF_8.name())

        private fun urlDecode(value: String): String =
            runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)

        internal fun base64UrlEncode(bytes: ByteArray): String {
            val out = StringBuilder((bytes.size * 4 + 2) / 3)
            var i = 0
            while (i < bytes.size) {
                val b0 = bytes[i].toInt() and 0xFF
                val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
                val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
                val triple = (b0 shl 16) or (b1 shl 8) or b2
                out.append(BASE64_URL_ALPHABET[(triple ushr 18) and 0x3F])
                out.append(BASE64_URL_ALPHABET[(triple ushr 12) and 0x3F])
                if (i + 1 < bytes.size) out.append(BASE64_URL_ALPHABET[(triple ushr 6) and 0x3F])
                if (i + 2 < bytes.size) out.append(BASE64_URL_ALPHABET[triple and 0x3F])
                i += 3
            }
            return out.toString()
        }
    }
}
