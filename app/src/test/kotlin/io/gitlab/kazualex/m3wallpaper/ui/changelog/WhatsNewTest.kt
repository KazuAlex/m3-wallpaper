// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.changelog

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.parseChangelog
import io.gitlab.kazualex.m3wallpaper.ui.AppRobot
import io.gitlab.kazualex.m3wallpaper.ui.optimization.text
import io.gitlab.kazualex.m3wallpaper.ui.theme.M3WallpaperTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WhatsNewTest {
    @get:Rule
    val rule = createComposeRule()

    private val version = ApplicationProvider.getApplicationContext<Context>().installedVersion

    @Test
    fun installation_showsNothingAndRemembersTheVersion() {
        val app = AppRobot(rule)
        app.node(hasText("What's new")).assertDoesNotExist()
        assertEquals(version, app.state.seenVersion)
    }

    @Test
    fun update_showsItsChangesThenAllOfThem() {
        val seen = mutableListOf<String>()
        val changelog = parseChangelog(
            "## $version - 2027-01-02\n\n### Fixed\n\n- New\n\n## 0.0.1 - 2026-12-30\n\n### Added\n\n- Old"
        )
        rule.setContent { M3WallpaperTheme { WhatsNew("0.0.1", onSee = { seen += it }, changelog) } }
        rule.onNodeWithText("Version $version").assertIsDisplayed()
        rule.onNodeWithText("January 2, 2027").assertIsDisplayed()
        rule.onNodeWithText("New").assertIsDisplayed()
        rule.onNodeWithText("Old").assertDoesNotExist()

        rule.onNodeWithText("See all versions").performClick()
        rule.onNodeWithText("Old").performScrollTo().assertIsDisplayed()
        assertEquals("not before it is closed", emptyList<String>(), seen)

        rule.onNodeWithText("Done").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(listOf(version), seen)
    }

    @Test
    fun about_opensEveryVersion() {
        val app = AppRobot(rule)
        app.click(R.string.settings)
        app.scrollAndClick(app.string(R.string.app_name))
        app.scrollAndClick(app.string(R.string.whats_new))
        val changes = parseChangelog(File("../CHANGELOG.md").readText()).flatMap { it.changes }
        app.node(hasText(changes.last().text)).performScrollTo().assertIsDisplayed()

        app.click(R.string.back)
        app.node(hasText(app.string(R.string.source_code))).assertIsDisplayed()
    }
}
