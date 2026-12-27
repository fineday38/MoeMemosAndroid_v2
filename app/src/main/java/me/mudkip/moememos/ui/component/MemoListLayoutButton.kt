package me.mudkip.moememos.ui.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.updateDisplaySettings
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.util.rememberDisplaySettings

/** Top bar action to switch memo lists between preview cards and one-line rows. */
@Composable
fun MemoListLayoutButton() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by rememberDisplaySettings()
    val compact = settings.compactMemoList

    ActionIconButton(
        label = if (compact) R.string.show_as_cards.string else R.string.show_as_list.string,
        onClick = {
            scope.launch {
                context.updateDisplaySettings { it.copy(compactMemoList = !compact) }
            }
        }
    ) {
        Icon(
            if (compact) Icons.Outlined.ViewAgenda else Icons.AutoMirrored.Outlined.ViewList,
            contentDescription = null
        )
    }
}
