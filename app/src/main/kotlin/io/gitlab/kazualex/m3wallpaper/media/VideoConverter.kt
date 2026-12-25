// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.Size
import io.gitlab.kazualex.m3wallpaper.model.start
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Encoders may only round the size a little. */
private const val SMALLEST_PART = 0.9f

/** What to write in a video. */
class VideoRecipe(val size: Size, val codec: Codec, val bitrate: Int)

/** Converts videos with the codecs of the phone, without their sound. */
@OptIn(UnstableApi::class)
class VideoConverter(private val context: Context) {
    /** Only the start of the video when [untilMillis] is set. Returns whether the phone managed to. */
    suspend fun convert(video: Uri, recipe: VideoRecipe, output: File, untilMillis: Long? = null): Boolean {
        val part = MediaItem.ClippingConfiguration.Builder()
        if (untilMillis != null) part.setEndPositionMs(untilMillis)
        val item = MediaItem.Builder().setUri(video).setClippingConfiguration(part.build()).build()
        return export(listOf(EditedMediaItem.Builder(item).setRemoveAudio(true).build()), recipe, output)
    }

    /** Makes a video of these pictures, each with how long it lasts in milliseconds. */
    suspend fun animate(frames: List<Pair<File, Int>>, recipe: VideoRecipe, output: File): Boolean {
        val items = frames.map { (file, duration) ->
            val picture = MediaItem.Builder().setUri(file.toUri()).setImageDurationMs(duration.toLong()).build()
            // One frame for each picture is enough: the last one stays until the next.
            EditedMediaItem.Builder(picture).setFrameRate((1000f / duration).roundToInt().coerceIn(1, 50)).build()
        }
        return export(items, recipe, output)
    }

    private suspend fun export(items: List<EditedMediaItem>, recipe: VideoRecipe, output: File): Boolean {
        val resize = Presentation.createForWidthAndHeight(
            recipe.size.width,
            recipe.size.height,
            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        )
        val composition = Composition.Builder(EditedMediaItemSequence.withVideoFrom(items))
            .setEffects(Effects(emptyList(), listOf(resize)))
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()
        val settings = VideoEncoderSettings.Builder().setBitrate(recipe.bitrate).build()
        val encoders = DefaultEncoderFactory.Builder(context).setRequestedVideoEncoderSettings(settings).build()
        // Media3 wants a thread with a looper.
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(recipe.codec.mimeType)
                    .setEncoderFactory(encoders)
                    .setPortraitEncodingEnabled(true)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            // The phone may have fallen back to another codec or to a smaller size.
                            val isAsAsked = exportResult.videoMimeType == recipe.codec.mimeType &&
                                exportResult.width >= recipe.size.width * SMALLEST_PART &&
                                exportResult.height >= recipe.size.height * SMALLEST_PART
                            if (!isAsAsked) Log.w("M3Wallpaper", "Not the ${recipe.codec} video that was asked")
                            continuation.resume(isAsAsked)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            Log.w("M3Wallpaper", "No ${recipe.codec} video", exportException)
                            continuation.resume(false)
                        }
                    })
                    .build()
                transformer.start(composition, output.path)
                continuation.invokeOnCancellation { Handler(Looper.getMainLooper()).post(transformer::cancel) }
            }
        }
    }
}
