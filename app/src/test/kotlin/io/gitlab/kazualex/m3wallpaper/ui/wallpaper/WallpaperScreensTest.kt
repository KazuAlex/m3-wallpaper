// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.wallpaper

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.media.blur
import io.gitlab.kazualex.m3wallpaper.model.Adjustment
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Battery
import io.gitlab.kazualex.m3wallpaper.model.BatteryRules
import io.gitlab.kazualex.m3wallpaper.model.Look
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Playlist
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.Wallpaper
import io.gitlab.kazualex.m3wallpaper.model.apply
import io.gitlab.kazualex.m3wallpaper.model.delete
import io.gitlab.kazualex.m3wallpaper.model.testMedia
import io.gitlab.kazualex.m3wallpaper.model.wallpaperOn
import io.gitlab.kazualex.m3wallpaper.system.OtherWallpaper
import io.gitlab.kazualex.m3wallpaper.system.Presence
import io.gitlab.kazualex.m3wallpaper.ui.AppRobot
import java.io.File
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WallpaperScreensTest {
    @get:Rule
    val rule = createComposeRule()

    private val library = listOf("Dunes", "Peaks", "Waves", "Bokeh").map { testMedia(it) }
    private val evening = Playlist("evening", "Evening", listOf("Dunes", "Peaks", "Waves"))
    private val empty = AppState(library = library, playlists = listOf(evening))
    private val shown = empty
        .apply(Wallpaper("Dunes", "evening", changedAt = System.currentTimeMillis()), Screen.Home)
        .apply(Wallpaper("Bokeh"), Screen.Lock)

    private fun robot(state: AppState = shown, visible: Set<Screen> = Screen.entries.toSet()) =
        AppRobot(rule, state).apply {
            system.presence.value = Presence(visible)
            rule.mainClock.advanceTimeBy(1_000)
        }

    private fun AppRobot.isShown(text: String) = node(hasText(text, substring = true)).assertExists()

    /** The preview behind the sheet has buttons with the same names. */
    private fun AppRobot.pickInSheet(id: Int) {
        rule.onAllNodes((hasText(string(id)) or hasContentDescription(string(id))) and hasClickAction()).onLast()
            .performClick()
        rule.mainClock.advanceTimeBy(1_000)
    }

    private val AppRobot.shownFiles get() = Screen.entries.map { state.wallpapers[it]?.mediaId }

    private fun AppRobot.openMedia(name: String) {
        click(R.string.tab_library)
        clickMedia(name)
        click(R.string.set_wallpaper)
    }

    @Test
    fun firstWallpaper_isOnlyAskedByAndroid() {
        val robot = robot(empty, visible = emptySet())
        robot.openMedia("Peaks")
        assertEquals(1, robot.system.calls.count { it == "confirm" })
        assertTrue(robot.state.isSame)
        assertEquals("Peaks", robot.state.wallpaperOn(Screen.Lock)?.mediaId)
        robot.isShown(robot.string(R.string.both_screens_updated))
        robot.isShown("Peaks")
    }

    @Test
    fun wallpaperNotConfirmed_changesNothing() {
        val robot = robot(empty, visible = emptySet())
        robot.system.userConfirms = false
        robot.openMedia("Peaks")
        assertTrue("confirm" in robot.system.calls)
        assertEquals(empty.wallpapers, robot.state.wallpapers)
        robot.node(hasText(robot.string(R.string.both_screens_updated))).assertDoesNotExist()
    }

    @Test
    fun screenPickedInThePageOfAndroid_isTheOnlyOneUpdated() {
        val robot = robot(empty, visible = emptySet())
        robot.system.confirmedScreens = setOf(Screen.Home)
        robot.openMedia("Peaks")
        assertEquals(listOf("Peaks", null), robot.shownFiles)
        robot.isShown(robot.string(R.string.home_screen_updated))
    }

    @Test
    fun screenThatShowsTheApp_isUpdatedWithoutAndroid() {
        val robot = robot(visible = setOf(Screen.Home))
        robot.openMedia("Peaks")
        robot.node(hasText(robot.string(R.string.both_screens))).assertDoesNotExist()
        robot.pickInSheet(R.string.home_screen)
        assertFalse("confirm" in robot.system.calls)
        assertEquals(listOf("Peaks", "Bokeh"), robot.shownFiles)
    }

    @Test
    fun otherScreens_arePickedInThePageOfAndroid() {
        val picks = mapOf(
            setOf(Screen.Home) to listOf("Peaks", "Bokeh"),
            setOf(Screen.Lock) to listOf("Dunes", "Peaks"),
            Screen.entries.toSet() to listOf("Peaks", null)
        )
        val robot = robot(visible = setOf(Screen.Home))
        picks.forEach { (picked, files) ->
            robot.system.confirmedScreens = picked
            robot.system.presence.value = Presence(setOf(Screen.Home))
            robot.change { shown }
            robot.openMedia("Peaks")
            robot.click(robot.string(R.string.other_screens))
            assertEquals("$picked", files, robot.shownFiles)
            assertEquals(picked.size > 1, robot.state.isSame)
            // The message covers the button for a moment.
            rule.mainClock.advanceTimeBy(10_000)
        }
    }

    @Test
    fun lockScreenOfAnotherApp_isLeftToAndroid() {
        val robot = robot(visible = setOf(Screen.Home))
        robot.system.confirmedScreens = setOf(Screen.Lock)
        robot.click(R.string.lock_screen)
        robot.scrollAndClick(robot.string(R.string.change))
        robot.clickMedia("Waves")
        robot.click(R.string.set_wallpaper)
        assertEquals(listOf("Dunes", "Waves"), robot.shownFiles)
        robot.isShown(robot.string(R.string.lock_screen_updated))
    }

    @Test
    fun otherWallpaper_isPickedForTheChosenScreen() {
        val robot = robot()
        robot.click(R.string.lock_screen)
        robot.isShown("Bokeh")
        robot.scrollAndClick(robot.string(R.string.change))
        robot.clickMedia("Waves")
        robot.click(R.string.set_wallpaper)
        robot.pickInSheet(R.string.lock_screen)
        assertFalse("already confirmed", "confirm" in robot.system.calls)
        assertEquals(
            listOf("Dunes", "Waves"),
            Screen.entries.map { robot.state.wallpaperOn(it)?.mediaId }
        )
        robot.isShown(robot.string(R.string.lock_screen_updated))
    }

    @Test
    fun playlist_goesOnAndStops() {
        val robot = robot()
        robot.isShown("Evening")
        robot.isShown(robot.string(R.string.next_in_minutes, 30))
        robot.scrollAndClick(robot.string(R.string.next_wallpaper))
        assertEquals("Peaks", robot.state.wallpaperOn(Screen.Home)?.mediaId)
        robot.click(R.string.stop_changing)
        assertTrue(robot.state.wallpaperOn(Screen.Home)!!.isHeld)
        robot.isShown(robot.string(R.string.on_hold))
        robot.click(R.string.resume_changing)
        assertFalse(robot.state.wallpaperOn(Screen.Home)!!.isHeld)
    }

    @Test
    fun adjustments_areKeptWithTheWallpaper() {
        val robot = robot()
        robot.click(R.string.lock_screen)
        robot.scrollAndClick(robot.string(R.string.adjust))
        listOf(R.string.brightness to 60f, R.string.blur to 35f).forEach { (name, value) ->
            rule.onNode(hasContentDescription(robot.string(name)) and hasProgressBarRangeInfoAction())
                .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
                    assertTrue(setProgress(value))
                }
        }
        rule.mainClock.advanceTimeBy(1_000)
        robot.click(R.string.set_wallpaper)
        robot.pickInSheet(R.string.lock_screen)
        assertEquals(Adjustment(60, 35), robot.state.wallpaperOn(Screen.Lock)?.adjustment)
        assertEquals(Adjustment(), robot.state.wallpaperOn(Screen.Home)?.adjustment)
    }

    @Test
    fun statusBarOfThePreview_isReadableOnTheWallpaper() {
        val robot = robot(shown.copy(look = Look.Light))
        val file = File(robot.context.cacheDir, "night.png")
        val night = createBitmap(10, 100).apply { eraseColor(Color.BLACK) }
        file.outputStream().use { night.compress(Bitmap.CompressFormat.PNG, 100, it) }
        robot.system.thumbnail = file
        val bars = robot.activity.window.let { WindowCompat.getInsetsController(it, it.decorView) }
        assertTrue("dark on the light theme", bars.isAppearanceLightStatusBars)
        robot.click(R.string.tab_library)
        robot.clickMedia("Peaks")
        rule.waitUntil { !bars.isAppearanceLightStatusBars }
        robot.click(R.string.back)
        assertTrue("as before", bars.isAppearanceLightStatusBars)
    }

    @Test
    fun onlyThePartBehindTheLetters_choosesTheirColor() {
        val picture = createBitmap(10, 100).apply { eraseColor(Color.BLACK) }
        for (x in 0..<10) for (y in 0..<10) picture[x, y] = Color.WHITE
        assertTrue(picture.isBright(0..4))
        assertFalse(picture.isBright(12..28))
    }

    @Test
    fun sameWallpaper_isTheOneOfTheHomeScreen() {
        val robot = robot()
        robot.scrollAndClick(robot.string(R.string.same_wallpaper))
        assertEquals("Dunes", robot.state.wallpaperOn(Screen.Lock)?.mediaId)
        robot.click(R.string.same_wallpaper)
        assertFalse(robot.state.isSame)
    }

    @Test
    fun sameWallpaper_isConfirmedWhereTheAppIsNotYet() {
        val robot = robot(visible = setOf(Screen.Home))
        robot.system.confirmedScreens = setOf(Screen.Lock)
        robot.scrollAndClick(robot.string(R.string.same_wallpaper))
        assertTrue("confirm" in robot.system.calls)
        assertTrue(robot.state.isSame)
        assertEquals("Dunes", robot.state.wallpaperOn(Screen.Lock)?.mediaId)
    }

    @Test
    fun lowBattery_saysWhyTheVideosStopped() {
        val video = testMedia("Rain", MediaKind.Video)
        val robot = robot(AppState(library = listOf(video)).apply(Wallpaper("Rain"), Screen.Home))
        val paused = hasText(robot.string(R.string.videos_paused))
        robot.node(paused).assertDoesNotExist()
        robot.system.battery.value = Battery(level = 12)
        rule.mainClock.advanceTimeBy(1_000)
        robot.node(paused).assertExists()
        robot.isShown(robot.string(R.string.battery_below_limit, 12, 20))
        robot.change { copy(battery = BatteryRules(limit = 10)) }
        robot.node(paused).assertDoesNotExist()
    }

    @Test
    fun wallpaperOfAnotherApp_isNamed() {
        val robot = robot(visible = setOf(Screen.Home))
        robot.system.presence.value =
            Presence(setOf(Screen.Home), mapOf(Screen.Lock to OtherWallpaper("Starry sky", null)))
        rule.mainClock.advanceTimeBy(1_000)
        robot.click(R.string.lock_screen)
        robot.isShown("Starry sky")
        robot.isShown(robot.string(R.string.set_elsewhere))
        robot.node(hasText("Bokeh")).assertDoesNotExist()
    }

    @Test
    fun usedFilesAndPlaylists_cannotBeDeleted() {
        val robot = robot()
        robot.click(R.string.tab_library)
        robot.media("Bokeh").performTouchInput { longClick() }
        rule.mainClock.advanceTimeBy(1_000)
        robot.click(R.string.delete)
        assertEquals(library, robot.state.library)
        robot.isShown(robot.string(R.string.in_use))

        robot.click(R.string.cancel)
        robot.click(R.string.tab_playlists)
        robot.click("Evening")
        robot.click(R.string.delete_playlist)
        assertEquals(listOf(evening), robot.state.playlists)
    }
}

private fun hasProgressBarRangeInfoAction() = SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)
