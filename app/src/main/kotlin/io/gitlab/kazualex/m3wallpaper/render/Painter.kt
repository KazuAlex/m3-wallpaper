// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.render

import android.opengl.GLES20
import android.opengl.Matrix
import io.gitlab.kazualex.m3wallpaper.media.blur
import io.gitlab.kazualex.m3wallpaper.model.Adjustment
import io.gitlab.kazualex.m3wallpaper.model.Size

/** Draws the layers with their adjustments. */
internal class Painter {
    private val picture = Program.picture()
    private val video = Program.video()
    private val blur = Program.blur()
    private val canvases = mutableMapOf<Pair<Size, Int>, Canvas>()
    private val identity = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    fun clear(target: Size) {
        useScreen(target)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
    }

    /** Over what is already drawn, when it is not opaque. */
    fun draw(layer: Layer, adjustment: Adjustment, opacity: Float, target: Size) {
        val size = layer.size ?: return
        val matrix = layer.matrix * cropMatrix(size, target)
        val brightness = adjustment.brightness / 100f
        val plan = blurPlan(target, adjustment.blur)
        if (plan == null) {
            useScreen(target)
            drawPicture(layer.texture, matrix, brightness, opacity)
        } else {
            val blurred = blur(layer.texture, matrix, plan)
            useScreen(target)
            drawPicture(blurred, identity, brightness, opacity)
        }
    }

    fun release() {
        listOf(picture, video, blur).forEach { it.delete() }
        forgetCanvases()
    }

    /** They only fit one size of screen. */
    fun forgetCanvases() {
        canvases.values.forEach { it.delete() }
        canvases.clear()
    }

    private fun blur(texture: Texture, matrix: FloatArray, plan: BlurPlan): Texture {
        GLES20.glDisable(GLES20.GL_BLEND)
        var last = texture
        plan.steps.forEachIndexed { index, size ->
            canvas(size, 0).use()
            drawPicture(last, if (index == 0) matrix else identity, 1f, 1f)
            last = canvas(size, 0).texture
        }
        val (width, height) = plan.size
        listOf(1f / width to 0f, 0f to 1f / height).forEachIndexed { index, (x, y) ->
            val canvas = canvas(plan.size, 1 - index)
            canvas.use()
            blur.draw(last, identity) {
                set("pixel", x, y)
                set("sigma", plan.sigma)
            }
            last = canvas.texture
        }
        return last
    }

    private fun canvas(size: Size, index: Int) = canvases.getOrPut(size to index) { Canvas(size) }

    private fun useScreen(target: Size) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, target.width, target.height)
    }

    private fun drawPicture(texture: Texture, matrix: FloatArray, brightness: Float, opacity: Float) {
        if (opacity < 1f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFuncSeparate(
                GLES20.GL_SRC_ALPHA,
                GLES20.GL_ONE_MINUS_SRC_ALPHA,
                GLES20.GL_ONE,
                GLES20.GL_ONE_MINUS_SRC_ALPHA
            )
        } else {
            GLES20.glDisable(GLES20.GL_BLEND)
        }
        (if (texture.target == VIDEO_TEXTURE) video else picture).draw(texture, matrix) {
            set("brightness", brightness)
            set("opacity", opacity)
        }
    }

    private fun cropMatrix(size: Size, target: Size): FloatArray {
        val (width, height) = size.visiblePart(target)
        return FloatArray(16).also {
            Matrix.setIdentityM(it, 0)
            Matrix.translateM(it, 0, (1 - width) / 2, (1 - height) / 2, 0f)
            Matrix.scaleM(it, 0, width, height, 1f)
        }
    }

    private operator fun FloatArray.times(other: FloatArray) =
        FloatArray(16).also { Matrix.multiplyMM(it, 0, this, 0, other, 0) }
}
