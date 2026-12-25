// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

// Android plays animated images in real time only. To turn them into videos, the app reads their frames itself.

/** Browsers slow down the frames that ask for less than this. */
private const val SHORTEST_FRAME_MILLIS = 20
private const val DEFAULT_FRAME_MILLIS = 100

private fun frameMillis(asked: Int) = if (asked < SHORTEST_FRAME_MILLIS) DEFAULT_FRAME_MILLIS else asked

/** How long each frame of a GIF lasts, in milliseconds. Empty when this is not a GIF, or a damaged one. */
fun gifDurations(gif: ByteArray): List<Int> {
    if (gif.size < 13 || String(gif, 0, 3, Charsets.US_ASCII) != "GIF") return emptyList()
    val durations = mutableListOf<Int>()
    fun byte(at: Int) = gif[at].toInt() and 0xFF
    fun colorTable(flags: Int) = if (flags and 0x80 != 0) 3 shl ((flags and 0x07) + 1) else 0
    var at = 13 + colorTable(byte(10))
    var delay = 0

    fun skipBlocks() {
        while (byte(at) != 0) at += byte(at) + 1
        at++
    }
    try {
        while (true) {
            when (byte(at)) {
                // An extension. The one of the frames holds their delay, in hundredths of a second.
                0x21 -> {
                    if (byte(at + 1) == 0xF9) delay = (byte(at + 4) or (byte(at + 5) shl 8)) * 10
                    at += 2
                    skipBlocks()
                }

                // A frame.
                0x2C -> {
                    at += 10 + colorTable(byte(at + 9)) + 1
                    skipBlocks()
                    durations += frameMillis(delay)
                    delay = 0
                }

                else -> return durations
            }
        }
    } catch (_: IndexOutOfBoundsException) {
        // Cut short: the frames read so far are still good.
        return durations
    }
}

/** A frame of an animated WebP, to draw at [x] and [y] of the picture. */
class WebpFrame(
    /** A whole WebP file with only this frame. */
    val image: ByteArray,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val durationMillis: Int,
    /** Whether the frame is drawn over the previous ones, instead of replacing them. */
    val isBlended: Boolean,
    /** Whether its place is emptied before the next frame. */
    val isErased: Boolean
)

class AnimatedWebp(val width: Int, val height: Int, val frames: List<WebpFrame>)

/** Null when this is not an animated WebP. */
fun readAnimatedWebp(file: ByteArray): AnimatedWebp? {
    if (file.size < 30 || chunkName(file, 0) != "RIFF" || chunkName(file, 8) != "WEBP") return null
    var size: Pair<Int, Int>? = null
    val frames = mutableListOf<WebpFrame>()
    forEachChunk(file, from = 12, to = file.size) { name, start, length ->
        if (name == "VP8X" && length >= 10) size = int24(file, start + 4) + 1 to int24(file, start + 7) + 1
        if (name == "ANMF" && length > 16) frames += readFrame(file, start, length)
    }
    val (width, height) = size ?: return null
    return if (frames.isEmpty()) null else AnimatedWebp(width, height, frames)
}

private fun readFrame(file: ByteArray, start: Int, length: Int): WebpFrame {
    val width = int24(file, start + 6) + 1
    val height = int24(file, start + 9) + 1
    val flags = file[start + 15].toInt()
    return WebpFrame(
        image = wholeWebp(file.copyOfRange(start + 16, start + length), width, height),
        x = int24(file, start) * 2,
        y = int24(file, start + 3) * 2,
        width = width,
        height = height,
        durationMillis = frameMillis(int24(file, start + 12)),
        isBlended = flags and 0x02 == 0,
        isErased = flags and 0x01 != 0
    )
}

/** Puts the picture of a frame back in a file of its own, that Android can read. */
private fun wholeWebp(content: ByteArray, width: Int, height: Int): ByteArray {
    val out = ByteArrayOutputStream()
    // With separate transparency, a file must start with this header.
    if (chunkName(content, 0) == "ALPH") {
        val header = ByteBuffer.allocate(18).order(ByteOrder.LITTLE_ENDIAN)
        header.put("VP8X".toByteArray()).putInt(10).put(0x10).put(ByteArray(3))
        for (side in listOf(width, height)) {
            val value = side - 1
            header.put(value.toByte()).put((value shr 8).toByte()).put((value shr 16).toByte())
        }
        out.write(header.array())
    }
    out.write(content)
    val start = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
    start.put("RIFF".toByteArray()).putInt(4 + out.size()).put("WEBP".toByteArray())
    return start.array() + out.toByteArray()
}

private fun forEachChunk(file: ByteArray, from: Int, to: Int, action: (name: String, start: Int, length: Int) -> Unit) {
    var at = from
    while (at + 8 <= to) {
        val length = ByteBuffer.wrap(file, at + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
        if (length < 0 || at + 8 + length > to) return
        action(chunkName(file, at), at + 8, length)
        // Padded to an even size.
        at += 8 + length + length % 2
    }
}

private fun chunkName(file: ByteArray, at: Int) =
    if (at + 4 <= file.size) String(file, at, 4, Charsets.US_ASCII) else ""

private fun int24(file: ByteArray, at: Int) =
    (file[at].toInt() and 0xFF) or (file[at + 1].toInt() and 0xFF shl 8) or (file[at + 2].toInt() and 0xFF shl 16)
