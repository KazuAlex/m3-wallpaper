// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper

import android.app.Application
import android.content.Context
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.data.WallpaperRepository
import io.gitlab.kazualex.m3wallpaper.data.createAppStateStore
import io.gitlab.kazualex.m3wallpaper.system.AndroidWallpaperSystem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class M3WallpaperApplication : Application() {
    /** For work that must finish even if the screen that started it closes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository by lazy { WallpaperRepository(createAppStateStore(this, scope), scope) }

    val system by lazy { AndroidWallpaperSystem(this, scope, repository) }

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            system.forgetMissingFiles()
            system.forgetDeletedFiles()
        }
    }

    fun update(change: StateChange) {
        scope.launch { repository.update(change) }
    }
}

val Context.wallpaperApplication get() = applicationContext as M3WallpaperApplication
