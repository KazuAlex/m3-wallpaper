// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3wallpaper.model.AppState
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TabsTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val isTab = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)

    @Before
    fun showTheAppPastItsLaunchScreen() {
        rule.setContent { M3WallpaperApp(AppState(), onChange = {}) }
        rule.mainClock.advanceTimeBy(2_000)
    }

    @Test
    fun tabs_followTheDesignOrder() {
        val labels = rule.onAllNodes(isTab)
            .fetchSemanticsNodes()
            .map { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") }

        assertEquals(listOf("Current", "Library", "Playlists"), labels)
    }

    @Test
    fun clickingATab_selectsOnlyThatTabAndShowsItsTitle() {
        // From last to first, so that every click changes the tab.
        Tab.entries.reversed().forEach { tab ->
            rule.onNode(isTab and hasText(context.getString(tab.label))).performClick().assertIsSelected()

            rule.onAllNodes(isTab and isSelected()).assertCountEquals(1)
            rule.onNode(hasText(context.getString(tab.title)) and !hasClickAction()).assertIsDisplayed()
        }
    }
}
