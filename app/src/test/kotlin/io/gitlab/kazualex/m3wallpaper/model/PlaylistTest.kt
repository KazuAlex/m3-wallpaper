// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistTest {
    private val calm = Playlist("calm", "Calm", listOf("a", "b"))
    private val state = AppState(library = listOf("a", "b", "c").map { testMedia(it) }, playlists = listOf(calm))

    @Test
    fun rhythm_isTheDefaultOneUnlessThePlaylistHasItsOwn() {
        val state = state.copy(rhythm = Rhythm(minutes = 60))
        assertEquals(Rhythm(minutes = 60), state.rhythmOf(calm))
        assertEquals(Rhythm(Trigger.Unlock), state.rhythmOf(calm.copy(rhythm = Rhythm(Trigger.Unlock))))
        assertTrue("the default can be picked", Rhythm().minutes in TIMER_MINUTES)
    }

    @Test
    fun eachFile_isOnlyOnceInAPlaylist() {
        val added = state.addToPlaylist("calm", listOf("b", "c"))
        assertEquals(listOf("a", "b", "c"), added.playlist("calm")!!.items)
        assertEquals(listOf("b"), added.removeFromPlaylist("calm", listOf("a", "c")).playlist("calm")!!.items)
    }

    @Test
    fun deletedFiles_leaveThePlaylists() {
        val deleted = state.delete(setOf("a"))
        assertEquals(listOf("b"), deleted.playlist("calm")!!.items)
        assertEquals(state, deleted.undelete(state))
    }

    @Test
    fun undoneDeletion_keepsWhatChangedSince() {
        val night = Playlist("night", "Night", listOf("c"))
        val since = state.deletePlaylist("calm").addPlaylist(night)
        assertEquals(listOf(calm, night), since.undelete(state).playlists)

        val renamed = state.delete(setOf("a")).changePlaylist("calm") { copy(name = "Quiet", items = items + "c") }
        assertEquals(calm.copy(name = "Quiet", items = listOf("a", "b", "c")), renamed.undelete(state).playlist("calm"))
    }
}
