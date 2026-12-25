// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.render

import androidx.core.graphics.get
import androidx.core.graphics.scale
import io.gitlab.kazualex.m3wallpaper.model.Adjustment
import io.gitlab.kazualex.m3wallpaper.model.Size
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** What to draw. The [thumbnail] takes the place of a video that the phone cannot play. */
data class Scene(val file: File, val thumbnail: File, val isVideo: Boolean, val adjustment: Adjustment)

/** The part of the width and of the height of a picture that is visible when it fills [target]. */
internal fun Size.visiblePart(target: Size): Pair<Float, Float> {
    val scale = max(target.width.toFloat() / width, target.height.toFloat() / height)
    return min(1f, target.width / (width * scale)) to min(1f, target.height / (height * scale))
}

/**
 * How to blur a picture: it is halved until it is [size], then each pixel is mixed with its neighbors.
 * The smaller it gets, the fewer neighbors a wide blur needs.
 */
internal class BlurPlan(val steps: List<Size>, val sigma: Float) {
    val size get() = steps.last()
}

/** The strongest blur, as a part of the width of the screen: the one of the design. */
private const val STRONGEST_BLUR = 0.063f

/** In pixels of the smallest picture. Enough for its enlargement to look smooth. */
private const val SMOOTH_SIGMA = 5f

/** The neighbors on each side that the shader reads. */
internal const val BLUR_RADIUS = 14

internal fun blurPlan(target: Size, blur: Int): BlurPlan? {
    if (blur <= 0) return null
    // On the narrow side, to look the same when the phone is turned.
    val sigma = min(target.width, target.height) * STRONGEST_BLUR * blur / 100
    var scale = 1f
    val steps = buildList {
        do {
            scale /= 2
            add(Size(ceil(target.width * scale).toInt(), ceil(target.height * scale).toInt()))
        } while (sigma * scale > SMOOTH_SIGMA)
    }
    return BlurPlan(steps, sigma * scale)
}
