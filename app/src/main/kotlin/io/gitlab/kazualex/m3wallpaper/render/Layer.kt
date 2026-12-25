// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.render

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.SurfaceTexture
import android.opengl.Matrix
import android.os.Build
import android.os.Handler
import android.util.Log
import android.view.Surface
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import io.gitlab.kazualex.m3wallpaper.model.Size
import java.io.File
import java.io.IOException

/** A picture or a video ready to be drawn. */
internal interface Layer {
    val texture: Texture

    /** Null until there is something to draw. */
    val size: Size?

    /** From the place on an upright picture, from its bottom left corner, to the place in the texture. */
    val matrix: FloatArray

    fun setPlaying(isPlaying: Boolean) = Unit

    /** Gives back what only serves while the video plays. It comes back with [setPlaying]. */
    fun rest() = Unit

    /** To call before drawing: takes the last frame of the video. */
    fun update() = Unit

    fun release()
}

internal class PictureLayer(file: File) : Layer {
    override val texture: Texture
    override val size: Size

    // The first row of a bitmap is the top one.
    override val matrix = FloatArray(16).also {
        Matrix.setIdentityM(it, 0)
        Matrix.translateM(it, 0, 0f, 1f, 0f)
        Matrix.scaleM(it, 0, 1f, -1f, 1f)
    }

    init {
        // BitmapFactory only reads AVIF pictures on some phones.
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            BitmapFactory.decodeFile(file.path) ?: throw IOException("Unreadable picture")
        }
        size = Size(bitmap.width, bitmap.height)
        texture = createTexture(bitmap)
        bitmap.recycle()
    }

    override fun release() = texture.delete()
}

/** Plays a video in a loop without its sound. Lives on the thread of [handler], like its callbacks. */
@OptIn(UnstableApi::class)
internal class VideoLayer(
    context: Context,
    file: File,
    handler: Handler,
    private val onFrame: () -> Unit,
    private val onError: () -> Unit
) : Layer {
    override val texture = createTexture(VIDEO_TEXTURE)
    override val matrix = FloatArray(16)
    override var size: Size? = null
        private set

    private val frames = SurfaceTexture(texture.id)
    private val surface = Surface(frames)
    private var videoSize: Size? = null
    private var hasNewFrame = false

    private val player = ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
        .setLooper(handler.looper)
        .setLoadControl(
            // The file is on the phone: there is no need to read far ahead.
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(BUFFER_MILLIS, BUFFER_MILLIS * 2, BUFFER_MILLIS / 4, BUFFER_MILLIS / 4)
                .build()
        )
        .build()

    init {
        frames.setOnFrameAvailableListener({
            hasNewFrame = true
            showFrame()
        }, handler)
        player.addListener(object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width == 0) return
                this@VideoLayer.videoSize = Size(videoSize.width, videoSize.height)
                // It may come after the first frame, which is the only one of a video that does not play.
                if (hasNewFrame) showFrame()
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.w("M3Wallpaper", "Cannot play a video", error)
                onError()
            }
        })
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            .build()
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.setVideoSurface(surface)
        player.setMediaItem(MediaItem.fromUri(file.toUri()))
        player.prepare()
    }

    private fun showFrame() {
        size = videoSize ?: return
        onFrame()
    }

    override fun setPlaying(isPlaying: Boolean) {
        if (isPlaying && player.playbackState == Player.STATE_IDLE) player.prepare()
        player.playWhenReady = isPlaying
    }

    override fun rest() = player.stop()

    override fun update() {
        if (!hasNewFrame) return
        hasNewFrame = false
        frames.updateTexImage()
        frames.getTransformMatrix(matrix)
    }

    override fun release() {
        player.release()
        surface.release()
        frames.release()
        texture.delete()
    }

    private companion object {
        const val BUFFER_MILLIS = 2_000
    }
}
