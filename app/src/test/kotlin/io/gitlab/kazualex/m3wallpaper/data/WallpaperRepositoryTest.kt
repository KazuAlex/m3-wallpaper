// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStoreFactory
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Look
import io.gitlab.kazualex.m3wallpaper.model.ThemeColor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WallpaperRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun update_isSaved() = runTest {
        val file = folder.root.resolve("state.json")
        val store = DataStoreFactory.create(AppStateSerializer, scope = backgroundScope) { file }
        val repository = WallpaperRepository(store, backgroundScope)
        repository.update { copy(look = Look.Dark) }
        repository.update { copy(color = ThemeColor.Amber) }

        val expected = AppState(Look.Dark, ThemeColor.Amber)
        assertEquals(expected, repository.states.first())
        assertEquals(expected, file.inputStream().use { AppStateSerializer.readFrom(it) })
    }

    @Test
    fun stateOfAnotherVersion_isReadable() = runTest {
        val saved = """{"look":"Light","fromTheFuture":1}"""
        assertEquals(AppState(look = Look.Light), AppStateSerializer.readFrom(saved.byteInputStream()))
    }

    @Test
    fun damagedState_isReportedAsSuch() = runTest {
        val result = runCatching { AppStateSerializer.readFrom("{".byteInputStream()) }
        assertTrue(result.exceptionOrNull() is CorruptionException)
    }
}
