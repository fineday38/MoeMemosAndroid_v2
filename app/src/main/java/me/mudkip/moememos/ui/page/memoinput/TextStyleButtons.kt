package me.mudkip.moememos.ui.page.memoinput

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.window.PopupProperties
import me.mudkip.moememos.R
import me.mudkip.moememos.ui.component.ActionIconButton
import me.mudkip.moememos.ui.component.memoTextColors
import me.mudkip.moememos.util.MemoTextColor
import me.mudkip.moememos.util.MemoTextStyle
import me.mudkip.moememos.util.StyledRange
import me.mudkip.moememos.util.findStyledRange

@Composable
internal fun TextStyleButtons(onEdit: ((TextFieldValue) -> TextFieldValue) -> Unit) {
    var showColors by remember { mutableStateOf(false) }
    val colors = memoTextColors()

    ActionIconButton(label = stringResource(R.string.text_underline), onClick = { onEdit(::toggleUnderline) }) {
        Icon(Icons.Outlined.FormatUnderlined, contentDescription = stringResource(R.string.text_underline))
    }
    Box {
        // Not focusable, or the keyboard would close.
        DropdownMenu(
            expanded = showColors,
            onDismissRequest = { showColors = false },
            properties = PopupProperties(focusable = false)
        ) {
            (listOf(null) + MemoTextColor.entries).forEach { color ->
                DropdownMenuItem(
                    text = {
                        Text(stringResource(color.title), color = color?.let(colors) ?: Color.Unspecified)
                    },
                    onClick = {
                        showColors = false
                        onEdit { setTextColor(it, color) }
                    }
                )
            }
        }
        ActionIconButton(label = stringResource(R.string.text_color), onClick = { showColors = !showColors }) {
            Icon(Icons.Outlined.FormatColorText, contentDescription = stringResource(R.string.text_color))
        }
    }
}

private val MemoTextColor?.title: Int
    get() = when (this) {
        null -> R.string.text_color_default
        MemoTextColor.RED -> R.string.text_color_red
        MemoTextColor.ORANGE -> R.string.text_color_orange
        MemoTextColor.GREEN -> R.string.text_color_green
        MemoTextColor.BLUE -> R.string.text_color_blue
    }

internal fun toggleUnderline(text: TextFieldValue): TextFieldValue {
    val ranges = selectedRanges(text)
    val underline = !ranges.all { it.style.underline }
    return restyle(text, ranges) { it.style.copy(underline = underline) }
}

/** A null [color] removes it. */
internal fun setTextColor(text: TextFieldValue, color: MemoTextColor?): TextFieldValue =
    restyle(text, selectedRanges(text)) { it.style.copy(color = color) }

private val linePrefix = Regex("""\s*(?:(?:>|#{1,6}|[-*+](?: \[[ xX]])?|\d{1,9}[.)])\s+)*""")

/** One range per line, without list or heading markers: inline tags do not reach across blocks. */
private fun selectedRanges(value: TextFieldValue): List<StyledRange> {
    val text = value.text
    val selection = value.selection
    if (selection.collapsed) return listOf(findStyledRange(text, selection.min, selection.min))

    val ranges = mutableListOf<StyledRange>()
    var lineStart = text.lastIndexOf('\n', selection.min - 1) + 1
    while (lineStart < selection.max) {
        val lineEnd = text.indexOf('\n', lineStart).let { if (it == -1) text.length else it }
        val prefixLength = linePrefix.matchAt(text.substring(lineStart, lineEnd), 0)?.value?.length ?: 0
        var start = maxOf(selection.min, lineStart + prefixLength)
        var end = minOf(selection.max, lineEnd)
        while (start < end && text[start].isWhitespace()) start++
        while (end > start && text[end - 1].isWhitespace()) end--
        if (start < end) ranges += findStyledRange(text, start, end)
        lineStart = lineEnd + 1
    }
    return ranges
}

/** Leaves the text selected, so that another style can be added to it. */
private fun restyle(
    value: TextFieldValue,
    ranges: List<StyledRange>,
    styleFor: (StyledRange) -> MemoTextStyle,
): TextFieldValue {
    if (ranges.isEmpty()) return value
    val text = value.text
    val result = StringBuilder()
    var copied = 0
    var selectionStart = -1
    var selectionEnd = 0
    for (range in ranges) {
        val style = styleFor(range)
        result.append(text, copied, range.outerStart).append(style.openTags)
        if (selectionStart == -1) selectionStart = result.length
        result.append(text, range.start, range.end)
        selectionEnd = result.length
        result.append(style.closeTags)
        copied = range.outerEnd
    }
    result.append(text, copied, text.length)
    return value.copy(result.toString(), TextRange(selectionStart, selectionEnd))
}
