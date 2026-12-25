// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.system

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.gitlab.kazualex.m3wallpaper.model.Adjustment
import io.gitlab.kazualex.m3wallpaper.model.Battery
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.Size
import io.gitlab.kazualex.m3wallpaper.render.Scene
import io.gitlab.kazualex.m3wallpaper.render.WallpaperPlayer
import java.io.File
import kotlinx.coroutines.flow.StateFlow

/** What the screens need from the phone, besides the state. */
interface WallpaperSystem {
    /** Of the whole screen, held upright. */
    val screen: Size

    /** The codecs that the phone supports. */
    val codecs: Set<Codec>

    /** Known once [refresh] has been called. */
    val presence: StateFlow<Presence?>

    val battery: StateFlow<Battery>

    /** Looks again at which wallpapers the phone shows. */
    fun refresh()

    suspend fun readPresence(): Presence

    /** Opens the page of Android where the user confirms this app as the wallpaper, with a preview of a [screen]. */
    fun confirmation(screen: Screen): Intent

    /** Draws wallpapers in the app. Null where there is no graphics chip, as in the tests. */
    fun createPlayer(): WallpaperPlayer?

    fun fileOf(media: Media): File

    fun thumbnailOf(media: Media): File

    fun importFiles(uris: List<Uri>)

    fun importFolder(folder: Uri)

    /** Optimizes again the files that the current settings would change. */
    fun redo()

    /** Frees the space of the files that left the library. They cannot come back afterwards. */
    fun forgetDeletedFiles()
}

fun WallpaperSystem.sceneOf(media: Media, adjustment: Adjustment) =
    Scene(fileOf(media), thumbnailOf(media), isVideo = media.kind != MediaKind.Image, adjustment)

val LocalWallpaperSystem = staticCompositionLocalOf<WallpaperSystem> { error("No system") }

/** The screens that show the wallpapers of this app now. */
@Composable
fun visibleScreens() = LocalWallpaperSystem.current.presence.collectAsStateWithLifecycle().value?.screens.orEmpty()
