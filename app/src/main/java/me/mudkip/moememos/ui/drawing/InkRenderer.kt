package me.mudkip.moememos.ui.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

private const val EXPORT_MARGIN = 40f
private const val EXPORT_SCALE = 2f
private const val EXPORT_MAX_SIDE = 4096f

/** Draws strokes in page units; the caller sets up the canvas transform. */
class InkRenderer {
    private val path = Path()
    private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    /** Draws [image] across the full page width, at the top. */
    fun drawPageImage(canvas: Canvas, image: Bitmap) =
        canvas.drawBitmap(image, null, RectF(0f, 0f, INK_PAGE_WIDTH, image.pageHeight), imagePaint)

    fun draw(canvas: Canvas, stroke: InkStroke) = draw(canvas, stroke.points, stroke.points.size, stroke.color)

    /** [size] is the number of floats used in [points], three per point. */
    fun draw(canvas: Canvas, points: FloatArray, size: Int, color: Int) {
        if (size < 3) return
        paint.color = color
        if (size == 3) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(points[0], points[1], points[2] / 2, paint)
            return
        }
        paint.style = Paint.Style.STROKE
        // Curves between the midpoints of neighbouring points, one per point so the width can vary.
        var startX = points[0]
        var startY = points[1]
        for (i in 3 until size step 3) {
            val endX = (points[i - 3] + points[i]) / 2
            val endY = (points[i - 2] + points[i + 1]) / 2
            path.rewind()
            path.moveTo(startX, startY)
            path.quadTo(points[i - 3], points[i - 2], endX, endY)
            paint.strokeWidth = points[i - 1]
            canvas.drawPath(path, paint)
            startX = endX
            startY = endY
        }
        paint.strokeWidth = points[size - 1]
        canvas.drawLine(startX, startY, points[size - 3], points[size - 2], paint)
    }
}

/** Height in page units of an image shown across the full page width. */
val Bitmap.pageHeight: Float get() = height * INK_PAGE_WIDTH / width

/**
 * The drawing on white, cropped to its strokes and [pageImage]. White keeps dark ink readable in the
 * dark theme.
 */
fun renderInkBitmap(strokes: List<InkStroke>, pageImage: Bitmap? = null): Bitmap {
    require(strokes.isNotEmpty())
    var left = strokes.minOf { it.left } - EXPORT_MARGIN
    var top = strokes.minOf { it.top } - EXPORT_MARGIN
    var right = strokes.maxOf { it.right } + EXPORT_MARGIN
    var bottom = strokes.maxOf { it.bottom } + EXPORT_MARGIN
    var wantedScale = EXPORT_SCALE
    if (pageImage != null) {
        // The page is as wide as the image; it grows only for strokes below the image.
        left = 0f
        top = 0f
        right = INK_PAGE_WIDTH
        bottom = if (bottom - EXPORT_MARGIN > pageImage.pageHeight) bottom else pageImage.pageHeight
        wantedScale = max(EXPORT_SCALE, pageImage.width / INK_PAGE_WIDTH)
    }
    val width = right - left
    val height = bottom - top
    val scale = min(wantedScale, EXPORT_MAX_SIDE / max(width, height))

    val bitmap = createBitmap(ceil(width * scale).toInt(), ceil(height * scale).toInt())
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    canvas.scale(scale, scale)
    canvas.translate(-left, -top)
    val renderer = InkRenderer()
    pageImage?.let { renderer.drawPageImage(canvas, it) }
    strokes.forEach { renderer.draw(canvas, it) }
    return bitmap
}
