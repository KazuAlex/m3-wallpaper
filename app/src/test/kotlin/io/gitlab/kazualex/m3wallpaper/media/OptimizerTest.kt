// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import android.net.Uri
import androidx.compose.foundation.lazy.grid.items
import androidx.datastore.core.DataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3wallpaper.data.AppStateSerializer
import io.gitlab.kazualex.m3wallpaper.data.WallpaperRepository
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.JobItem
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Optimization
import io.gitlab.kazualex.m3wallpaper.model.OptimizationJob
import io.gitlab.kazualex.m3wallpaper.model.Quality
import io.gitlab.kazualex.m3wallpaper.model.Recipe
import io.gitlab.kazualex.m3wallpaper.model.Size
import io.gitlab.kazualex.m3wallpaper.model.Step
import io.gitlab.kazualex.m3wallpaper.model.outdated
import io.gitlab.kazualex.m3wallpaper.model.redoJob
import io.gitlab.kazualex.m3wallpaper.model.start
import io.gitlab.kazualex.m3wallpaper.model.testMedia
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OptimizerTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Files by address, with their content. Those in [refused] cannot be converted. */
    private class FakeConverter(val contents: MutableMap<String, String>, val refused: Set<String> = emptySet()) :
        MediaConverter {
        val recipes = mutableListOf<Recipe>()

        override suspend fun read(uri: Uri): Source? {
            val hash = contents["$uri"] ?: return null
            return Source(uri, uri.lastPathSegment!!, "JPEG", MediaKind.Image, 4_000_000, hash, Size(100, 200))
        }

        override suspend fun convert(
            source: Source,
            recipe: Recipe,
            onStart: suspend (List<Codec>) -> Unit
        ): Converted? {
            recipes += recipe
            onStart(listOf(Codec.WebP))
            if (source.name in refused) return null
            return Converted("file ${recipes.size}", 1_000_000, Codec.WebP, durationMillis = 0)
        }
    }

    private fun TestScope.repositoryWith(state: AppState): WallpaperRepository {
        val store = DataStoreFactory.create(AppStateSerializer, scope = backgroundScope) {
            folder.root.resolve("a.json")
        }
        return WallpaperRepository(store, backgroundScope).also { backgroundScope.launch { it.update { state } } }
    }

    private fun jobOf(vararg names: String) = OptimizationJob(names.map { JobItem(it, "content://files/$it") })

    @Test
    fun import_addsTheNewFilesOnly() = runTest {
        val repository =
            repositoryWith(AppState(library = listOf(testMedia("known")), job = jobOf("a", "b", "gone", "c")))
        repository.states.first { it.job != null }
        val contents = mutableMapOf(
            "content://files/a" to "new",
            "content://files/b" to "hash known",
            "content://files/c" to "new"
        )
        Optimizer(repository, FakeConverter(contents)).run()

        val state = repository.states.first()
        assertEquals(listOf("Name of known", "a"), state.library.map { it.name })
        val steps = listOf(Step.Done, Step.Duplicate, Step.Unreadable, Step.Duplicate)
        assertEquals("twice the same content", steps, state.job!!.items.map { it.step })
        assertEquals("content://files/a", state.library.last().original.uri)
    }

    @Test
    fun fileThatThePhoneCannotConvert_isLeftOut() = runTest {
        val repository = repositoryWith(AppState(job = jobOf("a", "b")))
        repository.states.first { it.job != null }
        val contents = mutableMapOf("content://files/a" to "1", "content://files/b" to "2")
        Optimizer(repository, FakeConverter(contents, refused = setOf("a"))).run()

        val state = repository.states.first()
        assertEquals(listOf(Step.Unreadable, Step.Done), state.job!!.items.map { it.step })
        assertEquals(listOf("b"), state.library.map { it.name })
    }

    @Test
    fun redo_usesTheNewSettingsAndKeepsWhatIsGone() = runTest {
        val library = listOf(testMedia("a"), testMedia("changed"), testMedia("gone"))
        val settings = Optimization(quality = Quality.Best)
        val repository = repositoryWith(
            AppState(library = library, optimization = settings).run { start(redoJob(outdated)) }
        )
        repository.states.first { it.job != null }
        val contents = mutableMapOf(
            "content://pictures/a" to "hash a",
            "content://pictures/changed" to "another picture"
        )
        val converter = FakeConverter(contents)
        Optimizer(repository, converter).run()

        val state = repository.states.first()
        assertEquals(listOf(Recipe(Quality.Best)), converter.recipes)
        assertEquals(listOf(Step.Done, Step.Lost, Step.Lost), state.job!!.items.map { it.step })
        assertEquals(listOf("file 1", "changed-file", "gone-file"), state.library.map { it.file })
        assertEquals("the name stays", "Name of a", state.library.first().name)
        assertEquals(emptyList<Media>(), state.outdated)
    }
}
