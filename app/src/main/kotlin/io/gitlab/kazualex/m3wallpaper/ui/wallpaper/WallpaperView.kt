// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.AndroidEmbeddedExternalSurface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.get
import androidx.lifecycle.compose.LifecycleStartEffect
import io.gitlab.kazualex.m3wallpaper.media.adjusted
import io.gitlab.kazualex.m3wallpaper.model.Adjustment
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.system.LocalWallpaperSystem
import io.gitlab.kazualex.m3wallpaper.system.sceneOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The thumbnail of a file with its adjustments. */
@Stable
class Still(
    val image: ImageBitmap,
    /** Whether the date and the clock are easier to read in dark over it. */
    val isBright: Boolean,
    /** The same for the icons of the status bar. */
    val isTopBright: Boolean
)

/** Null until it is read. Then the last one stays until the next is ready. */
@Composable
fun rememberStill(media: Media?, adjustment: Adjustment): Still? {
    val system = LocalWallpaperSystem.current
    val still by produceState<Still?>(null, media?.file, adjustment) {
        value = media?.let {
            withContext(Dispatchers.Default) {
                BitmapFactory.decodeFile(system.thumbnailOf(it).path)?.adjusted(adjustment)?.let { bitmap ->
                    Still(bitmap.asImageBitmap(), bitmap.isBright(CLOCK_ROWS), bitmap.isBright(STATUS_BAR_ROWS))
                }
            }
        }
    }
    return still
}

/** Whether dark letters are easier to read over some [rows] of this picture, in percents of its height. */
internal fun Bitmap.isBright(rows: IntRange): Boolean {
    val columns = 0..<width step (width / 50).coerceAtLeast(1)
    val luminances = rows.flatMap { row ->
        val y = (height * row / 100).coerceAtMost(height - 1)
        columns.map { x -> ColorUtils.calculateLuminance(this[x, y]) }
    }
    return luminances.average() > BRIGHT_LUMINANCE
}

private const val BRIGHT_LUMINANCE = 0.55

private val STATUS_BAR_ROWS = 0..4

/** Where the home screen has its date, and the lock screen its clock. */
private val CLOCK_ROWS = 12..28

/** The wallpaper as on the phone: the videos play, once the player has their first frame. */
@Composable
fun WallpaperView(media: Media, adjustment: Adjustment, still: Still?, modifier: Modifier = Modifier) {
    val system = LocalWallpaperSystem.current
    val player = remember { system.createPlayer() }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        if (still != null) Image(still.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (player != null) {
            LaunchedEffect(media, adjustment) { player.show(system.sceneOf(media, adjustment)) }
            LifecycleStartEffect(Unit) {
                player.setVisible(true)
                onStopOrDispose { player.setVisible(false) }
            }
            DisposableEffect(Unit) { onDispose { player.release() } }
            AndroidEmbeddedExternalSurface(Modifier.fillMaxSize(), isOpaque = false) {
                onSurface { surface, width, height ->
                    player.setSurface(surface, width, height)
                    surface.onChanged { newWidth, newHeight -> player.resize(newWidth, newHeight) }
                    surface.onDestroyed { player.setSurface(null) }
                }
            }
        }
    }
}
