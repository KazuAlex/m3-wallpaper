// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.graphics.scale
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Recipe
import io.gitlab.kazualex.m3wallpaper.model.Size
import io.gitlab.kazualex.m3wallpaper.model.comparedPart
import io.gitlab.kazualex.m3wallpaper.model.toEven
import io.gitlab.kazualex.m3wallpaper.model.toFill
import io.gitlab.kazualex.m3wallpaper.model.videoBitrate
import java.io.File
import java.io.IOException
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Turns the user's files into those of the library. */
interface MediaConverter {
    /** Null when the file is gone or unreadable. */
    suspend fun read(uri: Uri): Source?

    /** Null when the phone cannot convert it. [onStart] gets the codecs about to be tried. */
    suspend fun convert(source: Source, recipe: Recipe, onStart: suspend (List<Codec>) -> Unit): Converted?
}

/** A new file of the library. Without a [codec], it is a copy of the original. */
class Converted(val file: String, val bytes: Long, val codec: Codec?, val durationMillis: Long)

/** Resizes the files to fill the [screen] and keeps the lightest result of the codecs that the phone supports. */
class PhoneMediaConverter(
    private val context: Context,
    private val files: MediaFiles,
    private val screen: Size,
    private val codecs: Set<Codec>
) : MediaConverter {
    private val reader = SourceReader(context)
    private val videos = VideoConverter(context)

    override suspend fun read(uri: Uri) = withContext(Dispatchers.IO) { reader.read(uri) }

    override suspend fun convert(source: Source, recipe: Recipe, onStart: suspend (List<Codec>) -> Unit): Converted? =
        withContext(Dispatchers.IO) {
            val folder = files.workingFolder()
            try {
                val candidates = candidates(source.kind, recipe)
                if (source.kind == MediaKind.Image) {
                    onStart(candidates)
                    return@withContext convertImage(source, recipe, candidates, folder)
                }
                val (size, able) = fitToCodecs(source.size.toFill(screen).toEven(), candidates, ::canWriteVideo)
                onStart(able)
                if (source.kind == MediaKind.Video) {
                    convertVideo(source, recipe, size, able, folder)
                } else {
                    convertAnimated(source, recipe, size, able, folder)
                }
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            } finally {
                folder.deleteRecursively()
            }
        }

    /** A codec chosen on another phone may not exist on this one. */
    private fun candidates(kind: MediaKind, recipe: Recipe): List<Codec> {
        val supported = Codec.of(kind).filter { it in codecs }
        return if (recipe.codec in supported) listOfNotNull(recipe.codec) else supported
    }

    private fun convertImage(source: Source, recipe: Recipe, candidates: List<Codec>, folder: File): Converted? {
        val target = source.size.toFill(screen)
        val bitmap = decodeImage(reader, source.uri, target)
        val best = candidates.map { it to File(folder, it.name) }
            .filter { (codec, file) -> encodeImage(bitmap, codec, recipe.quality, file) }
            .minByOrNull { (_, file) -> file.length() }
        val isKept = target == source.size && isBetter(source, best?.second, recipe)
        return keep(if (isKept) copyOf(source, folder) else best ?: return null, bitmap)
    }

    private suspend fun convertVideo(
        source: Source,
        recipe: Recipe,
        target: Size,
        candidates: List<Codec>,
        folder: File
    ): Converted? {
        val info = source.video ?: return null
        fun recipeWith(codec: Codec): VideoRecipe {
            // A video already in a good codec needs a little more bits in an older one.
            val bitrate = videoBitrate(target, info.framesPerSecond, codec, recipe.quality, info.bitrate)
            return VideoRecipe(target, codec, bitrate)
        }

        val part = comparedPart(info.durationMillis)
        val best = lightest(candidates) { codec ->
            File(folder, codec.name).takeIf { videos.convert(source.uri, recipeWith(codec), it, part) }
        }
        var result = best
        if (best != null && part != null) {
            // Only the start of the video was compared. If the phone fails now, the original may still do.
            val whole = File(folder, "whole")
            result = (best.first to whole).takeIf { videos.convert(source.uri, recipeWith(best.first), whole) }
        }
        val canPlayOriginal = info.codec in codecs && target == source.size.toEven()
        val isKept = canPlayOriginal && isBetter(source, result?.second, recipe)
        val (codec, file) = if (isKept) copyOf(source, folder) else result ?: return null
        return keep(codec to file, firstFrame(file) ?: return null, info.durationMillis)
    }

    private suspend fun convertAnimated(
        source: Source,
        recipe: Recipe,
        target: Size,
        candidates: List<Codec>,
        folder: File
    ): Converted? {
        var first: Bitmap? = null
        val frames = animatedFrames(reader.open(source.uri).use { it.readBytes() })
            .mapIndexed { index, (bitmap, duration) ->
                if (first == null) first = bitmap
                val file = File(folder, "$index.png")
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                file to duration
            }.toList()
        val duration = frames.sumOf { it.second }.toLong()
        if (duration == 0L) return null
        val framesPerSecond = frames.size * 1000f / duration
        val best = lightest(candidates) { codec ->
            val bitrate = videoBitrate(target, framesPerSecond, codec, recipe.quality)
            File(folder, codec.name).takeIf { videos.animate(frames, VideoRecipe(target, codec, bitrate), it) }
        }
        return keep(best ?: return null, first ?: return null, duration)
    }

    private suspend fun lightest(codecs: List<Codec>, convert: suspend (Codec) -> File?): Pair<Codec, File>? =
        codecs.mapNotNull { codec -> convert(codec)?.let { codec to it } }.minByOrNull { (_, file) -> file.length() }

    /** Whether the original is the lightest file, which only matters when no codec was asked for. */
    private fun isBetter(source: Source, converted: File?, recipe: Recipe) =
        recipe.codec == null && (converted == null || source.bytes <= converted.length())

    private fun copyOf(source: Source, folder: File): Pair<Codec?, File> {
        val copy = File(folder, "copy")
        reader.open(source.uri).use { input -> copy.outputStream().use { input.copyTo(it) } }
        return null to copy
    }

    private fun firstFrame(video: File): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(video.path)
            retriever.getFrameAtTime(0)
        } catch (_: RuntimeException) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun keep(result: Pair<Codec?, File>, picture: Bitmap, durationMillis: Long = 0): Converted {
        val (codec, file) = result
        val bytes = file.length()
        val width = min(MediaFiles.THUMBNAIL_WIDTH, picture.width)
        val height = (picture.height * width / picture.width).coerceAtLeast(1)
        return Converted(files.keep(file, picture.scale(width, height)), bytes, codec, durationMillis)
    }
}
