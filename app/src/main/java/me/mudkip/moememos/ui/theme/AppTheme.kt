package me.mudkip.moememos.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import me.mudkip.moememos.R

enum class ThemeChoice(@StringRes val title: Int, internal val nightMode: Int) {
    // For a single app, AUTO means following the system.
    SYSTEM(R.string.app_theme_system, UiModeManager.MODE_NIGHT_AUTO),
    LIGHT(R.string.app_theme_light, UiModeManager.MODE_NIGHT_NO),
    DARK(R.string.app_theme_dark, UiModeManager.MODE_NIGHT_YES),
    BLACK(R.string.app_theme_black, UiModeManager.MODE_NIGHT_YES),
}

/**
 * The theme picked in the settings. Android keeps and applies the light or dark part, so the
 * starting window and every `isSystemInDarkTheme()` follow it without changes elsewhere.
 */
object AppTheme {
    private const val KEY = "theme"
    private var loaded by mutableStateOf<ThemeChoice?>(null)

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences("app_theme", Context.MODE_PRIVATE)

    /** Read synchronously, so that the first frame already has the right colors. */
    fun current(context: Context): ThemeChoice = loaded ?: preferences(context).getString(KEY, null)
        .let { name -> ThemeChoice.entries.firstOrNull { it.name == name } ?: ThemeChoice.SYSTEM }

    @RequiresApi(Build.VERSION_CODES.S)
    fun select(context: Context, choice: ThemeChoice) {
        preferences(context).edit { putString(KEY, choice.name) }
        loaded = choice
        context.getSystemService(UiModeManager::class.java).setApplicationNightMode(choice.nightMode)
    }
}

@Composable
internal fun ColorScheme.withAppTheme(darkTheme: Boolean): ColorScheme =
    if (darkTheme && AppTheme.current(LocalContext.current) == ThemeChoice.BLACK) withBlackBackground() else this

/** Black pages; cards, menus and dialogs stay slightly lighter to be told apart. */
internal fun ColorScheme.withBlackBackground(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0E0E0E),
    surfaceContainer = Color(0xFF151515),
    surfaceContainerHigh = Color(0xFF1D1D1D),
    surfaceContainerHighest = Color(0xFF252525),
)
