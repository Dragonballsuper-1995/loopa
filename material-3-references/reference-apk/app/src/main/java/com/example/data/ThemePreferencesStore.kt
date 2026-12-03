package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ExpressivePalette
import com.example.model.ThemeMode
import com.example.model.ThemePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.loopaPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "loopa_theme_prefs")

class ThemePreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PALETTE = stringPreferencesKey("expressive_palette")
        val DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    }

    val preferencesFlow: Flow<ThemePreferences> = context.loopaPrefsDataStore.data.map { prefs ->
        ThemePreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            palette = prefs[Keys.PALETTE]?.let { runCatching { ExpressivePalette.valueOf(it) }.getOrNull() }
                ?: ExpressivePalette.ELECTRIC_LAVENDER,
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.loopaPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPalette(palette: ExpressivePalette) {
        context.loopaPrefsDataStore.edit {
            it[Keys.PALETTE] = palette.name
            it[Keys.DYNAMIC_COLOR] = false // Switch directly so user sees chosen expressive palette immediately
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.loopaPrefsDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.loopaPrefsDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }
}
