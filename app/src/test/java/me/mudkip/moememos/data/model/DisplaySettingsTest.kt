package me.mudkip.moememos.data.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DisplaySettingsTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun oldJsonKeepsCurrentLook() {
        val settings = json.decodeFromString<Settings>("""{"currentUser":"a","appLockEnabled":true}""")
        assertFalse(settings.compactMemoList)
        assertEquals(DEFAULT_VIEWER_FONT_PERCENT, settings.viewerFontPercent)
    }

    @Test
    fun fontPercentStaysInRange() {
        assertEquals(110, Settings().withViewerFontPercent(110).viewerFontPercent)
        assertEquals(MIN_VIEWER_FONT_PERCENT, Settings().withViewerFontPercent(10).viewerFontPercent)
        assertEquals(MAX_VIEWER_FONT_PERCENT, Settings().withViewerFontPercent(999).viewerFontPercent)
    }
}
