package me.mudkip.moememos.ui.drawing

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import me.mudkip.moememos.R
import me.mudkip.moememos.ui.component.ActionIconButton
import me.mudkip.moememos.ui.page.memoinput.SaveChangesDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawingPage(viewModel: DrawingViewModel, onSaved: (Uri) -> Unit, onClose: () -> Unit) {
    val document = viewModel.document
    val hasStrokes = document.strokes.isNotEmpty()
    val snackbarState = remember { SnackbarHostState() }
    val saveFailedMessage = stringResource(R.string.drawing_save_failed)
    val loadFailedMessage = stringResource(R.string.drawing_load_failed)
    var showExitDialog by rememberSaveable { mutableStateOf(false) }

    fun close() {
        if (viewModel.canSave) showExitDialog = true else onClose()
    }

    LaunchedEffect(viewModel.savedUri) {
        viewModel.savedUri?.let(onSaved)
    }
    LaunchedEffect(viewModel.saveFailed) {
        if (viewModel.saveFailed) {
            snackbarState.showSnackbar(saveFailedMessage)
            viewModel.saveFailed = false
        }
    }
    LaunchedEffect(viewModel.loadFailed) {
        if (viewModel.loadFailed) snackbarState.showSnackbar(loadFailedMessage, duration = SnackbarDuration.Indefinite)
    }
    BackHandler(onBack = ::close)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    ActionIconButton(label = stringResource(R.string.close), onClick = ::close) {
                        Icon(Icons.Filled.Close, contentDescription = null)
                    }
                },
                actions = {
                    ActionIconButton(
                        label = stringResource(R.string.drawing_undo),
                        enabled = document.canUndo,
                        onClick = document::undo
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null)
                    }
                    ActionIconButton(
                        label = stringResource(R.string.drawing_redo),
                        enabled = document.canRedo,
                        onClick = document::redo
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = null)
                    }
                    ActionIconButton(
                        label = stringResource(R.string.drawing_clear),
                        enabled = hasStrokes,
                        onClick = document::clear
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null)
                    }
                    ActionIconButton(
                        label = stringResource(
                            if (viewModel.fingerDraws) R.string.drawing_finger_on else R.string.drawing_finger_off
                        ),
                        onClick = viewModel::toggleFingerDraws
                    ) {
                        Icon(Icons.Outlined.TouchApp, contentDescription = null, tint = activeTint(viewModel.fingerDraws))
                    }
                    ActionIconButton(
                        label = stringResource(R.string.drawing_done),
                        enabled = viewModel.canSave,
                        onClick = viewModel::save
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                    }
                }
            )
        },
        bottomBar = { PenBar(viewModel) },
        snackbarHost = { SnackbarHost(snackbarState) }
    ) { innerPadding ->
        // Nothing to draw on until the image is there.
        if (viewModel.loading || viewModel.loadFailed) return@Scaffold
        AndroidView(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .clipToBounds(),
            factory = { context ->
                InkView(context, document).apply { onPenDetected = viewModel::onPenDetected }
            },
            update = { view ->
                view.penColor = viewModel.penColor
                view.penWidth = viewModel.penWidth
                view.erasing = viewModel.erasing
                view.fingerDraws = viewModel.fingerDraws
                view.pageImage = viewModel.pageImage
                // Read here so that undo, redo and clear redraw the view.
                document.strokes
                view.invalidate()
            }
        )
    }

    if (showExitDialog) {
        SaveChangesDialog(
            onSave = {
                showExitDialog = false
                viewModel.save()
            },
            onDiscard = {
                showExitDialog = false
                onClose()
            },
            onDismiss = { showExitDialog = false }
        )
    }
}

@Composable
private fun activeTint(active: Boolean): Color =
    if (active) MaterialTheme.colorScheme.primary else LocalContentColor.current

@Composable
private fun PenBar(viewModel: DrawingViewModel) {
    val colorLabels = listOf(
        R.string.drawing_black, R.string.drawing_blue, R.string.drawing_red, R.string.drawing_green
    )
    val widthLabels = listOf(R.string.drawing_thin, R.string.drawing_medium, R.string.drawing_thick)

    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DrawingViewModel.PEN_COLORS.forEachIndexed { index, color ->
                PenOption(
                    label = stringResource(colorLabels[index]),
                    selected = !viewModel.erasing && viewModel.penColor == color,
                    dotColor = Color(color),
                    dotSize = 22.dp
                ) {
                    viewModel.penColor = color
                    viewModel.erasing = false
                }
            }
            DrawingViewModel.PEN_WIDTHS.forEachIndexed { index, width ->
                PenOption(
                    label = stringResource(widthLabels[index]),
                    selected = !viewModel.erasing && viewModel.penWidth == width,
                    dotColor = MaterialTheme.colorScheme.onSurface,
                    dotSize = (4 + index * 5).dp
                ) {
                    viewModel.penWidth = width
                    viewModel.erasing = false
                }
            }
            ActionIconButton(
                label = stringResource(R.string.drawing_eraser),
                onClick = { viewModel.erasing = !viewModel.erasing }
            ) {
                Icon(Icons.Outlined.AutoFixNormal, contentDescription = null, tint = activeTint(viewModel.erasing))
            }
        }
    }
}

@Composable
private fun PenOption(label: String, selected: Boolean, dotColor: Color, dotSize: Dp, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
            .then(
                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(dotSize)
                // Keeps the dark ink visible on a dark bar.
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .background(dotColor, CircleShape)
        )
    }
}
