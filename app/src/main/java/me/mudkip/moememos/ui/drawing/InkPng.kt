package me.mudkip.moememos.ui.drawing

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream
import kotlin.math.roundToInt

/*
 * Keeps a drawing editable by storing its strokes inside the PNG, in a private chunk that image
 * viewers skip. Programs that re-encode the image drop the chunk; the picture itself stays intact.
 *
 * The letter cases of the chunk name matter: ancillary (m), private (o), reserved (I), and not safe
 * to copy (N), so an editor that changes the pixels does not carry stale strokes over.
 */
private val INK_CHUNK_TYPE = "moIN".toByteArray(Charsets.US_ASCII)
private val END_CHUNK_TYPE = "IEND".toByteArray(Charsets.US_ASCII)
private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
private const val END_CHUNK_SIZE = 12

private const val FORMAT_VERSION = 1

/** Coordinates and widths are stored as multiples of 1/16 page unit. */
private const val PRECISION = 16f

// Files can come from a server, so do not trust the sizes they claim.
private const val MAX_CHUNK_BYTES = 16 * 1024 * 1024
private const val MAX_STROKES = 100_000
private const val MAX_POINTS = 2_000_000

/** Writes [png] to [output] with [strokes] added to it. */
fun writePngWithInk(png: ByteArray, strokes: List<InkStroke>, output: OutputStream) {
    val endStart = png.size - END_CHUNK_SIZE
    require(endStart >= PNG_SIGNATURE.size && png.copyOfRange(endStart + 4, endStart + 8).contentEquals(END_CHUNK_TYPE)) {
        "Not a complete PNG"
    }
    val data = encodeStrokes(strokes)
    val crc = CRC32().apply {
        update(INK_CHUNK_TYPE)
        update(data)
    }
    val out = DataOutputStream(output)
    out.write(png, 0, endStart)
    out.writeInt(data.size)
    out.write(INK_CHUNK_TYPE)
    out.write(data)
    out.writeInt(crc.value.toInt())
    out.write(png, endStart, END_CHUNK_SIZE)
    out.flush()
}

/** The strokes stored in a PNG, or null if it has none or they cannot be read. */
fun readInkFromPng(input: InputStream): List<InkStroke>? = try {
    readInkChunk(DataInputStream(input.buffered()))?.let(::decodeStrokes)
} catch (_: IOException) {
    null
}

private fun readInkChunk(input: DataInputStream): ByteArray? {
    val signature = ByteArray(PNG_SIGNATURE.size).also(input::readFully)
    if (!signature.contentEquals(PNG_SIGNATURE)) return null

    val type = ByteArray(4)
    while (true) {
        val length = input.readInt()
        input.readFully(type)
        if (length < 0 || type.contentEquals(END_CHUNK_TYPE)) return null
        if (!type.contentEquals(INK_CHUNK_TYPE)) {
            skipFully(input, length + 4L)
            continue
        }
        if (length > MAX_CHUNK_BYTES) return null
        val data = ByteArray(length).also(input::readFully)
        val crc = CRC32().apply {
            update(type)
            update(data)
        }
        return data.takeIf { input.readInt() == crc.value.toInt() }
    }
}

private fun skipFully(input: DataInputStream, count: Long) {
    var left = count
    while (left > 0) {
        val skipped = input.skip(left)
        if (skipped > 0) {
            left -= skipped
        } else {
            input.readByte()
            left--
        }
    }
}

internal fun encodeStrokes(strokes: List<InkStroke>): ByteArray {
    val bytes = ByteArrayOutputStream()
    bytes.write(FORMAT_VERSION)
    DataOutputStream(DeflaterOutputStream(bytes)).use { out ->
        out.writeInt(strokes.size)
        for (stroke in strokes) {
            out.writeInt(stroke.color)
            out.writeInt(stroke.points.size / 3)
            // Neighbouring points are close together, so differences take one or two bytes each.
            val previous = IntArray(3)
            stroke.points.forEachIndexed { index, value ->
                val scaled = (value * PRECISION).roundToInt()
                out.writeVarInt(scaled - previous[index % 3])
                previous[index % 3] = scaled
            }
        }
    }
    return bytes.toByteArray()
}

@Throws(IOException::class)
internal fun decodeStrokes(data: ByteArray): List<InkStroke>? {
    if (data.isEmpty() || data[0].toInt() != FORMAT_VERSION) return null
    DataInputStream(InflaterInputStream(ByteArrayInputStream(data, 1, data.size - 1)).buffered()).use { input ->
        val strokeCount = input.readInt()
        if (strokeCount !in 0..MAX_STROKES) return null
        var pointsLeft = MAX_POINTS
        return List(strokeCount) {
            val color = input.readInt()
            val pointCount = input.readInt()
            if (pointCount !in 1..pointsLeft) return null
            pointsLeft -= pointCount
            val previous = IntArray(3)
            val points = FloatArray(pointCount * 3) { index ->
                previous[index % 3] += input.readVarInt()
                previous[index % 3] / PRECISION
            }
            InkStroke(points, color)
        }
    }
}

/** Seven bits per byte, low bits first, with the sign moved to the lowest bit. */
private fun DataOutputStream.writeVarInt(value: Int) {
    var rest = (value shl 1) xor (value shr 31)
    while (rest and 0x7F.inv() != 0) {
        writeByte((rest and 0x7F) or 0x80)
        rest = rest ushr 7
    }
    writeByte(rest)
}

private fun DataInputStream.readVarInt(): Int {
    var result = 0
    for (shift in 0..28 step 7) {
        val byte = readUnsignedByte()
        result = result or ((byte and 0x7F) shl shift)
        if (byte and 0x80 == 0) return (result ushr 1) xor -(result and 1)
    }
    throw IOException("Malformed number")
}
