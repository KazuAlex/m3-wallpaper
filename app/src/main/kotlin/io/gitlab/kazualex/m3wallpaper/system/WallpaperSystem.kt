// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.system

import android.net.Uri
import androidx.compose.runtime.staticCompositionLocalOf
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.Size
import java.io.File

/** What the screens need from the phone, besides the state. */
interface WallpaperSystem {
    /** Of the whole screen, held upright. */
    val screen: Size

    /** The codecs that the phone supports. */
    val codecs: Set<Codec>

    fun fileOf(media: Media): File

    fun thumbnailOf(media: Media): File

    fun importFiles(uris: List<Uri>)

    fun importFolder(folder: Uri)

    /** Optimizes again the files that the current settings would change. */
    fun redo()

    /** Frees the space of the files that left the library. They cannot come back afterwards. */
    fun forgetDeletedFiles()
}

val LocalWallpaperSystem = staticCompositionLocalOf<WallpaperSystem> { error("No system") }
