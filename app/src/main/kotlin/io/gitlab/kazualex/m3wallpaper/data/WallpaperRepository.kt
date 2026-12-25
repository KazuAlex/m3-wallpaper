// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.data

import androidx.datastore.core.DataStore
import io.gitlab.kazualex.m3wallpaper.model.AppState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** A change to the state. */
typealias StateChange = AppState.() -> AppState

/** Holds the app's state. Every change goes through [update]. */
class WallpaperRepository(private val store: DataStore<AppState>, scope: CoroutineScope) {
    /** Never behind the last [update], unlike [latest]. */
    val states: Flow<AppState> = store.data

    /** Null until the saved state is read. */
    val latest: StateFlow<AppState?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun update(change: StateChange) {
        store.updateData { it.change() }
    }
}
