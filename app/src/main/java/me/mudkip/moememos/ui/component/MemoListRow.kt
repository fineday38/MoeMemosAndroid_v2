package me.mudkip.moememos.ui.component

import android.text.format.DateUtils
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.MemoEntity
import me.mudkip.moememos.data.model.MemoEditGesture
import me.mudkip.moememos.ext.navigateToMemoEditor
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.page.common.LocalRootNavBackStack
import me.mudkip.moememos.util.memoListTitle

/** One-line alternative to [MemosCard]: the memo's title and date. */
@Composable
fun MemoListRow(
    memo: MemoEntity,
    onClick: (MemoEntity) -> Unit,
    editGesture: MemoEditGesture = MemoEditGesture.NONE,
    showSyncStatus: Boolean = false,
) {
    val context = LocalContext.current
    val rootBackStack = LocalRootNavBackStack.current
    val edit = { rootBackStack.navigateToMemoEditor(memo.identifier) }
    val title = remember(memo.content) { memoListTitle(memo.content) }
        ?: memo.resources.firstOrNull()?.filename
        ?: R.string.untitled_memo.string

    Column(
        modifier = Modifier.combinedClickable(
            onClick = { if (editGesture == MemoEditGesture.SINGLE) edit() else onClick(memo) },
            onLongClick = if (editGesture == MemoEditGesture.LONG) edit else null,
            onDoubleClick = if (editGesture == MemoEditGesture.DOUBLE) edit else null,
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (memo.pinned) {
                RowIcon(Icons.Outlined.PushPin, R.string.pinned_memo.string, MaterialTheme.colorScheme.primary)
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (memo.resources.isNotEmpty()) {
                RowIcon(Icons.Outlined.AttachFile, R.string.attachment.string, MaterialTheme.colorScheme.outline)
            }
            if (showSyncStatus && memo.needsSync) {
                RowIcon(Icons.Outlined.CloudOff, R.string.memo_sync_pending.string, MaterialTheme.colorScheme.error)
            }
            Text(
                // Time for today, otherwise a short date.
                text = DateUtils.getRelativeTimeSpanString(context, memo.date.toEpochMilli()).toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun RowIcon(icon: ImageVector, description: String, tint: Color) {
    Icon(icon, contentDescription = description, modifier = Modifier.size(18.dp), tint = tint)
}
