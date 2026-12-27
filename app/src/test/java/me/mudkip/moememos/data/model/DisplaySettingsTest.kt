package me.mudkip.moememos.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplaySettingsTest {
    @Test
    fun fontPercentStaysInRange() {
        assertEquals(110, DisplaySettings().withViewerFontPercent(110).viewerFontPercent)
        assertEquals(MIN_VIEWER_FONT_PERCENT, DisplaySettings().withViewerFontPercent(10).viewerFontPercent)
        assertEquals(MAX_VIEWER_FONT_PERCENT, DisplaySettings().withViewerFontPercent(999).viewerFontPercent)
    }
}
