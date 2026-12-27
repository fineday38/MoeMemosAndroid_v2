package me.mudkip.moememos.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import me.mudkip.moememos.data.model.MemoRepresentable
import me.mudkip.moememos.ui.util.ScaledText
import me.mudkip.moememos.ui.util.rememberDisplaySettings

/** [MemoContent] at the text size chosen with [ViewerFontSizeButton]. */
@Composable
fun ViewerMemoContent(
    memo: MemoRepresentable,
    checkboxChange: (checked: Boolean, startOffset: Int, endOffset: Int) -> Unit,
    selectable: Boolean = false,
) {
    val settings by rememberDisplaySettings()
    ScaledText(settings.viewerFontPercent) {
        MemoContent(memo = memo, checkboxChange = checkboxChange, selectable = selectable)
    }
}
