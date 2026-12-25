// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.system

import android.net.Uri
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.Size
import io.gitlab.kazualex.m3wallpaper.model.outdated
import io.gitlab.kazualex.m3wallpaper.model.redoJob
import io.gitlab.kazualex.m3wallpaper.model.start
import java.io.File

/** A phone that only remembers what the screens asked. */
class FakeWallpaperSystem(private val onChange: (StateChange) -> Unit) : WallpaperSystem {
    val calls = mutableListOf<String>()

    override val screen = Size(1080, 2400)
    override var codecs = setOf(Codec.Hevc, Codec.Avc, Codec.WebP)

    override fun fileOf(media: Media) = File("/nowhere", media.file)

    override fun thumbnailOf(media: Media) = File("/nowhere", media.file)

    override fun importFiles(uris: List<Uri>) {
        calls += "import"
    }

    override fun importFolder(folder: Uri) {
        calls += "import $folder"
    }

    override fun redo() {
        calls += "redo"
        onChange { start(redoJob(outdated)) }
    }

    override fun forgetDeletedFiles() {
        calls += "forget"
    }
}
