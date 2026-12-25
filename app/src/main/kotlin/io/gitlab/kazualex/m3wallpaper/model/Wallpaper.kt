// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

import kotlin.random.Random
import kotlinx.serialization.Serializable

enum class Screen { Home, Lock }

/** In percents. The picture is as it was imported with the default values. */
@Serializable
data class Adjustment(val brightness: Int = 100, val blur: Int = 0) {
    companion object {
        val BRIGHTNESS = 40..160
        val BLUR = 0..100
        const val STEP = 5
    }
}

/** What a screen shows. */
@Serializable
data class Wallpaper(
    /** The file shown now. */
    val mediaId: String,
    /** The playlist it comes from, if any. */
    val playlistId: String? = null,
    val adjustment: Adjustment = Adjustment(),
    /** Since when the file is shown, for the timer of the playlist. */
    val changedAt: Long = 0,
    /** Whether the user stopped the playlist on this file. */
    val isHeld: Boolean = false
)

/** The screen whose wallpaper this one shows: the other one when they are the same, or when it has none of its own. */
fun AppState.sourceOf(screen: Screen): Screen {
    val wanted = if (isSame) Screen.Home else screen
    return if (wanted in wallpapers) wanted else Screen.entries.first { it != wanted }
}

fun AppState.wallpaperOn(screen: Screen) = wallpapers[sourceOf(screen)]

/** The playlist of a wallpaper, if it comes from one. */
fun AppState.playlistOf(wallpaper: Wallpaper) = wallpaper.playlistId?.let(::playlist)

/** Shows a wallpaper on a [screen], or on both when it is null. */
fun AppState.apply(wallpaper: Wallpaper, screen: Screen?) = when (screen) {
    null -> copy(wallpapers = mapOf(Screen.Home to wallpaper), isSame = true)
    else -> split().run { copy(wallpapers = wallpapers + (screen to wallpaper)) }
}

/** Shows the wallpaper of the home screen on both, or lets each one have its own from now on. */
fun AppState.setSame(isSame: Boolean) = when {
    !isSame -> split()

    else -> copy(
        wallpapers = wallpapers[sourceOf(Screen.Home)]?.let {
            mapOf(Screen.Home to it)
        }.orEmpty(),
        isSame = true
    )
}

private fun AppState.split() = if (isSame) {
    copy(
        wallpapers = wallpapers + (Screen.Lock to wallpapers.getValue(Screen.Home)),
        isSame = false
    )
} else {
    this
}

private fun AppState.change(screen: Screen, change: Wallpaper.() -> Wallpaper): AppState {
    val source = sourceOf(screen)
    val wallpaper = wallpapers[source] ?: return this
    return copy(wallpapers = wallpapers + (source to wallpaper.change()))
}

/** Goes to the next file of the playlist, or to another one at random. */
fun AppState.next(screen: Screen, now: Long, random: Random = Random): AppState = change(screen) {
    val playlist = playlistOf(this) ?: return@change this
    val others = playlist.items - mediaId
    val next = when {
        others.isEmpty() -> mediaId
        playlist.shuffle -> others.random(random)
        else -> playlist.items.run { get((indexOf(mediaId) + 1) % size) }
    }
    copy(mediaId = next, changedAt = now)
}

/** Stops the playlist on the current file, or lets it go on. */
fun AppState.hold(screen: Screen, isHeld: Boolean, now: Long) =
    change(screen) { copy(isHeld = isHeld, changedAt = if (isHeld) changedAt else now) }

/** When the timer of a playlist shows the next file. Null without a timer. */
fun AppState.nextChangeOf(wallpaper: Wallpaper): Long? {
    val playlist = playlistOf(wallpaper) ?: return null
    val rhythm = rhythmOf(playlist)
    if (wallpaper.isHeld || rhythm.trigger != Trigger.Timer || playlist.items.size < 2) return null
    return wallpaper.changedAt + rhythm.minutes * 60_000L
}

