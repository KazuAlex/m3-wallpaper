// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.optimization

import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.FileInfo
import io.gitlab.kazualex.m3wallpaper.model.JobItem
import io.gitlab.kazualex.m3wallpaper.model.OptimizationJob
import io.gitlab.kazualex.m3wallpaper.model.Step
import io.gitlab.kazualex.m3wallpaper.model.apply
import io.gitlab.kazualex.m3wallpaper.model.changeItem
import io.gitlab.kazualex.m3wallpaper.model.finishItem
import io.gitlab.kazualex.m3wallpaper.model.testMedia
import io.gitlab.kazualex.m3wallpaper.ui.AppRobot
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OptimizingScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val items = listOf("a", "b").map { JobItem("File $it", "content://$it") }

    /** The import menu opens the page of the job already going on. */
    private fun openProgress(job: OptimizationJob) = AppRobot(rule, AppState(job = job)).apply {
        click(R.string.tab_library)
        click(R.string.import_media)
        click(R.string.import_folder)
    }

    @Test
    fun progress_isShownForEachFile() {
        val app = openProgress(OptimizationJob(items, folder = "Space"))
        assertEquals("only one import at a time", emptyList<String>(), app.system.calls)
        app.node(hasText("Folder “Space”")).assertIsDisplayed()
        app.node(hasText("Optimizing 1 of 2")).assertIsDisplayed()

        app.change { changeItem(0) { copy(step = Step.Working, codecs = listOf(Codec.Hevc, Codec.Avc)) } }
        app.node(hasText("Comparing HEVC, H.264")).assertIsDisplayed()

        app.change { finishItem(0, testMedia("a"), FileInfo("JPEG", 4_000_000)) }
        app.node(hasText("JPEG 4.0 MB → WebP 1.0 MB")).assertIsDisplayed()
        app.node(hasText("Optimizing 2 of 2")).assertIsDisplayed()

        app.change { changeItem(1) { copy(step = Step.Duplicate) } }
        app.node(hasText("1 wallpaper added")).assertIsDisplayed()
        app.node(hasText("Already in your library")).assertIsDisplayed()

        app.click(R.string.done)
        assertNull(app.state.job)
    }

    @Test
    fun jobThatEndsElsewhere_isTold() {
        val app = openProgress(OptimizationJob(items.take(1)))
        app.click(R.string.close)
        assertNotNull(app.state.job)

        app.change { finishItem(0, testMedia("a"), FileInfo("JPEG", 4_000_000)) }
        app.node(hasText("1 wallpaper added")).assertIsDisplayed()
        assertNull(app.state.job)
    }
}
