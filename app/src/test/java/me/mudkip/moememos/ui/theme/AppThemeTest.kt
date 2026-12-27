package me.mudkip.moememos.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeTest {
    private val dark = darkColorScheme()
    private val black = dark.withBlackBackground()

    @Test
    fun pagesAreBlackAndContainersStandOut() {
        assertEquals(Color.Black, black.background)
        assertEquals(Color.Black, black.surface)
        val levels = listOf(
            black.surface, black.surfaceContainerLow, black.surfaceContainer,
            black.surfaceContainerHigh, black.surfaceContainerHighest,
        ).map { it.luminance() }
        assertTrue(levels.zipWithNext().all { (lower, higher) -> lower < higher })
    }

    @Test
    fun accentAndTextColorsAreKept() {
        assertEquals(dark.primary, black.primary)
        assertEquals(dark.onSurface, black.onSurface)
    }
}
