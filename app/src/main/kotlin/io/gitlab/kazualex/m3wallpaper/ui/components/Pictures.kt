// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.core.graphics.get
import androidx.core.net.toUri
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.system.LocalWallpaperSystem
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Of the pictures already read, up to an eighth of the memory of the app. */
private val cache = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 8192).toInt()) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 / 1024
}

/** The small picture of a file of the library, cut to fill its place. */
@Composable
fun MediaPicture(media: Media?, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val system = LocalWallpaperSystem.current
    Picture(media?.file, contentDescription, modifier) {
        BitmapFactory.decodeFile(system.thumbnailOf(media!!).path)
    }
}

/** The small picture that the phone has for a file that is not in the library yet. */
@Composable
fun OriginalPicture(uri: String, modifier: Modifier = Modifier) {
    val resolver = LocalContext.current.contentResolver
    Picture(uri, contentDescription = null, modifier) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            resolver.loadThumbnail(uri.toUri(), Size(ORIGINAL_WIDTH, ORIGINAL_WIDTH * 2), null)
        } else {
            null
        }
    }
}

private const val ORIGINAL_WIDTH = 160

@Composable
private fun Picture(key: String?, contentDescription: String?, modifier: Modifier = Modifier, load: () -> Bitmap?) {
    val currentLoad by rememberUpdatedState(load)
    val picture by produceState(key?.let(cache::get), key) {
        value = key?.let {
            cache.get(it) ?: withContext(Dispatchers.IO) {
                try {
                    currentLoad()?.asImageBitmap()?.also { image -> cache.put(it, image) }
                } catch (_: IOException) {
                    // Without a picture, its place stays empty.
                    null
                } catch (_: RuntimeException) {
                    null
                }
            }
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        picture?.let {
            Image(it, contentDescription, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}
