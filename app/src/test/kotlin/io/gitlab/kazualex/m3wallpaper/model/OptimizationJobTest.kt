// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

import androidx.compose.foundation.lazy.grid.items
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OptimizationJobTest {
    private val items = listOf("a", "b", "c").map { JobItem(it, "content://$it") }
    private val state = AppState().start(OptimizationJob(items))

    @Test
    fun job_goesThroughItsFilesInOrder() {
        assertEquals(0, state.job!!.next)
        val working = state.changeItem(0) { copy(step = Step.Working) }
        assertEquals("again after a stop", 0, working.job!!.next)
        val added = working.finishItem(0, testMedia("a"), FileInfo("JPEG", 4_000_000))
        assertEquals(1, added.job!!.next)
        assertEquals(listOf(testMedia("a")), added.library)
        assertEquals(3_000_000, added.job.savedBytes)

        val over = added.changeItem(1) { copy(step = Step.Duplicate) }.changeItem(2) { copy(step = Step.Unreadable) }
        assertTrue(over.job!!.isOver)
        assertEquals(1, over.job.expected)
        assertEquals(1, over.job.skipped)
        assertNull(over.closeFinishedJob().job)
    }

    @Test
    fun currentJob_isNeitherReplacedNorClosed() {
        assertEquals(state, state.start(OptimizationJob(emptyList())))
        assertEquals(state, state.closeFinishedJob())
    }

    @Test
    fun emptyJob_isOverAtOnce() = assertTrue(OptimizationJob(emptyList()).isOver)

    @Test
    fun redo_replacesTheFileAtTheSamePlace() {
        val library = listOf(testMedia("a"), testMedia("b"), testMedia("c"))
        val settings = Optimization(quality = Quality.Best)
        val state = AppState(library = library, optimization = settings).run { start(redoJob(outdated)) }
        val better = testMedia("b", recipe = Recipe(Quality.Best)).copy(bytes = 2_000_000)
        val redone = state.finishItem(1, better, FileInfo("WebP", 1_000_000))

        assertEquals(listOf("a", "b", "c"), redone.library.map { it.id })
        assertEquals(better, redone.library[1])
        assertEquals(-1_000_000, redone.job!!.savedBytes)
        assertEquals(listOf("a", "c"), redone.outdated.map { it.id })
    }

    @Test
    fun lostOriginal_isNotOfferedAgain() {
        val state = AppState(library = listOf(testMedia("a")), optimization = Optimization(quality = Quality.Small))
            .run { start(redoJob(outdated)) }
            .loseItem(0)
        assertEquals(emptyList<Media>(), state.outdated)
        assertEquals("the file stays", "a-file", state.library.single().file)
        assertEquals(1, state.job!!.skipped)
        assertEquals("until the settings change", 1, state.copy(optimization = Optimization()).outdated.size)
    }

    @Test
    fun undoneDeletion_keepsWhatWasAddedSince() {
        val before = AppState(library = listOf(testMedia("a"), testMedia("b"), testMedia("c")))
        val after = before.delete(setOf("a", "c")).run { copy(library = library + testMedia("d")) }
        assertEquals(listOf("b", "d"), after.library.map { it.id })
        assertEquals(listOf("a", "b", "c", "d"), after.undelete(before).library.map { it.id })
    }
}
