package me.mudkip.moememos.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import me.mudkip.moememos.data.local.entity.MemoEntity
import me.mudkip.moememos.data.model.MemoEditGesture
import me.mudkip.moememos.ui.util.rememberDisplaySettings

/** A [MemosCard] or a [MemoListRow], whichever was chosen with [MemoListLayoutButton]. */
@Composable
fun MemoListItem(
    memo: MemoEntity,
    onClick: (MemoEntity) -> Unit,
    editGesture: MemoEditGesture = MemoEditGesture.NONE,
    previewMode: Boolean = false,
    showSyncStatus: Boolean = false,
    onTagClick: ((String) -> Unit)? = null
) {
    val settings by rememberDisplaySettings()
    if (settings.compactMemoList) {
        MemoListRow(memo, onClick, editGesture, showSyncStatus)
    } else {
        MemosCard(memo, onClick, editGesture, previewMode, showSyncStatus, onTagClick)
    }
}
