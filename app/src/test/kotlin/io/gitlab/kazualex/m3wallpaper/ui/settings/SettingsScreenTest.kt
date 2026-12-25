// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.settings

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Look
import io.gitlab.kazualex.m3wallpaper.model.ThemeColor
import io.gitlab.kazualex.m3wallpaper.ui.AppRobot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun themeAndColor_areSaved() {
        val app = AppRobot(rule)
        app.click(R.string.settings)
        app.scrollAndClick(app.string(R.string.theme_dark))
        app.scrollAndClick(app.string(R.string.color_amber))

        assertEquals(AppState(look = Look.Dark, color = ThemeColor.Amber), app.state)
    }

    @Test
    fun back_returnsToTheTabThatOpenedTheSettings() {
        val app = AppRobot(rule)
        app.click(R.string.tab_playlists)
        app.click(R.string.settings)
        app.click(R.string.back)

        app.button(app.string(R.string.tab_playlists)).assertIsSelected()
    }
}
