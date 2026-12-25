// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import io.gitlab.kazualex.m3wallpaper.model.delete
import java.io.File
import java.util.UUID

/** Where the app keeps its optimized files, each with a small picture for the lists. */
class MediaFiles(context: Context) {
    private val media = File(context.filesDir, "media")
    private val thumbnails = File(context.filesDir, "thumbnails")
    private val working = File(context.cacheDir, "optimizing")

    fun of(name: String) = File(media, name)

    fun thumbnailOf(name: String) = File(thumbnails, name)

    /** A folder for the files of one conversion, to delete afterwards. */
    fun workingFolder() = File(working, UUID.randomUUID().toString()).apply { mkdirs() }

    /** Moves a finished file in the library. Returns its new name. */
    fun keep(file: File, thumbnail: Bitmap): String {
        media.mkdirs()
        thumbnails.mkdirs()
        // Never the name of another file: those who show the old one must notice the change.
        val name = UUID.randomUUID().toString()
        thumbnailOf(name).outputStream().use { thumbnail.compress(webp, THUMBNAIL_QUALITY, it) }
        // Another partition may hold the cache.
        if (!file.renameTo(of(name))) file.copyTo(of(name))
        return name
    }

    /** Deletes every file but these. Not while others are being optimized. */
    fun deleteAllBut(names: Set<String>) {
        listOf(media, thumbnails).forEach { folder ->
            folder.listFiles().orEmpty().filter { it.name !in names }.forEach { it.delete() }
        }
        working.deleteRecursively()
    }

    companion object {
        const val THUMBNAIL_WIDTH = 400
        private const val THUMBNAIL_QUALITY = 80

        @Suppress("DEPRECATION")
        val webp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
    }
}
