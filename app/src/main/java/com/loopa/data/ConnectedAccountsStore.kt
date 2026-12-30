package com.loopa.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.UUID

/**
 * Supported external tracker & media-server webhook integrations.
 */
enum class TrackerProvider(
    val id: String,
    val displayName: String,
    val description: String,
    val supportsOAuth: Boolean,
    val supportsPersonalToken: Boolean,
    val isWebhook: Boolean = false,
) {
    ANILIST(
        id = "anilist",
        displayName = "AniList",
        description = "Two-way anime list sync via GraphQL OAuth or personal access token.",
        supportsOAuth = true,
        supportsPersonalToken = true,
    ),
    MAL(
        id = "mal",
        displayName = "MyAnimeList",
        description = "Two-way anime list sync via v2 OAuth2 PKCE.",
        supportsOAuth = true,
        supportsPersonalToken = true,
    ),
    KITSU(
        id = "kitsu",
        displayName = "Kitsu",
        description = "Anime & drama library sync via OAuth or personal token.",
        supportsOAuth = true,
        supportsPersonalToken = true,
    ),
    SIMKL(
        id = "simkl",
        displayName = "SIMKL",
        description = "Movies, TV, and anime sync via OAuth2.",
        supportsOAuth = true,
        supportsPersonalToken = true,
    ),
    TMDB(
        id = "tmdb",
        displayName = "TMDB Account",
        description = "Watchlist sync via TMDB API read access token.",
        supportsOAuth = false,
        supportsPersonalToken = true,
    ),
    MEDIA_SERVER_WEBHOOK(
        id = "webhook",
        displayName = "Media Server Webhook",
        description = "Scrobble plays from Jellyfin, Kodi, Plex, or Stremio.",
        supportsOAuth = false,
        supportsPersonalToken = false,
        isWebhook = true,
    );

    companion object {
        fun fromId(raw: String?): TrackerProvider? {
            val clean = raw?.trim()?.lowercase() ?: return null
            return entries.firstOrNull {
                it.id == clean ||
                    it.name.lowercase() == clean ||
                    (clean == "myanimelist" && it == MAL) ||
                    (clean == "media_server_webhook" && it == MEDIA_SERVER_WEBHOOK)
            }
        }
    }
}

/**
 * Local connection metadata for a tracker provider.
 * Secrets are redacted in [toString] so tokens are never accidentally logged.
 */
data class ConnectedAccount(
    val provider: TrackerProvider,
    val isConnected: Boolean = false,
    val username: String? = null,
    val accountId: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAtMillis: Long? = null,
    val clientId: String? = null,
    val webhookKey: String? = null,
    val lastSyncedAtMillis: Long? = null,
    val lastSyncSummary: String? = null,
) {
    override fun toString(): String =
        "ConnectedAccount(provider=${provider.id}, isConnected=$isConnected, username=$username, " +
            "accountId=$accountId, hasToken=${!accessToken.isNullOrBlank()}, " +
            "lastSyncedAtMillis=$lastSyncedAtMillis, lastSyncSummary=$lastSyncSummary)"
}

/**
 * Local SharedPreferences-backed store for tracker OAuth metadata, tokens, and PKCE state.
 * Never logs token values and gracefully tolerates empty/unconfigured state.
 */
class ConnectedAccountsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _accountsFlow = MutableStateFlow(loadAllAccounts())
    val accountsFlow: StateFlow<Map<TrackerProvider, ConnectedAccount>> = _accountsFlow.asStateFlow()

    fun getAccount(provider: TrackerProvider): ConnectedAccount? =
        _accountsFlow.value[provider] ?: readAccount(provider)

    fun getAllAccounts(): Map<TrackerProvider, ConnectedAccount> = _accountsFlow.value

    fun saveConnection(
        provider: TrackerProvider,
        accessToken: String? = null,
        refreshToken: String? = null,
        username: String? = null,
        accountId: String? = null,
        expiresAtMillis: Long? = null,
        clientId: String? = null,
        webhookKey: String? = null,
    ) {
        val existing = readAccount(provider)
        val updated = ConnectedAccount(
            provider = provider,
            isConnected = true,
            username = username?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.username,
            accountId = accountId?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.accountId,
            accessToken = accessToken?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.accessToken,
            refreshToken = refreshToken?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.refreshToken,
            expiresAtMillis = expiresAtMillis ?: existing?.expiresAtMillis,
            clientId = clientId?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.clientId,
            webhookKey = webhookKey?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.webhookKey,
            lastSyncedAtMillis = existing?.lastSyncedAtMillis,
            lastSyncSummary = existing?.lastSyncSummary,
        )
        writeAccount(updated)
    }

    fun updateSyncStatus(provider: TrackerProvider, syncedAtMillis: Long, summary: String) {
        val existing = readAccount(provider) ?: ConnectedAccount(provider = provider)
        writeAccount(
            existing.copy(
                lastSyncedAtMillis = syncedAtMillis,
                lastSyncSummary = summary,
            )
        )
    }

    fun disconnect(provider: TrackerProvider) {
        prefs.edit()
            .remove(accountKey(provider))
            .remove(pkceKey(provider))
            .apply()
        refreshFlow()
    }

    fun savePendingPkce(provider: TrackerProvider, codeVerifier: String, state: String) {
        val json = JSONObject().apply {
            put("verifier", codeVerifier)
            put("state", state)
            put("createdAt", System.currentTimeMillis())
        }
        prefs.edit().putString(pkceKey(provider), json.toString()).apply()
    }

    fun consumePendingPkce(provider: TrackerProvider): Pair<String, String>? {
        val key = pkceKey(provider)
        val raw = prefs.getString(key, null) ?: return null
        prefs.edit().remove(key).apply()
        return runCatching {
            val json = JSONObject(raw)
            val verifier = json.optString("verifier").takeIf { it.isNotBlank() } ?: return@runCatching null
            val state = json.optString("state")
            verifier to state
        }.getOrNull()
    }

    fun getOrCreateWebhookKey(): String {
        val existing = prefs.getString(KEY_WEBHOOK_SECRET, null)?.takeIf { it.isNotBlank() }
        if (existing != null) return existing
        val generated = "lp_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        prefs.edit().putString(KEY_WEBHOOK_SECRET, generated).apply()
        return generated
    }

    fun clearAll() {
        prefs.edit().clear().apply()
        refreshFlow()
    }

    private fun loadAllAccounts(): Map<TrackerProvider, ConnectedAccount> =
        buildMap {
            TrackerProvider.entries.forEach { provider ->
                readAccount(provider)?.let { put(provider, it) }
            }
        }

    private fun readAccount(provider: TrackerProvider): ConnectedAccount? {
        val raw = prefs.getString(accountKey(provider), null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            ConnectedAccount(
                provider = provider,
                isConnected = json.optBoolean("isConnected", false),
                username = json.optString("username").takeIf { it.isNotBlank() },
                accountId = json.optString("accountId").takeIf { it.isNotBlank() },
                accessToken = json.optString("accessToken").takeIf { it.isNotBlank() },
                refreshToken = json.optString("refreshToken").takeIf { it.isNotBlank() },
                expiresAtMillis = if (json.has("expiresAtMillis") && !json.isNull("expiresAtMillis")) {
                    json.optLong("expiresAtMillis")
                } else null,
                clientId = json.optString("clientId").takeIf { it.isNotBlank() },
                webhookKey = json.optString("webhookKey").takeIf { it.isNotBlank() },
                lastSyncedAtMillis = if (json.has("lastSyncedAtMillis") && !json.isNull("lastSyncedAtMillis")) {
                    json.optLong("lastSyncedAtMillis")
                } else null,
                lastSyncSummary = json.optString("lastSyncSummary").takeIf { it.isNotBlank() },
            )
        }.getOrNull()
    }

    private fun writeAccount(account: ConnectedAccount) {
        val json = JSONObject().apply {
            put("isConnected", account.isConnected)
            put("username", account.username ?: JSONObject.NULL)
            put("accountId", account.accountId ?: JSONObject.NULL)
            put("accessToken", account.accessToken ?: JSONObject.NULL)
            put("refreshToken", account.refreshToken ?: JSONObject.NULL)
            put("expiresAtMillis", account.expiresAtMillis ?: JSONObject.NULL)
            put("clientId", account.clientId ?: JSONObject.NULL)
            put("webhookKey", account.webhookKey ?: JSONObject.NULL)
            put("lastSyncedAtMillis", account.lastSyncedAtMillis ?: JSONObject.NULL)
            put("lastSyncSummary", account.lastSyncSummary ?: JSONObject.NULL)
        }
        prefs.edit().putString(accountKey(account.provider), json.toString()).apply()
        refreshFlow()
    }

    private fun refreshFlow() {
        _accountsFlow.value = loadAllAccounts()
    }

    private fun accountKey(provider: TrackerProvider): String = "acct_${provider.id}"
    private fun pkceKey(provider: TrackerProvider): String = "pkce_${provider.id}"

    companion object {
        private const val PREFS_NAME = "loopa_connected_accounts"
        private const val KEY_WEBHOOK_SECRET = "webhook_scrobble_key"
    }
}