/** Moves on the playlists whose time has come. Only by one file, even after a long time without showing them. */
fun AppState.advance(now: Long, random: Random = Random) = wallpapers.keys.fold(this) { state, screen ->
    val wallpaper = state.wallpapers.getValue(screen)
    val due = state.nextChangeOf(wallpaper)
    when {
        due == null -> state

        // The clock of the phone went back.
        wallpaper.changedAt > now -> state.change(screen) { copy(changedAt = now) }

        now >= due -> state.next(screen, now, random)

        else -> state
    }
}

/** Android may run the wallpaper twice, once for each screen. Both then tell about the same unlock. */
private const val SAME_TRIGGER_MILLIS = 1_000L

/** Moves on the playlists that wait for this [trigger]. A double tap is only for the home screen. */
fun AppState.advance(trigger: Trigger, now: Long, random: Random = Random): AppState {
    val screens = if (trigger == Trigger.DoubleTap) setOf(sourceOf(Screen.Home)) else wallpapers.keys
    return screens.fold(this) { state, screen ->
        val wallpaper = state.wallpapers[screen]
        val playlist = wallpaper?.let(state::playlistOf)
        val isWaiting = playlist != null && !wallpaper.isHeld && state.rhythmOf(playlist).trigger == trigger &&
            now - wallpaper.changedAt !in 0..<SAME_TRIGGER_MILLIS
        if (isWaiting) state.next(screen, now, random) else state
    }
}

/** Changes the rhythm of a playlist, or the default one without [playlistId]. The timers concerned start again. */
fun AppState.setRhythm(playlistId: String?, rhythm: Rhythm?, now: Long): AppState {
    val changed = if (playlistId == null) {
        copy(rhythm = rhythm ?: this.rhythm)
    } else {
        changePlaylist(playlistId) { copy(rhythm = rhythm) }
    }
    return changed.copy(
        wallpapers = wallpapers.mapValues { (_, wallpaper) ->
            val old = playlistOf(wallpaper)?.let { rhythmOf(it) }
            val new = changed.playlistOf(wallpaper)?.let { changed.rhythmOf(it) }
            if (old == new) wallpaper else wallpaper.copy(changedAt = now)
        }
    )
}

/** After files or playlists were taken out, the wallpapers only show what is left. */
internal fun AppState.repairWallpapers(): AppState {
    val repaired = wallpapers.mapNotNull { (screen, wallpaper) ->
        val items = playlistOf(wallpaper)?.items.orEmpty()
        val fixed = when {
            items.isEmpty() -> wallpaper.copy(playlistId = null)
            wallpaper.mediaId in items -> wallpaper
            else -> wallpaper.copy(mediaId = items.first())
        }
        if (media(fixed.mediaId) == null) null else screen to fixed
    }.toMap()
    return copy(wallpapers = repaired, isSame = isSame && Screen.Home in repaired)
}

/** Whether one of the [visible] screens shows something that plays. */
fun AppState.hasMotion(visible: Set<Screen>) = visible.any { screen ->
    wallpaperOn(screen)?.let { media(it.mediaId) }?.let { it.kind != MediaKind.Image } == true
}

/** The screens, among the [visible] ones, that show this file on its own. */
fun AppState.screensOfMedia(id: String, visible: Set<Screen>) =
    visible.filter { screen -> wallpaperOn(screen)?.let { it.playlistId == null && it.mediaId == id } == true }.toSet()

fun AppState.screensOfPlaylist(id: String, visible: Set<Screen>) =
    visible.filter { wallpaperOn(it)?.playlistId == id }.toSet()

/** Whether a screen would have nothing left to show without these files. */
fun AppState.needs(media: Set<String>, visible: Set<Screen>) = visible.any { screen ->
    val wallpaper = wallpaperOn(screen) ?: return@any false
    val items = playlistOf(wallpaper)?.items ?: listOf(wallpaper.mediaId)
    media.containsAll(items)
}
