package me.mudkip.moememos.util

import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.getTextInNode

/**
 * Underline and text color, which Markdown lacks, as inline HTML: `<ins>` and `<span color="red">`.
 * The Memos web app shows `<ins>` too. It allows no color on text, so there, as in other apps, only
 * the text itself is shown.
 */
enum class MemoTextColor { RED, ORANGE, GREEN, BLUE }

data class MemoTextStyle(val underline: Boolean = false, val color: MemoTextColor? = null) {
    val openTags: String
        get() = color?.let { "<span color=\"${it.name.lowercase()}\">" }.orEmpty() + if (underline) "<ins>" else ""
    val closeTags: String
        get() = (if (underline) "</ins>" else "") + if (color != null) "</span>" else ""

    operator fun plus(other: MemoTextStyle) =
        MemoTextStyle(underline || other.underline, color ?: other.color)
}

private const val COLORS = "red|orange|green|blue"
private const val OPEN = """<ins>|<span color="(?:$COLORS)">"""
private const val CLOSE = "</ins>|</span>"
private val openTag = Regex(OPEN)
private val anyTag = Regex("$OPEN|$CLOSE")
private val openTagAtEnd = Regex("(?:$OPEN)$")
private val closeTagAtEnd = Regex("(?:$CLOSE)$")
private val closeTagAtStart = Regex("^(?:$CLOSE)")

private fun closeTagFor(open: String) = if (open == "<ins>") "</ins>" else "</span>"

private fun styleOf(open: String) =
    if (open == "<ins>") MemoTextStyle(underline = true)
    else MemoTextStyle(color = MemoTextColor.valueOf(open.substringAfter('"').substringBefore('"').uppercase()))

fun removeTextStyleTags(text: String): String = anyTag.replace(text, "")

fun isTextStyleTag(content: String, node: ASTNode): Boolean =
    node.type == MarkdownTokenTypes.HTML_TAG && anyTag.matches(node.getTextInNode(content))

/** For a style tag with its partner in the same element: the style it starts, or null if it ends one. */
class TextStyleTag(val starts: MemoTextStyle?)

/** Null if [node] is not a style tag or has no partner, so starts and ends always come in pairs. */
fun findTextStyleTag(content: String, node: ASTNode): TextStyleTag? {
    if (!isTextStyleTag(content, node)) return null
    val open = ArrayDeque<Pair<ASTNode, String>>()
    for (sibling in node.parent?.children.orEmpty()) {
        if (!isTextStyleTag(content, sibling)) continue
        val tag = sibling.getTextInNode(content).toString()
        if (openTag.matches(tag)) {
            open.addLast(sibling to tag)
        } else if (open.lastOrNull()?.let { closeTagFor(it.second) } == tag) {
            val (start, startTag) = open.removeLast()
            if (start === node) return TextStyleTag(styleOf(startTag))
            if (sibling === node) return TextStyleTag(null)
        }
    }
    return null
}

/** Text between [start] and [end], and the styles whose tags directly enclose it. */
internal class StyledRange(val start: Int, val end: Int, val outerStart: Int, val outerEnd: Int, val style: MemoTextStyle)

internal fun findStyledRange(text: String, selectionStart: Int, selectionEnd: Int): StyledRange {
    // Leave out tags selected along with the text, unless they belong to separate parts of it.
    var start = selectionStart
    var end = selectionEnd
    while (true) start += openTag.matchAt(text.substring(start, end), 0)?.value?.length ?: break
    while (true) end -= closeTagAtEnd.find(text.substring(start, end))?.value?.length ?: break
    if (anyTag.containsMatchIn(text.substring(start, end))) {
        start = selectionStart
        end = selectionEnd
    }
    var style = MemoTextStyle()
    var outerStart = start
    var outerEnd = end
    while (true) {
        val open = openTagAtEnd.find(text.substring(0, outerStart))?.value ?: break
        val close = closeTagAtStart.find(text.substring(outerEnd))?.value ?: break
        if (close != closeTagFor(open)) break
        style += styleOf(open)
        outerStart -= open.length
        outerEnd += close.length
    }
    return StyledRange(start, end, outerStart, outerEnd, style)
}
