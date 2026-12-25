// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

import kotlin.random.Random
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperTest {
    private val now = 1_000_000_000L
    private val calm = Playlist("calm", "Calm", listOf("a", "b", "c"))
    private val library = listOf("a", "b", "c", "d").map { testMedia(it) }
    private val calmWallpaper = Wallpaper("a", playlistId = "calm", changedAt = now)

    /** The playlist on the home screen, a file on the other one. */
    private val state = AppState(library = library, playlists = listOf(calm))
        .apply(calmWallpaper, Screen.Home)
        .apply(Wallpaper("d"), Screen.Lock)

    private fun AppState.shown(screen: Screen) = wallpaperOn(screen)?.mediaId

    private fun minutes(count: Int) = count * 60_000L

    @Test
    fun screens_haveTheirOwnWallpaper() {
        assertEquals("a", state.shown(Screen.Home))
        assertEquals("d", state.shown(Screen.Lock))
        assertNull(AppState().wallpaperOn(Screen.Home))
    }

    @Test
    fun screenWithoutItsOwn_showsTheOther() {
        val home = AppState(library = library).apply(Wallpaper("a"), Screen.Home)
        assertEquals("a", home.shown(Screen.Lock))
        assertEquals("d", AppState(library = library).apply(Wallpaper("d"), Screen.Lock).shown(Screen.Home))
    }

    @Test
    fun sameWallpaper_isTheOneOfTheHomeScreen() {
        val same = state.setSame(true)
        assertEquals("a", same.shown(Screen.Lock))
        assertEquals("changes for both", "b", same.next(Screen.Lock, now).shown(Screen.Home))

        val split = same.setSame(false).next(Screen.Home, now)
        assertEquals(listOf("b", "a"), Screen.entries.map { split.shown(it) })
        assertEquals(AppState().copy(isSame = true), AppState().setSame(true))
    }

    @Test
    fun applyingToOneScreen_splitsThem() {
        val both = state.apply(Wallpaper("b"), null)
        assertTrue(both.isSame)
        val lock = both.apply(Wallpaper("c"), Screen.Lock)
        assertEquals(listOf("b", "c"), Screen.entries.map { lock.shown(it) })
    }

    @Test
    fun next_goesAroundThePlaylist() {
        val shown = generateSequence(state) { it.next(Screen.Home, now) }.take(5).map { it.shown(Screen.Home) }
        assertEquals(listOf("a", "b", "c", "a", "b"), shown.toList())
        assertEquals("a single file stays", state, state.next(Screen.Lock, now))
    }

    @Test
    fun shuffle_neverShowsTheSameTwiceInARow() {
        val shuffled = state.changePlaylist("calm") { copy(shuffle = true) }
        val random = Random(1)
        val shown = generateSequence(shuffled) { it.next(Screen.Home, now, random) }.take(200)
            .map { it.shown(Screen.Home) }.toList()
        assertTrue(shown.zipWithNext().none { (one, other) -> one == other })
        assertEquals(calm.items.toSet(), shown.toSet())
    }

    @Test
    fun timer_movesOnOnceItsTimeHasCome() {
        assertEquals(state, state.advance(now + minutes(30) - 1))
        val next = state.advance(now + minutes(30))
        assertEquals("b", next.shown(Screen.Home))
        assertEquals(now + minutes(60), next.nextChangeOf(next.wallpaperOn(Screen.Home)!!))
        assertEquals(
            "only one file after days without a look",
            "b",
            state.advance(now + minutes(9_999)).shown(Screen.Home)
        )
    }

    @Test
    fun timer_startsAgainWhenTheClockGoesBack() {
        val back = state.advance(now - minutes(500))
        assertEquals("a", back.shown(Screen.Home))
        assertEquals("b", back.advance(now - minutes(470)).shown(Screen.Home))
    }

    @Test
    fun heldPlaylist_waitsForTheUser() {
        val held = state.hold(Screen.Home, true, now)
        assertEquals(held, held.advance(now + minutes(90)))
        assertEquals("the button still works", "b", held.next(Screen.Home, now).shown(Screen.Home))
        val resumed = held.hold(Screen.Home, false, now + minutes(90))
        assertEquals("a", resumed.advance(now + minutes(100)).shown(Screen.Home))
        assertEquals("b", resumed.advance(now + minutes(120)).shown(Screen.Home))
    }

    @Test
    fun playlistOfOneFile_hasNothingToWaitFor() {
        val one = state.removeFromPlaylist("calm", listOf("b", "c"))
        assertNull(one.nextChangeOf(one.wallpaperOn(Screen.Home)!!))
    }

    @Test
    fun triggers_moveOnlyThePlaylistsThatWaitForThem() {
        val later = now + minutes(1)
        val unlock = state.setRhythm("calm", Rhythm(Trigger.Unlock), now)
        assertEquals(unlock, unlock.advance(now + minutes(90)))
        assertEquals("b", unlock.advance(Trigger.Unlock, later).shown(Screen.Home))
        assertEquals(unlock, unlock.advance(Trigger.DoubleTap, later))
        assertEquals(state, state.advance(Trigger.Unlock, later))

        val tap = AppState(library = library, playlists = listOf(calm), rhythm = Rhythm(Trigger.DoubleTap))
            .apply(calmWallpaper, Screen.Home).apply(calmWallpaper, Screen.Lock).advance(Trigger.DoubleTap, later)
        assertEquals("only the home screen", listOf("b", "a"), Screen.entries.map { tap.shown(it) })
        val same = tap.apply(calmWallpaper, null).advance(Trigger.DoubleTap, later)
        assertEquals("b", same.shown(Screen.Lock))
    }

    @Test
    fun sameUnlockToldTwice_countsOnce() {
        val later = now + minutes(1)
        val unlocked = state.setRhythm("calm", Rhythm(Trigger.Unlock), now).advance(Trigger.Unlock, later)
        assertEquals("b", unlocked.advance(Trigger.Unlock, later + 50).shown(Screen.Home))
        assertEquals("c", unlocked.advance(Trigger.Unlock, later + 5_000).shown(Screen.Home))
    }

    @Test
    fun newRhythm_startsTheTimerAgain() {
        val later = now + minutes(20)
        val faster = state.setRhythm(null, Rhythm(minutes = 10), later)
        assertEquals("a", faster.advance(later).shown(Screen.Home))
        assertEquals("b", faster.advance(later + minutes(10)).shown(Screen.Home))

        val own = state.setRhythm("calm", Rhythm(minutes = 60), now)
        assertEquals("not its rhythm", own.wallpapers, own.setRhythm(null, Rhythm(minutes = 1), later).wallpapers)
    }

    @Test
    fun wallpapers_onlyShowWhatIsLeft() {
        assertEquals("b", state.delete(setOf("a")).shown(Screen.Home))
        assertEquals("b", state.removeFromPlaylist("calm", listOf("a")).shown(Screen.Home))
        val alone = state.deletePlaylist("calm").wallpaperOn(Screen.Home)!!
        assertEquals("the last file stays", Wallpaper("a", changedAt = now), alone)
        assertEquals("nothing of its own any more", "a", state.delete(setOf("d")).shown(Screen.Lock))
        assertEquals(emptyMap<Screen, Wallpaper>(), state.setSame(true).delete(setOf("a", "b", "c")).wallpapers)
    }

    @Test
    fun usedFiles_areThoseOfTheVisibleScreens() {
        val both = Screen.entries.toSet()
        assertEquals(setOf(Screen.Lock), state.screensOfMedia("d", both))
        assertEquals("shown by its playlist", emptySet<Screen>(), state.screensOfMedia("a", both))
        assertEquals(setOf(Screen.Home), state.screensOfPlaylist("calm", both))
        assertEquals(both, state.setSame(true).screensOfPlaylist("calm", both))

        assertTrue(state.needs(setOf("d"), both))
        assertFalse("another app is on that screen", state.needs(setOf("d"), setOf(Screen.Home)))
        assertFalse("the playlist goes on", state.needs(setOf("a", "b"), both))
        assertTrue(state.needs(setOf("a", "b", "c"), both))
    }

    @Test
    fun videos_stopWhenTheBatteryIsLow() {
        val rules = BatteryRules(limit = 20)
        assertFalse(rules.pauses(Battery(20)))
        assertTrue(rules.pauses(Battery(19)))
        assertFalse(rules.copy(pausesWhenLow = false).pauses(Battery(1)))
        assertTrue(rules.pauses(Battery(90, isSaving = true)))
        assertFalse(rules.copy(pausesInSaver = false).pauses(Battery(90, isSaving = true)))
    }
}
