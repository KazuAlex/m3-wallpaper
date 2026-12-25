// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.system

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.Battery
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.Size
import io.gitlab.kazualex.m3wallpaper.model.outdated
import io.gitlab.kazualex.m3wallpaper.model.redoJob
import io.gitlab.kazualex.m3wallpaper.model.start
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow

/** A phone that only remembers what the screens asked. */
class FakeWallpaperSystem(private val onChange: (StateChange) -> Unit) : WallpaperSystem {
    val calls = mutableListOf<String>()

    override val screen = Size(1080, 2400)
    override var codecs = setOf(Codec.Hevc, Codec.Avc, Codec.WebP)

    override val presence = MutableStateFlow<Presence?>(Presence())
    override val battery = MutableStateFlow(Battery())

    /** Whether the user agrees when Android asks to confirm the wallpaper. */
    var userConfirms = true

    /** The ones that the user picks there. */
    var confirmedScreens = Screen.entries.toSet()

    /** What Android does in its page. */
    val confirmations = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            calls += "confirm"
            if (userConfirms) {
                val screens = presence.value!!.screens + confirmedScreens
                presence.value = Presence(screens, isShared = confirmedScreens.size > 1)
            }
            dispatchResult(requestCode, if (userConfirms) Activity.RESULT_OK else Activity.RESULT_CANCELED, null)
        }
    }

    override suspend fun readPresence() = presence.value!!

    override fun refresh() {
        calls += "refresh"
    }

    override fun confirmation(screen: Screen) = Intent("confirm $screen")

    override fun createPlayer() = null

    override fun fileOf(media: Media) = File("/nowhere", media.file)

    /** The picture of every file. */
    var thumbnail = File("/nowhere")

    override fun thumbnailOf(media: Media) = thumbnail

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
