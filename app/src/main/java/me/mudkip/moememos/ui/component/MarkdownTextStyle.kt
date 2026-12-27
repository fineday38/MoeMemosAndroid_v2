package me.mudkip.moememos.ui.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import me.mudkip.moememos.util.MemoTextColor
import me.mudkip.moememos.util.findTextStyleTag
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes

/** Memos store a color's name; the shade depends on whether the page is light or dark. */
@Composable
fun memoTextColors(): (MemoTextColor) -> Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) ::darkPageColor else ::lightPageColor

internal fun lightPageColor(color: MemoTextColor) = when (color) {
    MemoTextColor.RED -> Color(0xFFC62828)
    MemoTextColor.ORANGE -> Color(0xFFB04A00)
    MemoTextColor.GREEN -> Color(0xFF2E7D32)
    MemoTextColor.BLUE -> Color(0xFF1565C0)
}

internal fun darkPageColor(color: MemoTextColor) = when (color) {
    MemoTextColor.RED -> Color(0xFFFF8A80)
    MemoTextColor.ORANGE -> Color(0xFFFFB74D)
    MemoTextColor.GREEN -> Color(0xFF81C784)
    MemoTextColor.BLUE -> Color(0xFF82B1FF)
}

/** Starts or ends the style of an underline or color tag. False if [node] is anything else. */
internal fun AnnotatedString.Builder.applyTextStyleTag(
    content: String,
    node: ASTNode,
    colors: (MemoTextColor) -> Color,
): Boolean {
    val tag = findTextStyleTag(content, node) ?: return false
    val style = tag.starts
    if (style == null) {
        pop()
        return true
    }
    pushStyle(
        SpanStyle(
            color = style.color?.let(colors) ?: Color.Unspecified,
            textDecoration = when {
                !style.underline -> null
                // An inner decoration replaces the outer one, so keep the strikethrough.
                generateSequence(node.parent) { it.parent }.any { it.type == GFMElementTypes.STRIKETHROUGH } ->
                    TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                else -> TextDecoration.Underline
            }
        )
    )
    return true
}
