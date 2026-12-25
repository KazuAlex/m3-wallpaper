// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper

import android.app.UiModeManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.core.content.getSystemService
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.gitlab.kazualex.m3wallpaper.model.Look
import io.gitlab.kazualex.m3wallpaper.system.setLauncherIcon
import io.gitlab.kazualex.m3wallpaper.ui.M3WallpaperApp
import io.gitlab.kazualex.m3wallpaper.ui.splash.splashTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val repository = wallpaperApplication.repository
        installSplashScreen().apply {
            setKeepOnScreenCondition { repository.latest.value == null }
            // Without its default fade-out, the system splash hands over to ours with no flicker.
            setOnExitAnimationListener { it.remove() }
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyThemeToSplash()
        setContent {
            val state by repository.latest.collectAsStateWithLifecycle()
            state?.let { M3WallpaperApp(it, wallpaperApplication::update, wallpaperApplication.system) }
        }
    }

    override fun onStart() {
        super.onStart()
        wallpaperApplication.system.refresh()
        wallpaperApplication.scope.launch { wallpaperApplication.system.resumeJob() }
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        wallpaperApplication.scope.launch(Dispatchers.IO) {
            setLauncherIcon(wallpaperApplication, wallpaperApplication.repository.states.first().color)
        }
    }

    /** So that the launch screen of the system also follows the theme and the color chosen in the app. */
    private fun applyThemeToSplash() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val modes = getSystemService<UiModeManager>()
        val states = wallpaperApplication.repository.states
        lifecycleScope.launch {
            states.map { it.color }.distinctUntilChanged().collect { splashScreen.setSplashScreenTheme(it.splashTheme) }
        }
        lifecycleScope.launch {
            states.map { it.look }.distinctUntilChanged().collect { look ->
                modes?.setApplicationNightMode(
                    when (look) {
                        Look.Light -> UiModeManager.MODE_NIGHT_NO
                        Look.Dark -> UiModeManager.MODE_NIGHT_YES
                        Look.System -> UiModeManager.MODE_NIGHT_AUTO
                    }
                )
            }
        }
    }
}
