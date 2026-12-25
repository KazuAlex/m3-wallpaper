// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

import androidx.core.graphics.get
import androidx.core.graphics.scale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

enum class Quality { Small, Balanced, Best }

/** How a file is optimized. Without a [codec], those of the phone are compared and the lightest file is kept. */
@Serializable
data class Recipe(val quality: Quality, val codec: Codec? = null)

/** How the next files are optimized. */
@Serializable
data class Optimization(
    val quality: Quality = Quality.Balanced,
    val videoCodec: Codec? = null,
    val imageCodec: Codec? = null
) {
    fun codecFor(kind: MediaKind) = if (kind == MediaKind.Image) imageCodec else videoCodec

    fun recipeFor(kind: MediaKind) = Recipe(quality, codecFor(kind))
}

/** In pixels. */
data class Size(val width: Int, val height: Int) {
    val pixels get() = width.toLong() * height
}

/** No texture of any phone is smaller than this. */
private const val LONGEST_SIDE = 4096

/** The smallest size that still fills a [screen], never larger than this one. */
fun Size.toFill(screen: Size): Size {
    val toFill = max(screen.width.toDouble() / width, screen.height.toDouble() / height)
    val scale = min(min(toFill, 1.0), LONGEST_SIDE.toDouble() / max(width, height))
    return Size((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
}

/** Videos need sides that are multiples of two. */
fun Size.toEven() = Size((width / 2 * 2).coerceAtLeast(2), (height / 2 * 2).coerceAtLeast(2))

/** Bits for each pixel of each frame that H.264 needs for a wallpaper without visible loss. */
private const val BITS_PER_PIXEL = 0.1
private const val LOWEST_BITRATE = 200_000

/** What the other codecs need for the same quality. */
private val Codec.bitsShare
    get() = when (this) {
        Codec.Av1 -> 0.5
        Codec.Hevc -> 0.65
        else -> 1.0
    }

private val Quality.bitsShare
    get() = when (this) {
        Quality.Small -> 0.6
        Quality.Balanced -> 1.0
        Quality.Best -> 1.7
    }

/** Bits per second. Never more than the [original] has, since they would bring nothing. */
fun videoBitrate(size: Size, framesPerSecond: Float, codec: Codec, quality: Quality, original: Int? = null): Int {
    val needed = size.pixels * framesPerSecond * BITS_PER_PIXEL * codec.bitsShare * quality.bitsShare
    return min(needed, original?.toDouble() ?: needed).toInt().coerceAtLeast(LOWEST_BITRATE)
}

/** On the scale of each codec, where the same number does not give the same quality. */
fun imageQuality(codec: Codec, quality: Quality) = when (quality) {
    Quality.Small -> if (codec == Codec.Avif) 45 else 65
    Quality.Balanced -> if (codec == Codec.Avif) 60 else 80
    Quality.Best -> if (codec == Codec.Avif) 80 else 92
}

private const val WHOLE_COMPARISON_MILLIS = 30_000L
private const val COMPARED_PART_MILLIS = 20_000L

/** The part of a video on which the codecs are compared, from its start. Null for all of it. */
fun comparedPart(durationMillis: Long) = COMPARED_PART_MILLIS.takeIf { durationMillis >= WHOLE_COMPARISON_MILLIS }
