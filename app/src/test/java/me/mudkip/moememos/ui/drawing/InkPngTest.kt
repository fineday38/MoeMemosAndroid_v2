package me.mudkip.moememos.ui.drawing

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

class InkPngTest {
    private val strokes = listOf(
        InkStroke(floatArrayOf(10f, 20f, 6f, 11.5f, 19.25f, 6.5f, 900f, 7000f, 3f), 0xFF1A1A1A.toInt()),
        InkStroke(floatArrayOf(-3.3f, 0f, 12f), 0xFFC62828.toInt()),
    )

    private fun plainPng(): ByteArray = ByteArrayOutputStream().also {
        ImageIO.write(BufferedImage(8, 5, BufferedImage.TYPE_INT_ARGB), "png", it)
    }.toByteArray()

    private fun pngWithInk() = ByteArrayOutputStream().also { writePngWithInk(plainPng(), strokes, it) }.toByteArray()

    private fun read(bytes: ByteArray) = readInkFromPng(ByteArrayInputStream(bytes))

    @Test
    fun strokesRoundTrip() {
        val restored = checkNotNull(read(pngWithInk()))
        assertEquals(strokes.size, restored.size)
        strokes.zip(restored).forEach { (expected, actual) ->
            assertEquals(expected.color, actual.color)
            assertArrayEquals(expected.points, actual.points, 1 / 32f)
        }
    }

    @Test
    fun savingAgainDoesNotDrift() {
        val once = checkNotNull(decodeStrokes(encodeStrokes(strokes)))
        val twice = checkNotNull(decodeStrokes(encodeStrokes(once)))
        once.zip(twice).forEach { (a, b) -> assertArrayEquals(a.points, b.points, 0f) }
    }

    @Test
    fun imageStaysReadableByOtherPrograms() {
        val image = ImageIO.read(ByteArrayInputStream(pngWithInk()))
        assertNotNull(image)
        assertEquals(8, image.width)
        assertEquals(5, image.height)
    }

    @Test
    fun reencodedImageHasNoStrokes() {
        val image = ImageIO.read(ByteArrayInputStream(pngWithInk()))
        val reencoded = ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
        assertNull(read(reencoded))
    }

    @Test
    fun otherFilesHaveNoStrokes() {
        assertNull(read(plainPng()))
        assertNull(read("not an image".toByteArray()))
        assertNull(read(ByteArray(0)))
    }

    @Test
    fun damagedFilesAreRejected() {
        val bytes = pngWithInk()
        assertNull(read(bytes.copyOf(bytes.size - 20)))
        // Last data byte of the ink chunk, before its CRC and the end chunk.
        val corrupted = bytes.copyOf().also { it[it.size - 17] = (it[it.size - 17] + 1).toByte() }
        assertNull(read(corrupted))
    }

    @Test
    fun unknownVersionIsIgnored() {
        assertNull(decodeStrokes(encodeStrokes(strokes).also { it[0] = 99 }))
    }

    @Test
    fun writingNeedsACompletePng() {
        assertThrows(IllegalArgumentException::class.java) {
            writePngWithInk(ByteArray(50), strokes, ByteArrayOutputStream())
        }
    }
}
