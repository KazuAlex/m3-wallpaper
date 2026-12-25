// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.toMutableStateList
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.ui.settings.License
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What fills the screen. Saved with the activity, as JSON. */
@Serializable
sealed interface Page {
    @Serializable
    data object Splash : Page

    /** The three tabs. */
    @Serializable
    data object Home : Page

    /** The files being imported, or optimized again. */
    @Serializable
    data object Optimizing : Page

    /** Picks what a screen shows. */
    @Serializable
    data class Pick(val screen: Screen) : Page

    /** A file, or the playlist it belongs to, on the whole screen. */
    @Serializable
    data class Preview(
        val mediaId: String,
        val playlistId: String? = null,
        /** Which screen to imitate first. */
        val view: Screen = Screen.Home,
        val brightness: Int = 100,
        val blur: Int = 0,
        /** Whether the user is changing the wallpaper of this screen, and not only looking at a file. */
        val isForScreen: Boolean = false
    ) : Page

    @Serializable
    data class PlaylistContent(val id: String) : Page

    /** Picks files of the library for a playlist. */
    @Serializable
    data class AddToPlaylist(val id: String) : Page

    @Serializable
    data object Optimization : Page

    @Serializable
    data object Settings : Page

    @Serializable
    data object About : Page

    /** The changes of each version. */
    @Serializable
    data object Changelog : Page

    @Serializable
    data class LicenseText(val license: License) : Page
}

/** The open pages, each over the one that opened it. */
class Navigator(pages: List<Page>) {
    private val pages = pages.toMutableStateList()

    val current get() = OpenPage(pages.last(), depth = pages.size)

    operator fun contains(shown: OpenPage) = pages.getOrNull(shown.depth - 1) == shown.page

    fun open(page: Page) {
        // A double tap must not open the same page twice.
        if (pages.last() != page) pages += page
    }

    fun back() {
        if (pages.size > 1) pages.removeAt(pages.lastIndex)
    }

    fun replaceAll(vararg opened: Page) {
        pages.clear()
        pages += opened
    }

    companion object {
        val Saver = Saver<Navigator, String>(
            save = { Json.encodeToString(it.pages.toList()) },
            restore = { Navigator(Json.decodeFromString<List<Page>>(it)) }
        )
    }
}

/** A page and its place in the pile. */
data class OpenPage(val page: Page, val depth: Int)
