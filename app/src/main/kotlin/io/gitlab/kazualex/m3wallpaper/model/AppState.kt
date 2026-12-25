// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

import kotlinx.serialization.Serializable

/** Also the color of the app icon and of the launch screen. */
val DEFAULT_COLOR = ThemeColor.Indigo

/** Everything the app remembers. The screens are all derived from it. */
@Serializable
data class AppState(
    val look: Look = Look.System,
    val color: ThemeColor = DEFAULT_COLOR,
    val library: List<Media> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    /** Of the playlists without their own. */
    val rhythm: Rhythm = Rhythm(),
    /** What each screen shows. Only the home screen has one when both show the same. */
    val wallpapers: Map<Screen, Wallpaper> = emptyMap(),
    val isSame: Boolean = false,
    val battery: BatteryRules = BatteryRules(),
    val optimization: Optimization = Optimization(),
    val job: OptimizationJob? = null,
    /** The last version of the app whose changes were shown. */
    val seenVersion: String? = null
) {
    fun media(id: String) = library.find { it.id == id }

    fun playlist(id: String) = playlists.find { it.id == id }
}

enum class Look { Light, Dark, System }

enum class ThemeColor {
    Red,
    Pink,
    Purple,
    DeepPurple,
    Indigo,
    Blue,
    Cyan,
    Teal,
    Green,
    LightGreen,
    Amber,
    DeepOrange
}
