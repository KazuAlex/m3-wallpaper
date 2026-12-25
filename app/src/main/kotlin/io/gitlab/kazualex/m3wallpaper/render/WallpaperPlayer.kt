// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.render

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.view.animation.PathInterpolator
import io.gitlab.kazualex.m3wallpaper.model.Size
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Draws a wallpaper on a surface: the one of the live wallpaper, or a preview in the app.
 * It works on its own thread, so every function returns at once. A picture is only drawn when something changes.
 */
class WallpaperPlayer(private val context: Context) {
    private val thread = HandlerThread("Wallpaper").apply { start() }
    private val handler = Handler(thread.looper)

    private var egl: Egl? = null
    private var painter: Painter? = null
    private var target = Size(1, 1)

    private var current: Shown? = null

    /** The one that disappears while the current one takes its place. */
    private var previous: Shown? = null
    private var fadeStart = 0L

    /** A video whose first frame is not there yet. */
    private var next: Shown? = null

    private var isVisible = false
    private var isPlaying = true
    private var isDrawAsked = false
    private var isReleased = false
    private val rest = Runnable { eachLayer { it.rest() } }

    private class Shown(var scene: Scene, val layer: Layer)

    /** Draws on this surface from now on. With null, returns once the last one is no longer used. */
    fun setSurface(surface: Surface?, width: Int = 1, height: Int = 1) {
        val done = CountDownLatch(1)
        val isPosted = handler.post {
            if (isReleased) {
                done.countDown()
                return@post
            }
            val egl = egl ?: Egl().also { egl = it }
            if (painter == null) painter = Painter()
            egl.setWindow(surface)
            resizeTo(Size(width, height))
            done.countDown()
        }
        if (surface == null && isPosted) done.await(1, TimeUnit.SECONDS)
    }

    fun resize(width: Int, height: Int) {
        handler.post { resizeTo(Size(width, height)) }
    }

    /** Fades from the last scene to this one, when they are not of the same file. */
    fun show(scene: Scene?) {
        handler.post { if (!isReleased) change(scene) }
    }

    /** What is not visible does not play, and frees the decoder of the phone after a while. */
    fun setVisible(isVisible: Boolean) {
        handler.post {
            this.isVisible = isVisible
            handler.removeCallbacks(rest)
            if (!isVisible) handler.postDelayed(rest, REST_DELAY_MILLIS)
            updatePlaying()
            askDraw()
        }
    }

    /** Videos stay on a still frame when they do not play. */
    fun setPlaying(isPlaying: Boolean) {
        handler.post {
            this.isPlaying = isPlaying
            updatePlaying()
        }
    }

    fun release() {
        handler.post {
            isReleased = true
            listOf(current, previous, next).forEach { it?.layer?.release() }
            current = null
            previous = null
            next = null
            painter?.release()
            egl?.release()
            thread.quitSafely()
        }
    }

    // Everything below is on the thread of the player.

    private fun resizeTo(size: Size) {
        if (size != target) painter?.forgetCanvases()
        target = size
        askDraw()
    }

    private fun change(scene: Scene?) {
        if (egl == null) {
            // Textures need OpenGL, which is there once there is a surface.
            egl = Egl()
            painter = Painter()
        }
        val same = listOfNotNull(next, current).firstOrNull()?.takeIf { it.scene.file == scene?.file }
        if (scene != null && same != null) {
            same.scene = scene
            askDraw()
            return
        }
        next?.layer?.release()
        next = null
        if (scene == null) {
            listOf(current, previous).forEach { it?.layer?.release() }
            current = null
            previous = null
            askDraw()
        } else if (scene.isVideo) {
            // Better than nothing until the first frame.
            if (current == null) current = readPicture(scene.thumbnail)?.let { Shown(scene, it) }
            next = Shown(scene, createVideo(scene))
            askDraw()
            updatePlaying()
        } else {
            showPicture(scene)
        }
    }

    private fun createVideo(scene: Scene) = VideoLayer(
        context = context,
        file = scene.file,
        handler = handler,
        onFrame = {
            next?.takeIf { it.scene.file == scene.file && it.layer.size != null }?.let {
                next = null
                replaceCurrent(it)
            }
            askDraw()
        },
        onError = { handler.post { replaceVideo(scene) } }
    )

    /** A still picture is better than nothing. */
    private fun replaceVideo(scene: Scene) {
        val broken =
            listOfNotNull(next, current).find { it.scene.file == scene.file && it.layer is VideoLayer } ?: return
        if (broken == next) {
            next = null
            broken.layer.release()
        }
        showPicture(broken.scene)
    }

    private fun showPicture(scene: Scene) {
        val layer = readPicture(if (scene.isVideo) scene.thumbnail else scene.file) ?: readPicture(scene.thumbnail)
        if (layer != null) replaceCurrent(Shown(scene, layer))
    }

    private fun readPicture(file: File) = try {
        PictureLayer(file)
    } catch (e: IOException) {
        Log.w("M3Wallpaper", "Cannot read a picture", e)
        null
    }

    private fun replaceCurrent(shown: Shown) {
        previous?.layer?.release()
        previous = current?.takeIf { isVisible && egl?.hasWindow == true }
        if (previous == null) current?.layer?.release()
        current = shown
        fadeStart = SystemClock.uptimeMillis()
        updatePlaying()
        askDraw()
    }

    private fun updatePlaying() = eachLayer { it.setPlaying(isVisible && isPlaying) }

    private fun eachLayer(action: (Layer) -> Unit) = listOf(current, previous, next).forEach { it?.layer?.let(action) }

    private fun askDraw() {
        if (isDrawAsked || isReleased) return
        isDrawAsked = true
        Choreographer.getInstance().postFrameCallback {
            isDrawAsked = false
            if (!isReleased) draw()
        }
    }

    private fun draw() {
        val egl = egl ?: return
        val painter = painter ?: return
        eachLayer { it.update() }
        if (!egl.hasWindow) return
        val shown = current
        if (shown == null) {
            painter.clear(target)
        } else {
            val progress = if (previous == null) 1f else (SystemClock.uptimeMillis() - fadeStart) / FADE_MILLIS
            if (progress >= 1f) {
                previous?.layer?.release()
                previous = null
            }
            previous?.let { painter.draw(it.layer, it.scene.adjustment, 1f, target) }
            val opacity = FADE.getInterpolation(progress.coerceIn(0f, 1f))
            painter.draw(shown.layer, shown.scene.adjustment, opacity, target)
        }
        egl.swap()
        if (previous != null) askDraw()
    }

    private companion object {
        const val FADE_MILLIS = 600f
        const val REST_DELAY_MILLIS = 5_000L
        val FADE = PathInterpolator(0.2f, 0f, 0f, 1f)
    }
}
