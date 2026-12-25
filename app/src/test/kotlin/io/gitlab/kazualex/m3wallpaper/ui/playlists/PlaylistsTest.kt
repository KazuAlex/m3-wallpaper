// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.playlists

import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.get
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.FileInfo
import io.gitlab.kazualex.m3wallpaper.model.JobItem
import io.gitlab.kazualex.m3wallpaper.model.OptimizationJob
import io.gitlab.kazualex.m3wallpaper.model.Playlist
import io.gitlab.kazualex.m3wallpaper.model.Rhythm
import io.gitlab.kazualex.m3wallpaper.model.Trigger
import io.gitlab.kazualex.m3wallpaper.model.apply
import io.gitlab.kazualex.m3wallpaper.model.finishItem
import io.gitlab.kazualex.m3wallpaper.model.testMedia
import io.gitlab.kazualex.m3wallpaper.ui.AppRobot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaylistsTest {
    @get:Rule
    val rule = createComposeRule()

    private val library = listOf("a", "b", "c").map { testMedia(it) }
    private val calm = Playlist("calm", "Calm", listOf("a", "b"))

    private fun openTab(vararg playlists: Playlist) =
        AppRobot(rule, AppState(library = library, playlists = playlists.toList()))
            .apply { click(R.string.tab_playlists) }

    private fun openPlaylist(playlist: Playlist = calm) = openTab(playlist).apply { clickOn(playlist.name) }

    private val AppRobot.playlist get() = state.playlists.first()

    private fun AppRobot.clickOn(text: String) {
        rule.onNode(hasText(text, substring = true) and hasClickAction()).performClick()
        rule.mainClock.advanceTimeBy(1_000)
    }

    private fun AppRobot.nameIt(name: String) {
        node(hasSetTextAction()).performTextReplacement(name)
        click(R.string.save)
    }

    @Test
    fun newPlaylist_opensToBeFilled() {
        val app = openTab()
        app.click(R.string.new_playlist)
        app.nameIt("  Evening ")
        assertEquals("Evening", app.playlist.name)
        app.node(hasText(app.string(R.string.playlist_empty))).assertIsDisplayed()

        app.click(R.string.add)
        app.node(hasContentDescription("Name of b", substring = true)).performClick()
        app.clickOn("Add 1 wallpaper")
        assertEquals(listOf("b"), app.playlist.items)
        app.node(hasText("1 added to Evening")).assertIsDisplayed()
        app.node(hasText("Name of b")).assertIsDisplayed()
    }

    @Test
    fun playlistWithoutAName_getsOne() {
        val app = openTab()
        app.click(R.string.new_playlist)
        app.nameIt(" ")
        assertEquals("My playlist", app.playlist.name)
    }

    @Test
    fun card_saysWhatThePlaylistDoes() {
        openTab(calm).node(hasText("2 wallpapers, every 30 min")).assertIsDisplayed()
    }

    @Test
    fun rename_startsFromTheCurrentName() {
        val app = openPlaylist()
        app.click(R.string.rename)
        app.node(hasSetTextAction()).assertTextContains("Calm")
        app.nameIt("Quiet")
        assertEquals("Quiet", app.playlist.name)
    }

    @Test
    fun deletedPlaylist_canBeBroughtBack() {
        val app = openPlaylist()
        app.click(R.string.delete_playlist)
        assertEquals(emptyList<Playlist>(), app.state.playlists)
        app.node(hasText(app.string(R.string.playlists_empty))).assertIsDisplayed()
        app.click(R.string.undo)
        assertEquals(listOf(calm), app.state.playlists)
    }

    @Test
    fun removedFile_canBeBroughtBackToItsPlace() {
        val app = openPlaylist()
        app.click(app.string(R.string.remove_media, "Name of a"))
        assertEquals(listOf("b"), app.playlist.items)
        assertEquals("still in the library", library, app.state.library)
        app.click(R.string.undo)
        assertEquals(listOf("a", "b"), app.playlist.items)
    }

    @Test
    fun files_areReorderedByDragging() {
        val app = openPlaylist(calm.copy(items = listOf("a", "b", "c")))
        app.node(hasScrollAction()).performScrollToIndex(6)
        val handle = app.node(hasContentDescription(app.string(R.string.move_media, "Name of a")))
        handle.performTouchInput { down(center) }
        // One move for each frame, far enough to go past the end of the list.
        repeat(20) { handle.performTouchInput { moveBy(Offset(0f, 30f)) } }
        handle.performTouchInput { up() }
        assertEquals("two places lower", listOf("b", "c", "a"), app.playlist.items)
    }

    @Test
    fun files_areReorderedWithoutDragging() {
        val app = openPlaylist()
        val handle = app.node(hasContentDescription(app.string(R.string.move_media, "Name of b")))
        val actions = handle.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        rule.runOnUiThread { assertTrue(actions.first { it.label == app.string(R.string.move_up) }.action()) }
        assertEquals(listOf("b", "a"), app.playlist.items)
    }

    @Test
    fun rhythm_isTheOneOfThePlaylistOrTheDefaultOne() {
        val app = openPlaylist()
        app.clickOn(app.string(R.string.change_wallpaper))
        app.clickOn(app.string(R.string.unlock_text))
        assertEquals(Rhythm(Trigger.Unlock), app.playlist.rhythm)

        app.clickOn("Timer")
        rule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(6f, 0f..13f, 0)))
            .performSemanticsAction(SemanticsActions.SetProgress) { setProgress -> setProgress(8f) }
        assertEquals(Rhythm(Trigger.Timer, 60), app.playlist.rhythm)
        assertEquals("the default one is another setting", Rhythm(), app.state.rhythm)

        app.clickOn(app.string(R.string.default_rhythm))
        assertNull(app.playlist.rhythm)
    }

    @Test
    fun selectionOfTheLibrary_isAddedToAPlaylist() {
        val app = openTab(calm).apply { click(R.string.tab_library) }
        app.click(R.string.select)
        listOf("a", "c").forEach { app.node(hasContentDescription("Name of $it", substring = true)).performClick() }
        app.click(R.string.add_to_playlist)
        app.clickOn("Calm")
        assertEquals(listOf("a", "b", "c"), app.playlist.items)
        app.node(hasText("1 added to Calm")).assertIsDisplayed()
        app.click(R.string.undo)
        assertEquals(listOf("a", "b"), app.playlist.items)
    }

    @Test
    fun import_canBecomeAPlaylist() {
        val job = OptimizationJob(listOf(JobItem("a", "content://a")))
        val app = AppRobot(rule, AppState(job = job))
        app.click(R.string.tab_library)
        app.click(R.string.import_media)
        app.click(R.string.import_folder)
        app.change { finishItem(0, testMedia("a"), FileInfo("JPEG", 4_000_000)) }
        app.click(R.string.create_playlist)
        app.nameIt("Space")
        assertEquals(listOf("a"), app.playlist.items)
        assertNull(app.state.job)
        app.node(hasText("Name of a")).assertIsDisplayed()
    }
}
