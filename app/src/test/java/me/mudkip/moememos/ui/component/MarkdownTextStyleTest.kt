package me.mudkip.moememos.ui.component

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.mikepenz.markdown.annotator.DefaultAnnotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.model.markdownAnnotator
import me.mudkip.moememos.util.MemoTextColor
import me.mudkip.moememos.util.extractPreviewContent
import me.mudkip.moememos.util.memoListTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class MarkdownTextStyleTest {
    /** Rendered by the app's Markdown library. */
    private fun render(markdown: String): AnnotatedString {
        assumeTrue("The Markdown library needs Java 21", System.getProperty("java.specification.version").orEmpty().toFloat() >= 21)
        return markdown.buildMarkdownAnnotatedString(
            style = TextStyle(),
            annotatorSettings = DefaultAnnotatorSettings(
                linkTextSpanStyle = TextLinkStyles(),
                codeSpanStyle = SpanStyle(),
                highlightSpanStyle = SpanStyle(),
                annotator = markdownAnnotator { content, child -> applyTextStyleTag(content, child, ::lightPageColor) },
            )
        )
    }

    private fun AnnotatedString.textWhere(matches: (SpanStyle) -> Boolean) =
        spanStyles.filter { matches(it.item) }.map { text.substring(it.start, it.end) }

    private fun AnnotatedString.underlined() =
        textWhere { it.textDecoration?.contains(TextDecoration.Underline) == true }

    private fun AnnotatedString.colored(color: MemoTextColor) = textWhere { it.color == lightPageColor(color) }

    @Test
    fun wholeLineIsStyled() {
        val result = render("<ins>밑줄</ins>")
        assertEquals("밑줄", result.text)
        assertEquals(listOf("밑줄"), result.underlined())
        assertEquals(listOf("빨강"), render("<span color=\"red\">빨강</span>").colored(MemoTextColor.RED))
    }

    @Test
    fun onlyTheTaggedPartIsStyled() {
        val result = render("앞 <span color=\"blue\"><ins>가운데</ins></span> 뒤 <ins>끝</ins>")
        assertEquals("앞 가운데 뒤 끝", result.text)
        assertEquals(listOf("가운데"), result.colored(MemoTextColor.BLUE))
        assertEquals(listOf("가운데", "끝"), result.underlined())
    }

    @Test
    fun combinesWithOtherFormats() {
        val inner = render("**굵게 <ins>둘 다</ins>** 보통")
        assertEquals(listOf("둘 다"), inner.underlined())
        assertEquals(listOf("굵게 둘 다"), inner.textWhere { it.fontWeight == FontWeight.Bold })

        val struck = render("~~<ins>줄</ins>~~")
        assertTrue(struck.spanStyles.any {
            it.item.textDecoration?.contains(TextDecoration.Underline) == true &&
                it.item.textDecoration?.contains(TextDecoration.LineThrough) == true
        })
    }

    @Test
    fun unpairedAndUnknownTagsStyleNothing() {
        listOf("<ins>열림만", "닫힘만</ins>", "**<ins>어긋남**</ins>", "<span color=\"pink\">모름</span>").forEach {
            val result = render(it)
            assertTrue(it, result.underlined().isEmpty())
            assertFalse(it, result.text.contains("<"))
        }
    }

    @Test
    fun tagsAreNotShownInTitlesAndDoNotShortenPreviews() {
        assertEquals("앞 가운데", memoListTitle("- 앞 <span color=\"red\"><ins>가운데</ins></span>"))
        val memo = (1..10).joinToString(" ") { "<ins>글 $it</ins>" }
        assertEquals(memo to false, extractPreviewContent(memo))
    }
}
