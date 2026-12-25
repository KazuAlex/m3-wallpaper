// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import androidx.heifwriter.AvifWriter
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.Quality
import io.gitlab.kazualex.m3wallpaper.model.Size
import io.gitlab.kazualex.m3wallpaper.model.apply
import io.gitlab.kazualex.m3wallpaper.model.imageQuality
import io.gitlab.kazualex.m3wallpaper.model.start
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.max

/** Reads a picture the right way up, at the [target] size. */
fun decodeImage(reader: SourceReader, uri: Uri, target: Size): Bitmap {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val bytes = ByteBuffer.wrap(reader.open(uri).use { it.readBytes() })
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(bytes)) { decoder, _, _ ->
            decoder.setTargetSize(target.width, target.height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
        }
    }
    val turn = reader.open(uri).use { ExifInterface(it) }.rotationDegrees
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    reader.open(uri).use { BitmapFactory.decodeStream(it, null, options) }
    options.inSampleSize = max(1, max(options.outWidth, options.outHeight) / max(target.width, target.height))
    options.inJustDecodeBounds = false
    val decoded = reader.open(uri).use { BitmapFactory.decodeStream(it, null, options) }
        ?: throw IOException("Unreadable picture")
    val matrix = Matrix().apply { postRotate(turn.toFloat()) }
    val upright = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    return upright.scale(target.width, target.height)
}

/** Writes a picture with this [codec]. Returns whether the phone managed to. */
@SuppressLint("RestrictedApi")
fun encodeImage(bitmap: Bitmap, codec: Codec, quality: Quality, output: File): Boolean = try {
    val number = imageQuality(codec, quality)
    if (codec == Codec.Avif) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        AvifWriter.Builder(output.path, bitmap.width, bitmap.height, AvifWriter.INPUT_MODE_BITMAP)
            .setQuality(number)
            .build()
            .use {
                it.start()
                it.addBitmap(bitmap)
                it.stop(AVIF_TIMEOUT_MILLIS)
            }
    } else {
        output.outputStream().use { bitmap.compress(MediaFiles.webp, number, it) }
    }
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(output.path, options)
    options.outWidth == bitmap.width && options.outHeight == bitmap.height
} catch (_: Exception) {
    // The writer reports the problems of the phone's codec in many ways. Another codec takes over.
    false
}

private const val AVIF_TIMEOUT_MILLIS = 60_000L

/** Each frame of an animated GIF or WebP, whole, with how long it lasts in milliseconds. */
fun animatedFrames(file: ByteArray): Sequence<Pair<Bitmap, Int>> =
    readAnimatedWebp(file)?.let(::webpFrames) ?: gifFrames(file)

@Suppress("DEPRECATION") // Its replacement cannot give the frames one by one.
private fun gifFrames(file: ByteArray) = sequence {
    val movie = Movie.decodeByteArray(file, 0, file.size) ?: throw IOException("Unreadable GIF")
    var time = 0
    gifDurations(file).forEach { duration ->
        val frame = createBitmap(movie.width(), movie.height())
        // At the end of its time, to be sure not to get the previous frame.
        movie.setTime(time + duration / 2)
        movie.draw(Canvas(frame), 0f, 0f)
        yield(frame to duration)
        time += duration
    }
}

private fun webpFrames(webp: AnimatedWebp) = sequence {
    val picture = createBitmap(webp.width, webp.height)
    val canvas = Canvas(picture)
    val eraser = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
    webp.frames.forEach { frame ->
        val place = Rect(frame.x, frame.y, frame.x + frame.width, frame.y + frame.height)
        if (!frame.isBlended) canvas.drawRect(place, eraser)
        val image = BitmapFactory.decodeByteArray(frame.image, 0, frame.image.size)
            ?: throw IOException("Unreadable WebP frame")
        canvas.drawBitmap(image, null, place, null)
        yield(picture.copy(Bitmap.Config.ARGB_8888, false) to frame.durationMillis)
        if (frame.isErased) canvas.drawRect(place, eraser)
    }
}
