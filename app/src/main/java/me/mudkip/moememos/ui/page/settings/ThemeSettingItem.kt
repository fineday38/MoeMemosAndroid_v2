package me.mudkip.moememos.ui.page.settings

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.mudkip.moememos.R
import me.mudkip.moememos.ui.theme.AppTheme
import me.mudkip.moememos.ui.theme.ThemeChoice

/** Not shown before Android 12, which cannot set light or dark for a single app. */
@Composable
fun ThemeSettingItem(shapes: ListItemShapes) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val context = LocalContext.current
    val current = AppTheme.current(context)
    var showDialog by remember { mutableStateOf(false) }

    SettingItem(
        icon = Icons.Outlined.DarkMode,
        text = stringResource(R.string.app_theme),
        shapes = shapes,
        trailingIcon = {
            Text(stringResource(current.title), style = MaterialTheme.typography.labelMedium)
        },
        onClick = { showDialog = true }
    )

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(R.string.app_theme)) },
            text = {
                Column {
                    ThemeChoice.entries.forEach { choice ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = choice == current,
                                    role = Role.RadioButton,
                                    onClick = {
                                        showDialog = false
                                        AppTheme.select(context, choice)
                                    }
                                )
                                .padding(vertical = 12.dp)
                        ) {
                            RadioButton(selected = choice == current, onClick = null)
                            Text(stringResource(choice.title), Modifier.padding(start = 12.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
