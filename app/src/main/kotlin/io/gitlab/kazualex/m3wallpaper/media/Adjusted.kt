// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import io.gitlab.kazualex.m3wallpaper.model.Adjustment
import kotlin.math.min
import kotlin.math.roundToInt

/** The blur is only for small pictures. The wallpaper itself is blurred by the graphics chip. */
fun Bitmap.adjusted(adjustment: Adjustment): Bitmap {
    if (adjustment == Adjustment()) return this
    val small = if (adjustment.blur ==
        0
    ) {
        this
    } else {
        scale(BLURRED_WIDTH, (height * BLURRED_WIDTH / width).coerceAtLeast(1))
    }
    val pixels = IntArray(small.width * small.height)
    small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
    val radius = (BLURRED_WIDTH * STRONGEST_BLUR * adjustment.blur / 100).roundToInt()
    // Three simple blurs look like a gaussian one.
    if (radius > 0) repeat(3) { blur(pixels, small.width, small.height, radius) }
    val factor = adjustment.brightness / 100f
    if (factor != 1f) {
        fun lit(value: Int) = min((value * factor).roundToInt(), 255)
        for (i in pixels.indices) {
            pixels[i] = pixels[i].let { Color.rgb(lit(Color.red(it)), lit(Color.green(it)), lit(Color.blue(it))) }
        }
    }
    return Bitmap.createBitmap(pixels, small.width, small.height, Bitmap.Config.ARGB_8888)
}

private const val BLURRED_WIDTH = 100

/** Of the width, for each of the three passes. */
private const val STRONGEST_BLUR = 0.063f

/** Gives each pixel the mean of its neighbors, in a row then in a column. */
internal fun blur(pixels: IntArray, width: Int, height: Int, radius: Int) {
    val line = IntArray(maxOf(width, height))
    fun blurLine(start: Int, step: Int, count: Int) {
        for (i in 0 until count) line[i] = pixels[start + i * step]
        for (i in 0 until count) {
            var red = 0
            var green = 0
            var blue = 0
            for (j in i - radius..i + radius) {
                val pixel = line[j.coerceIn(0, count - 1)]
                red += Color.red(pixel)
                green += Color.green(pixel)
                blue += Color.blue(pixel)
            }
            val size = 2 * radius + 1
            pixels[start + i * step] = Color.rgb(red / size, green / size, blue / size)
        }
    }
    for (y in 0 until height) blurLine(y * width, 1, width)
    for (x in 0 until width) blurLine(x, width, height)
}
