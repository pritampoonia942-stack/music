package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.EqPreset
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.auraDataStore: DataStore<Preferences> by preferencesDataStore(name = "auraplay_prefs")

data class StoredEqPrefs(
    val enabled: Boolean = false,
    val preset: EqPreset = EqPreset.FLAT,
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val EQ_BASS = intPreferencesKey("eq_bass")
    }

    val themeMode: Flow<ThemeMode> = context.auraDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.DARK)
    }

    val dynamicColorEnabled: Flow<Boolean> = context.auraDataStore.data.map { prefs ->
        prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: true
    }

    val eqPrefs: Flow<StoredEqPrefs> = context.auraDataStore.data.map { prefs ->
        val enabled = prefs[Keys.EQ_ENABLED] ?: false
        val presetName = prefs[Keys.EQ_PRESET] ?: EqPreset.FLAT.name
        val preset = runCatching { EqPreset.valueOf(presetName) }.getOrDefault(EqPreset.FLAT)
        val rawBands = prefs[Keys.EQ_BANDS]
        val bandLevels = rawBands
            ?.split(",")
            ?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == 5 }
            ?: preset.bandLevelsMb
        val bass = prefs[Keys.EQ_BASS] ?: preset.bassStrength
        StoredEqPrefs(
            enabled = enabled,
            preset = preset,
            bandLevelsMb = bandLevels,
            bassBoostStrength = bass
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.auraDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.auraDataStore.edit { it[Keys.DYNAMIC_COLOR_ENABLED] = enabled }
    }

    suspend fun saveEqPrefs(prefs: StoredEqPrefs) {
        context.auraDataStore.edit { store ->
            store[Keys.EQ_ENABLED] = prefs.enabled
            store[Keys.EQ_PRESET] = prefs.preset.name
            store[Keys.EQ_BANDS] = prefs.bandLevelsMb.joinToString(",")
            store[Keys.EQ_BASS] = prefs.bassBoostStrength
        }
    }
}
