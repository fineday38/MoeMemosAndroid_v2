package me.mudkip.moememos.ui.drawing

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.createBitmap
import kotlin.math.hypot

private const val ERASER_RADIUS = 14f
private const val MIN_POINT_DISTANCE = 0.7f
private const val MAX_SCROLL = 8000f

// Samsung devices report these instead of the standard actions while the S Pen button is held.
private const val ACTION_PEN_BUTTON_DOWN = 211
private const val ACTION_PEN_BUTTON_UP = 212
private const val ACTION_PEN_BUTTON_MOVE = 213
private const val ACTION_PEN_BUTTON_CANCEL = 214

/**
 * Drawing surface. A pen always draws, or erases with its eraser end or button held. Fingers scroll
 * the page, or draw when [fingerDraws] is set, in which case two fingers scroll.
 */
@SuppressLint("ViewConstructor")
class InkView(context: Context, private val document: InkDocument) : View(context) {
    private enum class Mode { NONE, DRAW, ERASE, SCROLL }

    var penColor = Color.BLACK
    var penWidth = 6f
    var erasing = false
    var fingerDraws = false
    var onPenDetected: () -> Unit = {}

    /** Picture to draw on, or null for a blank page. */
    var pageImage: Bitmap? = null
        set(value) {
            if (field !== value) {
                field = value
                cachedStrokes = null
            }
        }

    private val renderer = InkRenderer()
    private var mode = Mode.NONE
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var activeIsPen = false
    private var lastScrollY = 0f

    private var points = FloatArray(3 * 256)
    private var pointsSize = 0

    /** Page units scrolled off the top. */
    private var pageOffset = 0f
    private val unitScale: Float get() = width / INK_PAGE_WIDTH

