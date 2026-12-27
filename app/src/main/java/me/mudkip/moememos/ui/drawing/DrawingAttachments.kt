package me.mudkip.moememos.ui.drawing

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.skydoves.sandwich.suspendOnSuccess
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.ResourceEntity
import me.mudkip.moememos.ext.suspendOnErrorMessage
import me.mudkip.moememos.ui.component.ActionIconButton
import me.mudkip.moememos.ui.component.resolveAttachmentFile
import me.mudkip.moememos.viewmodel.LocalMemos
import me.mudkip.moememos.viewmodel.LocalUserState
import me.mudkip.moememos.viewmodel.MemoInputViewModel
import timber.log.Timber
import java.io.IOException

/** Opens the drawing page from the memo editor: blank for null, or to edit an attached image. */
typealias OpenDrawing = (ResourceEntity?) -> Unit

/**
 * Attaches what is drawn to the memo in the editor. An edited image is replaced by the new one.
 * [memoIdentifier] and [isEditorReady] are read when a drawing comes back.
 */
@Composable
fun rememberOpenDrawing(
    viewModel: MemoInputViewModel,
    snackbarState: SnackbarHostState,
    isEditorReady: () -> Boolean,
    memoIdentifier: () -> String?,
): OpenDrawing {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val memosViewModel = LocalMemos.current
    val userStateViewModel = LocalUserState.current
    val loadFailedMessage = stringResource(R.string.drawing_load_failed)
    // Saveable: folding the phone while drawing recreates the editor.
    var replacedIdentifier by rememberSaveable { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(DrawMemo()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val replaced = replacedIdentifier
        scope.launch {
            // A recreated editor resets its attachments while it loads.
            snapshotFlow(isEditorReady).first { it }
            viewModel.upload(uri, memoIdentifier()).suspendOnSuccess {
                // Only now that the new image is attached
                replaced?.let { viewModel.deleteResource(it) }
            }.suspendOnErrorMessage { message ->
                snackbarState.showSnackbar(message)
            }
        }
    }

    return open@{ resource ->
        if (resource == null) {
            replacedIdentifier = null
            launcher.launch(null)
            return@open
        }
        scope.launch {
            val file = try {
                resolveAttachmentFile(context, resource, userStateViewModel.okHttpClient) { identifier, uri ->
                    memosViewModel.cacheResourceFile(identifier, uri)
                    memosViewModel.getResourceById(identifier)
                }
            } catch (e: IOException) {
                Timber.d(e)
                null
            }
            if (file == null) {
                snackbarState.showSnackbar(loadFailedMessage)
            } else {
                replacedIdentifier = resource.identifier
                launcher.launch(file)
            }
        }
    }
}

/** Editor toolbar button for a new drawing. */
@Composable
fun DrawButton(openDrawing: OpenDrawing) {
    ActionIconButton(label = stringResource(R.string.drawing), onClick = { openDrawing(null) }) {
        Icon(Icons.Outlined.Draw, contentDescription = null)
    }
}

/** Entry in the menu of an attached image, or nothing if [resource] cannot be drawn on. */
@Composable
fun EditDrawingMenuItem(resource: ResourceEntity, openDrawing: OpenDrawing, onDismissMenu: () -> Unit) {
    // An animation would be flattened, and vector images cannot be decoded.
    if (resource.mimeType == "image/gif" || resource.mimeType == "image/svg+xml") return
    val isDrawing = resource.filename.startsWith(DrawingViewModel.DRAWING_FILE_PREFIX)
    DropdownMenuItem(
        text = { Text(stringResource(if (isDrawing) R.string.drawing_edit else R.string.drawing_on_image)) },
        onClick = {
            onDismissMenu()
            openDrawing(resource)
        },
        leadingIcon = { Icon(Icons.Outlined.Draw, contentDescription = null) }
    )
}
