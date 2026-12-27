package me.mudkip.moememos.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.DEFAULT_VIEWER_FONT_PERCENT
import me.mudkip.moememos.data.model.MAX_VIEWER_FONT_PERCENT
import me.mudkip.moememos.data.model.MIN_VIEWER_FONT_PERCENT
import me.mudkip.moememos.data.model.VIEWER_FONT_PERCENT_STEP
import me.mudkip.moememos.data.model.updateDisplaySettings
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.util.rememberDisplaySettings

/** Top bar action to change the memo viewer's text size. Tapping the percentage resets it. */
@Composable
fun ViewerFontSizeButton() {
    val settings by rememberDisplaySettings()
    val percent = settings.viewerFontPercent
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }

    fun update(transform: (Int) -> Int) {
        scope.launch {
            context.updateDisplaySettings { it.withViewerFontPercent(transform(it.viewerFontPercent)) }
        }
    }

    Box {
        ActionIconButton(label = R.string.viewer_font_size.string, onClick = { expanded = true }) {
            Icon(Icons.Outlined.FormatSize, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActionIconButton(
                    label = R.string.viewer_font_smaller.string,
                    enabled = percent > MIN_VIEWER_FONT_PERCENT,
                    onClick = { update { it - VIEWER_FONT_PERCENT_STEP } }
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = null)
                }
                TextButton(onClick = { update { DEFAULT_VIEWER_FONT_PERCENT } }) {
                    Text("$percent%")
                }
                ActionIconButton(
                    label = R.string.viewer_font_larger.string,
                    enabled = percent < MAX_VIEWER_FONT_PERCENT,
                    onClick = { update { it + VIEWER_FONT_PERCENT_STEP } }
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                }
            }
        }
    }
}