    // Finished strokes, so that only the stroke in progress is drawn on every frame.
    private var cache: Bitmap? = null
    private var cachedStrokes: List<InkStroke>? = null
    private var cachedOffset = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        cache = if (w > 0 && h > 0) createBitmap(w, h) else null
        cachedStrokes = null
    }

    override fun onDraw(canvas: Canvas) {
        val bitmap = cache ?: return
        updateCache(bitmap)
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        if (mode == Mode.DRAW) {
            canvas.toPageUnits()
            renderer.draw(canvas, points, pointsSize, penColor)
        }
    }

    private fun Canvas.toPageUnits() {
        scale(unitScale, unitScale)
        translate(0f, -pageOffset)
    }

    private fun updateCache(bitmap: Bitmap) {
        val strokes = document.strokes
        val cached = cachedStrokes
        if (strokes === cached && cachedOffset == pageOffset) return

        val canvas = Canvas(bitmap)
        val onlyAppended = cached != null && cachedOffset == pageOffset &&
            strokes.size == cached.size + 1 &&
            (cached.isEmpty() || strokes[strokes.size - 2] === cached.last() && strokes.first() === cached.first())
        if (onlyAppended) {
            canvas.toPageUnits()
            renderer.draw(canvas, strokes.last())
        } else {
            canvas.drawColor(Color.WHITE)
            canvas.toPageUnits()
            pageImage?.let { renderer.drawPageImage(canvas, it) }
            val visibleBottom = pageOffset + height / unitScale
            strokes.forEach {
                if (it.bottom >= pageOffset && it.top <= visibleBottom) renderer.draw(canvas, it)
            }
        }
        cachedStrokes = strokes
        cachedOffset = pageOffset
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, ACTION_PEN_BUTTON_DOWN -> {
                // Every sample as it arrives, rather than batched once per frame.
                requestUnbufferedDispatch(event)
                begin(event, 0)
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                if (isPen(event, index)) {
                    // The hand landed before the pen did.
                    if (!activeIsPen) {
                        cancelGesture()
                        begin(event, index)
                    }
                } else if (!activeIsPen && (mode == Mode.DRAW || mode == Mode.ERASE)) {
                    cancelGesture()
                    beginScroll(event, index)
                }
            }

            MotionEvent.ACTION_MOVE, ACTION_PEN_BUTTON_MOVE -> move(event)

            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == activePointerId) {
                    if (mode == Mode.SCROLL) {
                        beginScroll(event, if (event.actionIndex == 0) 1 else 0)
                    } else {
                        finish(event)
                    }
                }
            }

            MotionEvent.ACTION_UP, ACTION_PEN_BUTTON_UP -> finish(event)
            MotionEvent.ACTION_CANCEL, ACTION_PEN_BUTTON_CANCEL -> cancelGesture()
            else -> return super.onTouchEvent(event)
        }
        invalidate()
        return true
    }

    private fun isPen(event: MotionEvent, index: Int): Boolean = when (event.getToolType(index)) {
        MotionEvent.TOOL_TYPE_STYLUS, MotionEvent.TOOL_TYPE_ERASER -> true
        else -> false
    }

    private fun begin(event: MotionEvent, index: Int) {
        activeIsPen = isPen(event, index)
        if (activeIsPen) onPenDetected()
        val draws = activeIsPen || fingerDraws || event.getToolType(index) == MotionEvent.TOOL_TYPE_MOUSE
        if (!draws) {
            beginScroll(event, index)
            return
        }
        activePointerId = event.getPointerId(index)
        val penErases = event.getToolType(index) == MotionEvent.TOOL_TYPE_ERASER ||
            event.actionMasked == ACTION_PEN_BUTTON_DOWN ||
            activeIsPen && event.isButtonPressed(MotionEvent.BUTTON_STYLUS_PRIMARY)
        mode = if (erasing || penErases) Mode.ERASE else Mode.DRAW
        pointsSize = 0
        sample(event.getX(index), event.getY(index), event.getPressure(index))
    }

    private fun beginScroll(event: MotionEvent, index: Int) {
        mode = Mode.SCROLL
        activePointerId = event.getPointerId(index)
        lastScrollY = event.getY(index)
    }

    private fun move(event: MotionEvent) {
        val index = event.findPointerIndex(activePointerId)
        if (index < 0) return
        when (mode) {
            Mode.DRAW, Mode.ERASE -> {
                for (h in 0 until event.historySize) {
                    sample(
                        event.getHistoricalX(index, h),
                        event.getHistoricalY(index, h),
                        event.getHistoricalPressure(index, h)
                    )
                }
                sample(event.getX(index), event.getY(index), event.getPressure(index))
            }

            Mode.SCROLL -> {
                val y = event.getY(index)
                // Down to a blank page below the last stroke.
                val limit = maxOf(document.contentBottom, pageImage?.pageHeight ?: 0f).coerceIn(0f, MAX_SCROLL)
                pageOffset = (pageOffset - (y - lastScrollY) / unitScale).coerceIn(0f, maxOf(limit, pageOffset))
                lastScrollY = y
            }

            Mode.NONE -> Unit
        }
    }

    private fun sample(viewX: Float, viewY: Float, pressure: Float) {
        val x = viewX / unitScale
        val y = viewY / unitScale + pageOffset
        if (mode == Mode.ERASE) {
            document.eraseAt(x, y, ERASER_RADIUS)
            return
        }
        val target = if (activeIsPen) penWidth * (0.4f + 1.1f * pressure.coerceIn(0f, 1f)) else penWidth
        var strokeWidth = target
        if (pointsSize > 0) {
            if (hypot(x - points[pointsSize - 3], y - points[pointsSize - 2]) < MIN_POINT_DISTANCE) return
            // Pressure is noisy; ease towards it.
            strokeWidth = points[pointsSize - 1] * 0.6f + target * 0.4f
        }
        if (pointsSize + 3 > points.size) points = points.copyOf(points.size * 2)
        points[pointsSize++] = x
        points[pointsSize++] = y
        points[pointsSize++] = strokeWidth
    }

    private fun finish(event: MotionEvent) {
        // The system marks touches it recognised as a palm only when they lift.
        if (event.flags and MotionEvent.FLAG_CANCELED != 0) {
            cancelGesture()
            return
        }
        when (mode) {
            Mode.DRAW -> if (pointsSize > 0) document.add(InkStroke(points.copyOf(pointsSize), penColor))
            Mode.ERASE -> document.endErase()
            else -> Unit
        }
        reset()
    }

    private fun cancelGesture() {
        if (mode == Mode.ERASE) document.endErase()
        reset()
    }

    private fun reset() {
        mode = Mode.NONE
        pointsSize = 0
        activeIsPen = false
        activePointerId = MotionEvent.INVALID_POINTER_ID
    }
}
