package me.mudkip.moememos.data.model

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

const val DEFAULT_VIEWER_FONT_PERCENT = 100
const val MIN_VIEWER_FONT_PERCENT = 70
const val MAX_VIEWER_FONT_PERCENT = 250
const val VIEWER_FONT_PERCENT_STEP = 10

/**
 * Display options of this fork. They have a store of their own, apart from [Settings], so that new
 * upstream settings merge without conflicts.
 */
data class DisplaySettings(
    val compactMemoList: Boolean = false,
    val viewerFontPercent: Int = DEFAULT_VIEWER_FONT_PERCENT,
) {
    fun withViewerFontPercent(percent: Int): DisplaySettings =
        copy(viewerFontPercent = percent.coerceIn(MIN_VIEWER_FONT_PERCENT, MAX_VIEWER_FONT_PERCENT))
}

private val Context.displaySettingsStore by preferencesDataStore("display_settings")
private val compactMemoListKey = booleanPreferencesKey("compact_memo_list")
private val viewerFontPercentKey = intPreferencesKey("viewer_font_percent")

private fun Preferences.toDisplaySettings() = DisplaySettings(
    compactMemoList = this[compactMemoListKey] ?: false,
).withViewerFontPercent(this[viewerFontPercentKey] ?: DEFAULT_VIEWER_FONT_PERCENT)

val Context.displaySettings: Flow<DisplaySettings>
    get() = displaySettingsStore.data.map { it.toDisplaySettings() }

suspend fun Context.updateDisplaySettings(transform: (DisplaySettings) -> DisplaySettings) {
    displaySettingsStore.edit { preferences ->
        val updated = transform(preferences.toDisplaySettings())
        preferences[compactMemoListKey] = updated.compactMemoList
        preferences[viewerFontPercentKey] = updated.viewerFontPercent
    }
}
