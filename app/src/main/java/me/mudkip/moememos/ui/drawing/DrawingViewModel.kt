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
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.ByteArrayOutputStream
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

    /** Set when editing an image that has no strokes stored in it: it can only be drawn over. */
    var pageImage by mutableStateOf<Bitmap?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var loadFailed by mutableStateOf(false)
        private set
    private var loadStarted = false

    val canSave: Boolean
        get() = !saving && !loading && !loadFailed && document.isModified && document.strokes.isNotEmpty()

    private var penSeen = false

    /** Opens [file] for editing. Later calls, from a recreated activity, keep the current drawing. */
    fun load(file: File) {
        if (loadStarted) return
        loadStarted = true
        loading = true
        viewModelScope.launch {
            val strokes = withContext(Dispatchers.IO) {
                try {
                    file.inputStream().use(::readInkFromPng)
                } catch (e: IOException) {
                    Timber.d(e)
                    null
                }
            }
            if (strokes != null) {
                document.load(strokes)
            } else {
                val context = getApplication<Application>()
                val request = ImageRequest.Builder(context)
                    .data(file)
                    .size(MAX_PAGE_IMAGE_SIDE)
                    .precision(Precision.INEXACT)
                    .allowHardware(false)
                    .build()
                pageImage = ImageLoader(context).execute(request).image?.toBitmap()
                loadFailed = pageImage == null
            }
            loading = false
        }
    }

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
        if (!canSave) return
        val image = pageImage
        saving = true
        viewModelScope.launch {
            try {
                savedUri = withContext(Dispatchers.Default) { writePng(strokes, image) }
            } catch (e: IOException) {
                Timber.e(e)
                saveFailed = true
            } finally {
                saving = false
            }
        }
    }

    private fun writePng(strokes: List<InkStroke>, image: Bitmap?): Uri {
        val context = getApplication<Application>()
        val directory = File(context.cacheDir, "images").apply { mkdirs() }
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
        val file = File(directory, "$DRAWING_FILE_PREFIX$timestamp.png")
        val bitmap = renderInkBitmap(strokes, image)
        val png = ByteArrayOutputStream()
        try {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, png)) throw IOException("PNG encoding failed")
        } finally {
            bitmap.recycle()
        }
        file.outputStream().use { output ->
            if (image == null) {
                writePngWithInk(png.toByteArray(), strokes, output)
            } else {
                // Strokes alone could not bring the image under them back, so this stays a plain picture.
                png.writeTo(output)
            }
        }
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    }

    private fun hasStylusInput(): Boolean = InputDevice.getDeviceIds().any { id ->
        InputDevice.getDevice(id)?.supportsSource(InputDevice.SOURCE_STYLUS) == true
    }

    companion object {
        const val DRAWING_FILE_PREFIX = "drawing_"
        private const val MAX_PAGE_IMAGE_SIDE = 2560
        val PEN_COLORS = listOf(0xFF1A1A1A.toInt(), 0xFF1565C0.toInt(), 0xFFC62828.toInt(), 0xFF2E7D32.toInt())
        val PEN_WIDTHS = listOf(3f, 6f, 12f)
    }
}
