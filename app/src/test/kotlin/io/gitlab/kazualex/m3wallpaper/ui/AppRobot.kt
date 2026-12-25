// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui

import android.app.Activity
import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.system.FakeWallpaperSystem

/** Shows the whole app over a state kept in memory. */
class AppRobot(private val rule: ComposeContentTestRule, initial: AppState = AppState()) {
    val context: Context = ApplicationProvider.getApplicationContext()
    val system = FakeWallpaperSystem(onChange = { change -> state = state.change() })
    var state by mutableStateOf(initial)
        private set

    lateinit var activity: Activity
        private set

    private val registryOwner = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = system.confirmations
    }

    init {
        rule.setContent {
            activity = LocalActivity.current!!
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                M3WallpaperApp(state, onChange = { change -> state = state.change() }, system)
            }
        }
        // Past the launch screen.
        rule.mainClock.advanceTimeBy(2_000)
    }

    fun string(id: Int, vararg values: Any) = context.getString(id, *values)

    fun button(text: String) = rule.onNode((hasText(text) or hasContentDescription(text)) and hasClickAction())

    fun click(text: String) {
        button(text).performClick()
        rule.mainClock.advanceTimeBy(1_000)
    }

    fun scrollAndClick(text: String) {
        button(text).performScrollTo()
        click(text)
    }

    /** The description of a file also has its kind and its size. */
    fun media(name: String) = rule.onNode(hasContentDescription(name, substring = true) and hasClickAction())

    fun clickMedia(name: String) {
        media(name).performClick()
        rule.mainClock.advanceTimeBy(1_000)
    }

    fun click(id: Int) = click(string(id))

    fun change(change: AppState.() -> AppState) {
        state = state.change()
        rule.mainClock.advanceTimeBy(1_000)
    }

    fun node(matcher: SemanticsMatcher) = rule.onNode(matcher)
}
