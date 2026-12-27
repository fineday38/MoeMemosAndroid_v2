package me.mudkip.moememos.ui.page.memoinput

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import me.mudkip.moememos.util.MemoTextColor
import org.junit.Assert.assertEquals
import org.junit.Test

class TextStyleButtonsTest {
    /** `[` and `]` mark the selection, `|` the cursor. */
    private fun field(marked: String): TextFieldValue {
        val cursor = marked.indexOf('|')
        if (cursor >= 0) return TextFieldValue(marked.replace("|", ""), TextRange(cursor))
        return TextFieldValue(
            marked.replace("«", "").replace("»", ""),
            TextRange(marked.indexOf('«'), marked.indexOf('»') - 1)
        )
    }

    private fun TextFieldValue.marked(): String =
        if (selection.collapsed) text.replaceRange(selection.min, selection.min, "|")
        else text.substring(0, selection.min) + "«" + text.substring(selection.min, selection.max) + "»" +
            text.substring(selection.max)

    private fun underline(marked: String) = toggleUnderline(field(marked)).marked()
    private fun color(marked: String, color: MemoTextColor?) = setTextColor(field(marked), color).marked()

    @Test
    fun underlineTogglesAndKeepsTheSelection() {
        assertEquals("a <ins>«b»</ins> c", underline("a «b» c"))
        assertEquals("a «b» c", underline("a <ins>«b»</ins> c"))
        assertEquals("a «b» c", underline("a «<ins>b</ins>» c"))
    }

    @Test
    fun cursorStartsAndCancelsAnEmptyStyle() {
        assertEquals("a <ins>|</ins>", underline("a |"))
        assertEquals("a |", underline("a <ins>|</ins>"))
        assertEquals("a |", color("a |", null))
    }

    @Test
    fun colorIsReplacedRemovedAndCombined() {
        val red = "<span color=\"red\">«x»</span>"
        assertEquals(red, color("«x»", MemoTextColor.RED))
        assertEquals("<span color=\"blue\">«x»</span>", color(red, MemoTextColor.BLUE))
        assertEquals("«x»", color(red, null))
        assertEquals("<span color=\"red\"><ins>«x»</ins></span>", underline(red))
        assertEquals("<ins>«x»</ins>", color("<span color=\"red\"><ins>«x»</ins></span>", null))
    }

    @Test
    fun eachLineIsStyledAfterItsMarker() {
        assertEquals(
            "- [ ] <ins>«one</ins>\n\n## <ins>two</ins>\n1. <ins>three»</ins>",
            underline("«- [ ] one\n\n## two\n1. three»")
        )
        assertEquals("- «one\n- two»", underline("- <ins>«one</ins>\n- <ins>two»</ins>"))
    }

    @Test
    fun separateStyledPartsAreNotTakenForOne() {
        assertEquals("<ins>«<ins>a</ins> b <ins>c</ins>»</ins>", underline("«<ins>a</ins> b <ins>c</ins>»"))
    }

    @Test
    fun spacesAroundTheSelectionStayOutside() {
        assertEquals("a <ins>«b»</ins> c", underline("a« b »c"))
        assertEquals("a«  »c", underline("a«  »c"))
    }
}
