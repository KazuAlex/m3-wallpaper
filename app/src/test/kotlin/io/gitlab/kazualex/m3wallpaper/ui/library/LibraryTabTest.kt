// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.library

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.apply
import io.gitlab.kazualex.m3wallpaper.model.delete
import io.gitlab.kazualex.m3wallpaper.model.testMedia
import io.gitlab.kazualex.m3wallpaper.ui.AppRobot
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryTabTest {
    @get:Rule
    val rule = createComposeRule()

    private val library =
        listOf(testMedia("a"), testMedia("b", MediaKind.Animated), testMedia("c", MediaKind.Video))

    private fun openLibrary(state: AppState = AppState(library = library)) =
        AppRobot(rule, state).apply { click(R.string.tab_library) }

    private fun AppRobot.tile(id: String) = node(hasContentDescription("Name of $id", substring = true))

    @Test
    fun emptyLibrary_saysWhatToImport() {
        val app = openLibrary(AppState())
        app.node(hasText(app.string(R.string.library_empty))).assertIsDisplayed()
        app.node(hasContentDescription(app.string(R.string.select))).assertDoesNotExist()
    }

    @Test
    fun filters_keepOneKind() {
        val app = openLibrary()
        app.node(hasText("3 items", substring = true)).assertIsDisplayed()
        app.click(R.string.filter_videos)
        app.tile("a").assertDoesNotExist()
        app.tile("c").assertIsDisplayed()
        app.node(hasText("1:05")).assertExists()
        app.click(R.string.filter_all)
        app.tile("a").assertIsDisplayed()
    }

    @Test
    fun deletion_canBeUndone() {
        val app = openLibrary()
        app.tile("a").performTouchInput { longClick() }
        app.tile("c").performClick()
        app.node(hasText("2 selected")).assertIsDisplayed()
        app.click(R.string.delete)
        assertEquals(listOf("b"), app.state.library.map { it.id })
        app.node(hasText("2 items deleted")).assertIsDisplayed()

        app.click(R.string.undo)
        assertEquals(library, app.state.library)
        assertEquals("the files are still needed", emptyList<String>(), app.system.calls)
    }

    @Test
    fun deletedFiles_areForgottenOnceItIsTooLateToUndo() {
        val app = openLibrary()
        app.click(R.string.select)
        app.tile("a").performClick()
        app.click(R.string.delete)
        rule.mainClock.advanceTimeBy(15_000)
        assertEquals(listOf("forget"), app.system.calls)
    }

    @Test
    fun back_leavesTheSelectionFirst() {
        val app = openLibrary()
        app.click(R.string.select)
        app.node(hasText(app.string(R.string.tab_playlists))).assertDoesNotExist()
        app.click(R.string.cancel)
        app.button(app.string(R.string.tab_library)).assertIsSelected()
    }
}
