package me.mudkip.moememos.ui.drawing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class InkDocumentTest {
    private fun line(y: Float) = InkStroke(floatArrayOf(0f, y, 4f, 100f, y, 4f), color = 0)

    @Test
    fun boundsIncludeStrokeWidth() {
        val stroke = line(50f)
        assertEquals(-2f, stroke.left)
        assertEquals(102f, stroke.right)
        assertEquals(48f, stroke.top)
        assertEquals(52f, stroke.bottom)
    }

    @Test
    fun hitTestCoversTheWholeSegment() {
        val stroke = line(50f)
        assertTrue(stroke.isHit(50f, 55f, 5f))
        assertFalse(stroke.isHit(50f, 60f, 5f))
        assertFalse(stroke.isHit(120f, 50f, 5f))
    }

    @Test
    fun hitTestCoversDots() {
        val dot = InkStroke(floatArrayOf(10f, 10f, 4f), color = 0)
        assertTrue(dot.isHit(13f, 10f, 2f))
        assertFalse(dot.isHit(30f, 10f, 2f))
    }

    @Test
    fun undoAndRedoRestoreStrokes() {
        val document = InkDocument()
        val first = line(10f)
        document.add(first)
        document.add(line(20f))

        document.undo()
        assertSame(first, document.strokes.single())
        document.redo()
        assertEquals(2, document.strokes.size)
        assertFalse(document.canRedo)
    }

    @Test
    fun drawingAfterUndoDropsRedo() {
        val document = InkDocument()
        document.add(line(10f))
        document.undo()
        document.add(line(20f))
        assertFalse(document.canRedo)
    }

    @Test
    fun oneEraseGestureIsOneUndoStep() {
        val document = InkDocument()
        listOf(10f, 100f, 200f).forEach { document.add(line(it)) }

        document.eraseAt(50f, 10f, 5f)
        document.eraseAt(50f, 100f, 5f)
        document.endErase()
        assertEquals(1, document.strokes.size)

        document.undo()
        assertEquals(3, document.strokes.size)
    }

    @Test
    fun eraseThatHitsNothingAddsNoUndoStep() {
        val document = InkDocument()
        document.eraseAt(50f, 10f, 5f)
        document.endErase()
        assertFalse(document.canUndo)
    }

    @Test
    fun loadedDrawingIsModifiedOnlyWhileItDiffers() {
        val document = InkDocument()
        document.load(listOf(line(10f)))
        assertFalse(document.isModified)
        assertFalse(document.canUndo)

        document.add(line(20f))
        assertTrue(document.isModified)
        document.undo()
        assertFalse(document.isModified)
    }

    @Test
    fun clearCanBeUndone() {
        val document = InkDocument()
        document.add(line(10f))
        document.clear()
        assertTrue(document.strokes.isEmpty())
        document.undo()
        assertEquals(1, document.strokes.size)
    }
}
