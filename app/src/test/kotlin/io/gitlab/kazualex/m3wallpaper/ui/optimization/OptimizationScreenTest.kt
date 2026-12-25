// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.optimization

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Quality
import io.gitlab.kazualex.m3wallpaper.model.testMedia
import io.gitlab.kazualex.m3wallpaper.ui.AppRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OptimizationScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val library = listOf(
        testMedia("Dunes", codec = Codec.WebP),
        testMedia("Peaks", codec = Codec.WebP),
        testMedia("Aurora", MediaKind.Video, Codec.Hevc)
    )

    private fun robot() = AppRobot(rule, AppState(library = library)).apply {
        click(R.string.settings)
        scrollAndClick(string(R.string.optimization))
    }

    @Test
    fun newQuality_offersToOptimizeTheLibraryAgain() {
        val app = robot()
        app.button("Library up to date").assertIsNotEnabled()
        app.click(R.string.quality_small)
        assertEquals(Quality.Small, app.state.optimization.quality)
        app.click("Re-optimize 3 files")
        assertTrue("redo" in app.system.calls)
        assertTrue(app.state.job!!.isRedo)
        app.node(hasText("Optimizing 1 of 3")).assertExists()

        app.click(R.string.close)
        app.click(R.string.see_progress)
        assertEquals("only once", 1, app.system.calls.count { it == "redo" })
    }

    @Test
    fun codecs_areThoseOfThePhone() {
        val app = robot()
        app.node(hasText("Your library: 2 in WebP")).assertExists()
        app.button("AV1").assertIsNotEnabled()
        app.button("AVIF").assertIsNotEnabled()
        app.scrollAndClick("AVC (H.264)")
        assertEquals(Codec.Avc, app.state.optimization.videoCodec)
        app.button("Re-optimize 1 file").assertIsEnabled()
        app.click(R.string.back)
        app.node(hasText("Balanced, H.264 + automatic")).assertExists()
    }
}
