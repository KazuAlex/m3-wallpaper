// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.key
import androidx.core.graphics.get
import androidx.exifinterface.media.ExifInterface
import androidx.media3.common.MimeTypes
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.FileInfo
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Original
import io.gitlab.kazualex.m3wallpaper.model.Size
import io.gitlab.kazualex.m3wallpaper.model.apply
import io.gitlab.kazualex.m3wallpaper.model.start
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import kotlin.math.min
import kotlinx.coroutines.flow.map

/** A file to import, once its content is known. */
class Source(
    val uri: Uri,
    val name: String,
    val format: String,
    val kind: MediaKind,
    val bytes: Long,
    val hash: String,
    /** As it is shown, once turned the right way up. */
    val size: Size,
    val video: VideoInfo? = null
) {
    val original get() = Original(uri.toString(), format, bytes, hash)
    val info get() = FileInfo(format, bytes)
}

class VideoInfo(val durationMillis: Long, val framesPerSecond: Float, val bitrate: Int?, val codec: Codec?)

/** Reads the files that the user picks, without ever changing them. */
class SourceReader(private val context: Context) {
    private val resolver get() = context.contentResolver

    /** Null when the file is gone, or is neither a picture nor a video that this phone can read. */
    fun read(uri: Uri): Source? = try {
        val content = digest(uri)
        val format = formatOf(content.start)
        when {
            format == null || format.isVideo -> readVideo(uri, format, content)
            else -> readImage(uri, format, content)
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        // The permission to read it was lost, for example when the app was restored on another phone.
        null
    } catch (_: RuntimeException) {
        // What Android throws for the files it does not understand.
        null
    }

    fun open(uri: Uri): InputStream = resolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())

    /** The name of the file, without its extension. */
    fun nameOf(uri: Uri): String {
        val name = try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (_: RuntimeException) {
            null
        }
        return withoutExtension(name ?: uri.lastPathSegment.orEmpty())
    }

    private fun readImage(uri: Uri, format: Format, content: Content): Source? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(uri).use { BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        val isAnimated = when (format) {
            Format.Gif -> gifDurations(open(uri).use { it.readBytes() }).size > 1
            Format.WebP -> readAnimatedWebp(open(uri).use { it.readBytes() }).let { it != null && it.frames.size > 1 }
            else -> false
        }
        val size = Size(options.outWidth, options.outHeight)
        return Source(
            uri = uri,
            name = nameOf(uri),
            format = format.title,
            kind = if (isAnimated) MediaKind.Animated else MediaKind.Image,
            bytes = content.bytes,
            hash = content.hash,
            size = if (isTurned(uri)) Size(size.height, size.width) else size
        )
    }

    private fun isTurned(uri: Uri) = try {
        open(uri).use { ExifInterface(it) }.rotationDegrees % 180 != 0
    } catch (_: IOException) {
        false
    }

    private fun readVideo(uri: Uri, format: Format?, content: Content): Source? {
        val track = videoTrack(uri) ?: return null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            fun number(key: Int) = retriever.extractMetadata(key)?.toLongOrNull()
            val width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt() ?: return null
            val height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt() ?: return null
            val turn = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) ?: 0
            val duration = number(MediaMetadataRetriever.METADATA_KEY_DURATION) ?: 0
            return Source(
                uri = uri,
                name = nameOf(uri),
                format = format?.title ?: "MP4",
                kind = MediaKind.Video,
                bytes = content.bytes,
                hash = content.hash,
                size = if (turn % 180 == 0L) Size(width, height) else Size(height, width),
                video = VideoInfo(
                    durationMillis = duration,
                    framesPerSecond = track.number(MediaFormat.KEY_FRAME_RATE)?.toFloat() ?: DEFAULT_FRAME_RATE,
                    bitrate = if (duration > 0) (content.bytes * 8_000 / duration).toInt() else null,
                    codec = Codec.of(MediaKind.Video).find { it.mimeType == track.getString(MediaFormat.KEY_MIME) }
                )
            )
        } finally {
            retriever.release()
        }
    }

    private fun videoTrack(uri: Uri): MediaFormat? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            (0 until extractor.trackCount).map(extractor::getTrackFormat)
                .find { it.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("video/") }
        } finally {
            extractor.release()
        }
    }

    private fun MediaFormat.number(key: String): Number? = when {
        !containsKey(key) -> null

        // Some phones write it as a float.
        else -> try {
            getInteger(key)
        } catch (_: ClassCastException) {
            getFloat(key)
        }
    }

    private class Content(val hash: String, val bytes: Long, val start: ByteArray)

    private fun digest(uri: Uri): Content {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(256 * 1024)
        var bytes = 0L
        var start = ByteArray(0)
        open(uri).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (start.size < FORMAT_BYTES) start += buffer.copyOf(min(read, FORMAT_BYTES))
                digest.update(buffer, 0, read)
                bytes += read
            }
        }
        return Content(digest.digest().joinToString("") { "%02x".format(it) }, bytes, start)
    }

    private companion object {
        const val FORMAT_BYTES = 64
        const val DEFAULT_FRAME_RATE = 30f
    }
}

fun withoutExtension(name: String) = name.substringBeforeLast('.').ifEmpty { name }

val Codec.mimeType
    get() = when (this) {
        Codec.Av1 -> "video/av01"
        Codec.Hevc -> "video/hevc"
        Codec.Avc -> "video/avc"
        Codec.Avif -> "image/avif"
        Codec.WebP -> "image/webp"
    }

enum class Format(val title: String, val isVideo: Boolean = false) {
    Jpeg("JPEG"),
    Png("PNG"),
    Gif("GIF"),
    WebP("WebP"),
    Heic("HEIC"),
    Avif("AVIF"),
    Bmp("BMP"),
    Mp4("MP4", isVideo = true),
    Mov("MOV", isVideo = true),
    Mkv("MKV", isVideo = true),
    WebM("WebM", isVideo = true)
}

/** Recognizes a file from its first bytes: its name and its type may be missing or wrong. */
fun formatOf(start: ByteArray): Format? {
    val text = String(start, Charsets.ISO_8859_1)
    return when {
        text.startsWith("\u00FF\u00D8\u00FF") -> Format.Jpeg

        text.startsWith("\u0089PNG") -> Format.Png

        text.startsWith("GIF8") -> Format.Gif

        text.startsWith("RIFF") && text.startsWith("WEBP", 8) -> Format.WebP

        text.startsWith("BM") -> Format.Bmp

        text.startsWith("\u001AE\u00DF\u00A3") -> if ("webm" in text) Format.WebM else Format.Mkv

        text.startsWith("ftyp", 4) -> when (text.drop(8).take(4)) {
            "avif", "avis" -> Format.Avif
            "heic", "heix", "heim", "heis", "hevc", "hevx", "mif1", "msf1" -> Format.Heic
            "qt  " -> Format.Mov
            else -> Format.Mp4
        }

        else -> null
    }
}
