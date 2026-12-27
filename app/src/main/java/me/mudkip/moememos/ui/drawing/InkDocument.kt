package me.mudkip.moememos.ui.drawing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The page is always this many units wide, whatever the screen, so a drawing keeps its shape when
 * the phone is rotated or unfolded. Its height is open-ended.
 */
const val INK_PAGE_WIDTH = 1000f

private const val MAX_UNDO_STEPS = 100

/** Finished stroke. [points] holds x, y, width triplets in page units. */
class InkStroke(val points: FloatArray, val color: Int) {
    val left: Float
    val top: Float
    val right: Float
    val bottom: Float

    init {
        require(points.isNotEmpty() && points.size % 3 == 0)
        var l = Float.MAX_VALUE
        var t = Float.MAX_VALUE
        var r = -Float.MAX_VALUE
        var b = -Float.MAX_VALUE
        for (i in points.indices step 3) {
            val half = points[i + 2] / 2
            l = min(l, points[i] - half)
            t = min(t, points[i + 1] - half)
            r = max(r, points[i] + half)
            b = max(b, points[i + 1] + half)
        }
        left = l
        top = t
        right = r
        bottom = b
    }

    fun isHit(x: Float, y: Float, radius: Float): Boolean {
        if (x < left - radius || x > right + radius || y < top - radius || y > bottom + radius) return false
        if (points.size == 3) {
            return hypot(x - points[0], y - points[1]) <= radius + points[2] / 2
        }
        for (i in 3 until points.size step 3) {
            val distance = distanceToSegment(x, y, points[i - 3], points[i - 2], points[i], points[i + 1])
            if (distance <= radius + points[i + 2] / 2) return true
        }
        return false
    }
}

private fun distanceToSegment(x: Float, y: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    val dx = x2 - x1
    val dy = y2 - y1
    val lengthSquared = dx * dx + dy * dy
    val t = if (lengthSquared == 0f) 0f else (((x - x1) * dx + (y - y1) * dy) / lengthSquared).coerceIn(0f, 1f)
    return hypot(x - (x1 + t * dx), y - (y1 + t * dy))
}

/** Strokes of one drawing with undo and redo. */
class InkDocument {
    var strokes by mutableStateOf(emptyList<InkStroke>())
        private set
    private var undoSteps by mutableStateOf(emptyList<List<InkStroke>>())
    private var redoSteps by mutableStateOf(emptyList<List<InkStroke>>())
    private var beforeErase: List<InkStroke>? = null
    private var original by mutableStateOf(strokes)

    val canUndo: Boolean get() = undoSteps.isNotEmpty()
    val canRedo: Boolean get() = redoSteps.isNotEmpty()
    val isModified: Boolean get() = strokes !== original
    val contentBottom: Float get() = strokes.maxOfOrNull { it.bottom } ?: 0f

    /** Starts from an existing drawing. */
    fun load(existing: List<InkStroke>) {
        strokes = existing
        original = existing
        undoSteps = emptyList()
        redoSteps = emptyList()
    }

    fun add(stroke: InkStroke) = change(strokes, strokes + stroke)

    fun clear() {
        if (strokes.isNotEmpty()) change(strokes, emptyList())
    }

    /** Removes every stroke touched at the point. Calls up to [endErase] form one undo step. */
    fun eraseAt(x: Float, y: Float, radius: Float) {
        if (beforeErase == null) beforeErase = strokes
        val kept = strokes.filterNot { it.isHit(x, y, radius) }
        if (kept.size != strokes.size) strokes = kept
    }

    fun endErase() {
        val before = beforeErase ?: return
        beforeErase = null
        if (before.size != strokes.size) change(before, strokes)
    }

    fun undo() {
        endErase()
        val previous = undoSteps.lastOrNull() ?: return
        undoSteps = undoSteps.dropLast(1)
        redoSteps = redoSteps + listOf(strokes)
        strokes = previous
    }

    fun redo() {
        endErase()
        val next = redoSteps.lastOrNull() ?: return
        redoSteps = redoSteps.dropLast(1)
        undoSteps = undoSteps + listOf(strokes)
        strokes = next
    }

    private fun change(before: List<InkStroke>, after: List<InkStroke>) {
        undoSteps = (undoSteps + listOf(before)).takeLast(MAX_UNDO_STEPS)
        redoSteps = emptyList()
        strokes = after
    }
}
