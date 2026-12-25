// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

import androidx.core.graphics.get
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

enum class MediaKind { Image, Animated, Video }

enum class Codec(val title: String, val fullTitle: String = title) {
    Av1("AV1"),
    Hevc("HEVC", "HEVC (H.265)"),
    Avc("H.264", "AVC (H.264)"),
    Avif("AVIF"),
    WebP("WebP");

    companion object {
        /** From the one that usually makes the smallest files. Animated images become videos. */
        fun of(kind: MediaKind) = if (kind == MediaKind.Image) listOf(Avif, WebP) else listOf(Av1, Hevc, Avc)
    }
}

/** The user's own file, which the app only reads. */
@Serializable
data class Original(
    val uri: String,
    val format: String,
    val bytes: Long,
    /** Of its content, to recognize it when it is imported again. */
    val hash: String
)

/** A picture or a video of the library. The app plays its own optimized file, not the original. */
@Serializable
data class Media(
    val id: String,
    val name: String,
    val kind: MediaKind,
    val original: Original,
    val file: String,
    val bytes: Long,
    /** Null when no codec made it smaller: the file is then a copy of the original. */
    val codec: Codec?,
    /** What was asked the last time the file was optimized, even when it had to be kept as it was. */
    val recipe: Recipe,
    val durationMillis: Long = 0
) {
    val format get() = codec?.title ?: original.format

    /** Whether these settings would now give another file. */
    fun isOutdated(settings: Optimization): Boolean {
        val wanted = settings.recipeFor(kind)
        val isAnotherCodec = wanted.codec != recipe.codec && (wanted.codec == null || wanted.codec != codec)
        return wanted.quality != recipe.quality || isAnotherCodec
    }
}

val List<Media>.totalBytes get() = sumOf { it.bytes }
val List<Media>.originalBytes get() = sumOf { it.original.bytes }

/** Takes these files out of the library, and out of the playlists. */
fun AppState.delete(ids: Set<String>) = copy(
    library = library.filter { it.id !in ids },
    playlists = playlists.map { it.copy(items = it.items - ids) }
).repairWallpapers()

/** Puts back the files and playlists deleted since [before], without losing what was added in the meantime. */
fun AppState.undelete(before: AppState): AppState {
    val files = before.library.map { media(it.id) ?: it }
    val lists = before.playlists.map { old ->
        val now = playlist(old.id) ?: old
        now.copy(items = (old.items + now.items).distinct())
    }
    return copy(
        library = files + library.filter { before.media(it.id) == null },
        playlists = lists + playlists.filter { before.playlist(it.id) == null }
    )
}
