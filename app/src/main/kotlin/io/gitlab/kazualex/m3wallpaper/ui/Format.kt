// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import java.util.Locale

/** Like "1.2 MB", in the user's language. */
@Composable
fun fileSize(bytes: Long): String {
    // Read again when the language changes.
    LocalConfiguration.current
    return Formatter.formatShortFileSize(LocalContext.current, bytes)
}

/** Like "1:05". Null for a picture. */
val Media.durationText: String?
    get() {
        if (kind != MediaKind.Video) return null
        val seconds = (durationMillis + 500) / 1000
        return "%d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60)
    }
