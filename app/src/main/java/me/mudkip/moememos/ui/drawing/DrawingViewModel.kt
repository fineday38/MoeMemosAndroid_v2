package me.mudkip.moememos.ui.drawing

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.view.InputDevice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Holds the drawing so that it survives rotating or folding the device. */
class DrawingViewModel(application: Application) : AndroidViewModel(application) {
    val document = InkDocument()
    var penColor by mutableIntStateOf(PEN_COLORS.first())
    var penWidth by mutableFloatStateOf(PEN_WIDTHS[1])
    var erasing by mutableStateOf(false)
    var fingerDraws by mutableStateOf(!hasStylusInput())
        private set
    var saving by mutableStateOf(false)
        private set
    var savedUri by mutableStateOf<Uri?>(null)
        private set
    var saveFailed by mutableStateOf(false)
    private var penSeen = false

    fun toggleFingerDraws() {
        fingerDraws = !fingerDraws
    }

    /** From the first pen touch on, the hand resting on the screen should not draw. */
    fun onPenDetected() {
        if (!penSeen) {
            penSeen = true
            fingerDraws = false
        }
    }

    fun save() {
        val strokes = document.strokes
        if (saving || strokes.isEmpty()) return
        saving = true
        viewModelScope.launch {
            try {
                savedUri = withContext(Dispatchers.Default) { writePng(strokes) }
            } catch (e: IOException) {
                Timber.e(e)
                saveFailed = true
            } finally {
                saving = false
            }
        }
    }

    private fun writePng(strokes: List<InkStroke>): Uri {
        val context = getApplication<Application>()
        val directory = File(context.cacheDir, "images").apply { mkdirs() }
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
        val file = File(directory, "drawing_$timestamp.png")
        val bitmap = renderInkBitmap(strokes)
        try {
            file.outputStream().use {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("PNG encoding failed")
            }
        } finally {
            bitmap.recycle()
        }
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    }

    private fun hasStylusInput(): Boolean = InputDevice.getDeviceIds().any { id ->
        InputDevice.getDevice(id)?.supportsSource(InputDevice.SOURCE_STYLUS) == true
    }

    companion object {
        val PEN_COLORS = listOf(0xFF1A1A1A.toInt(), 0xFF1565C0.toInt(), 0xFFC62828.toInt(), 0xFF2E7D32.toInt())
        val PEN_WIDTHS = listOf(3f, 6f, 12f)
    }
}
