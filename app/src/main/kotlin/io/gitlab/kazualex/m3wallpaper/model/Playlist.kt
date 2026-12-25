// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

/** What makes a playlist show its next wallpaper. */
enum class Trigger { Timer, Unlock, DoubleTap }

/** The [minutes] only matter for the timer. They are kept to find them again after trying another trigger. */
@Serializable
data class Rhythm(val trigger: Trigger = Trigger.Timer, val minutes: Int = 30)

/** The times that the user can choose from, in minutes. */
val TIMER_MINUTES = listOf(1, 2, 5, 10, 15, 20, 30, 45, 60, 120, 180, 360, 720, 1440)

const val LONGEST_NAME = 40

/** Files of the library shown one after the other. */
@Serializable
data class Playlist(
    val id: String,
    val name: String,
    /** The ids of its files, each one only once. */
    val items: List<String> = emptyList(),
    /** Null to follow the default one. */
    val rhythm: Rhythm? = null,
    val shuffle: Boolean = false
)

fun AppState.rhythmOf(playlist: Playlist) = playlist.rhythm ?: rhythm

/** The files of a playlist, in its order. */
fun AppState.mediaOf(playlist: Playlist) = playlist.items.mapNotNull(::media)

fun AppState.addPlaylist(playlist: Playlist) = copy(playlists = playlists + playlist)

fun AppState.changePlaylist(id: String, change: Playlist.() -> Playlist) =
    copy(playlists = playlists.map { if (it.id == id) it.change() else it })

fun AppState.addToPlaylist(id: String, media: Collection<String>) =
    changePlaylist(id) { copy(items = (items + media).distinct()) }

fun AppState.removeFromPlaylist(id: String, media: Collection<String>) =
    changePlaylist(id) { copy(items = items - media.toSet()) }.repairWallpapers()

fun AppState.deletePlaylist(id: String) = copy(playlists = playlists.filter { it.id != id }).repairWallpapers()
