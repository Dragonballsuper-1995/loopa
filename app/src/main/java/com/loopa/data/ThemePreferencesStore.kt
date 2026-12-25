package com.loopa.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.loopa.model.CustomCollection
import com.loopa.model.ExpressivePalette
import com.loopa.model.ThemeMode
import com.loopa.model.ThemePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

private val Context.loopaPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "loopa_theme_prefs")
private val prefsJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
private val robolectricStores = ConcurrentHashMap<String, DataStore<Preferences>>()

class ThemePreferencesStore(private val context: Context) {

    private val dataStore: DataStore<Preferences> = resolveDataStore(context)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PALETTE = stringPreferencesKey("expressive_palette")
        val DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val DUOTONE_POSTERS = booleanPreferencesKey("duotone_posters")
        val CUSTOM_COLLECTIONS_JSON = stringPreferencesKey("custom_collections_json")
        val LIKED_TITLES = stringSetPreferencesKey("liked_titles")
        val DISLIKED_TITLES = stringSetPreferencesKey("disliked_titles")
    }

    val preferencesFlow: Flow<ThemePreferences> = dataStore.data.map { prefs ->
        ThemePreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            palette = prefs[Keys.PALETTE]?.let { runCatching { ExpressivePalette.valueOf(it) }.getOrNull() }
                ?: ExpressivePalette.ELECTRIC_LAVENDER,
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            duotonePosters = prefs[Keys.DUOTONE_POSTERS] ?: false,
        )
    }

    val customCollectionsFlow: Flow<List<CustomCollection>> = dataStore.data.map { prefs ->
        val raw = prefs[Keys.CUSTOM_COLLECTIONS_JSON]
        if (raw == null) {
            defaultStarterCollections()
        } else {
            runCatching { prefsJson.decodeFromString<List<CustomCollection>>(raw) }
                .getOrDefault(emptyList())
                .map(::normalizeLegacyStarterCollectionName)
        }
    }

    suspend fun getPreferencesSync(): ThemePreferences = preferencesFlow.first()

    suspend fun getCustomCollectionsSync(): List<CustomCollection> = customCollectionsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPalette(palette: ExpressivePalette) {
        dataStore.edit {
            it[Keys.PALETTE] = palette.name
            it[Keys.DYNAMIC_COLOR] = false // Switch directly so user sees chosen expressive palette immediately
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setDuotonePosters(enabled: Boolean) {
        dataStore.edit { it[Keys.DUOTONE_POSTERS] = enabled }
    }

    suspend fun setCustomCollections(collections: List<CustomCollection>) {
        val encoded = prefsJson.encodeToString(collections)
        dataStore.edit { it[Keys.CUSTOM_COLLECTIONS_JSON] = encoded }
    }

    suspend fun resetCustomCollectionsToStarter() {
        dataStore.edit { it.remove(Keys.CUSTOM_COLLECTIONS_JSON) }
    }

    suspend fun getLikedTitles(): Set<String> =
        dataStore.data.first()[Keys.LIKED_TITLES] ?: emptySet()

    suspend fun getDislikedTitles(): Set<String> =
        dataStore.data.first()[Keys.DISLIKED_TITLES] ?: emptySet()

    suspend fun addLikedTitle(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val currentLiked = prefs[Keys.LIKED_TITLES] ?: emptySet()
            val currentDisliked = prefs[Keys.DISLIKED_TITLES] ?: emptySet()
            prefs[Keys.LIKED_TITLES] = currentLiked + clean
            prefs[Keys.DISLIKED_TITLES] = currentDisliked - clean
        }
    }

    suspend fun addDislikedTitle(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val currentLiked = prefs[Keys.LIKED_TITLES] ?: emptySet()
            val currentDisliked = prefs[Keys.DISLIKED_TITLES] ?: emptySet()
            prefs[Keys.DISLIKED_TITLES] = currentDisliked + clean
            prefs[Keys.LIKED_TITLES] = currentLiked - clean
        }
    }

    companion object {
        private fun resolveDataStore(context: Context): DataStore<Preferences> {
            val appCtx = context.applicationContext ?: context
            if (LoopaProductionRepository.isRobolectricEnvironment()) {
                val targetFile = File(appCtx.filesDir, "datastore/loopa_theme_prefs.preferences_pb")
                return robolectricStores.computeIfAbsent(targetFile.absolutePath) {
                    targetFile.parentFile?.mkdirs()
                    PreferenceDataStoreFactory.create(
                        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                        produceFile = { targetFile }
                    )
                }
            }
            return appCtx.loopaPrefsDataStore
        }

        private fun normalizeLegacyStarterCollectionName(collection: CustomCollection): CustomCollection =
            if (collection.id == "col_animes" && collection.name == "Animes") {
                collection.copy(name = "Anime")
            } else {
                collection
            }

        fun defaultStarterCollections(): List<CustomCollection> = listOf(
            CustomCollection(
                id = "col_movies",
                name = "Movies",
                emoji = "clapper",
                accentIndex = 0,
                mediaIds = emptyList(),
                updatedAtMillis = 1_700_000_000_000L,
            ),
            CustomCollection(
                id = "col_series",
                name = "Series",
                emoji = "tv",
                accentIndex = 1,
                mediaIds = emptyList(),
                updatedAtMillis = 1_700_000_000_000L,
            ),
            CustomCollection(
                id = "col_animes",
                name = "Anime",
                emoji = "torii",
                accentIndex = 2,
                mediaIds = emptyList(),
                updatedAtMillis = 1_700_000_000_000L,
            ),
        )
    }
}
