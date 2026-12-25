// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.system

import android.app.KeyguardManager
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.graphics.get
import io.gitlab.kazualex.m3wallpaper.media.adjusted
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.Trigger
import io.gitlab.kazualex.m3wallpaper.model.advance
import io.gitlab.kazualex.m3wallpaper.model.apply
import io.gitlab.kazualex.m3wallpaper.model.nextChangeOf
import io.gitlab.kazualex.m3wallpaper.model.wallpaperOn
import io.gitlab.kazualex.m3wallpaper.render.Scene
import io.gitlab.kazualex.m3wallpaper.render.WallpaperPlayer
import io.gitlab.kazualex.m3wallpaper.wallpaperApplication
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The wallpaper that Android runs. There is only one for the images, the videos and the playlists: it draws what the
 * state says, so Android only asks the user to confirm the first time.
 */
class LiveWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = ScreenEngine()

    /** Android has one for each screen, or a single one for both. */
    private inner class ScreenEngine : Engine() {
        private val repository = wallpaperApplication.repository
        private val system = wallpaperApplication.system
        private val scope = MainScope()
        private val player = WallpaperPlayer(this@LiveWallpaper)
        private val screen = MutableStateFlow(Screen.Home)
        private val isShown = MutableStateFlow(false)
        private var shown: Scene? = null
        private var lastTap = 0L

        private val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_USER_PRESENT -> advance(Trigger.Unlock)

                    // The next thing to see is most likely the lock screen.
                    Intent.ACTION_SCREEN_OFF -> if (coversBoth) screen.value = Screen.Lock
                }
                if (intent.action != Intent.ACTION_SCREEN_OFF) findScreen()
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            findScreen()
            val events = IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            // Exported, because the unlocks are told by another app: the lock screen. Only the system may send these events.
            val flags = ContextCompat.RECEIVER_EXPORTED
            ContextCompat.registerReceiver(this@LiveWallpaper, receiver, events, flags)
            scope.launch {
                combine(repository.latest.filterNotNull(), screen, ::sceneOf).distinctUntilChanged().collect(::show)
            }
            scope.launch {
                combine(repository.latest.filterNotNull(), system.battery) { state, battery ->
                    !state.battery.pauses(battery)
                }.distinctUntilChanged().collect(player::setPlaying)
            }
            scope.launch { isShown.collectLatest { if (it) runTimer() } }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            player.setSurface(holder.surface, width, height)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            player.setSurface(null)
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible) findScreen()
            isShown.value = visible
            player.setVisible(visible)
        }

        override fun onDestroy() {
            unregisterReceiver(receiver)
            scope.cancel()
            player.release()
            super.onDestroy()
        }

        override fun onCommand(
            action: String?,
            x: Int,
            y: Int,
            z: Int,
            extras: Bundle?,
            resultRequested: Boolean
        ): Bundle? {
            when (action) {
                WallpaperManager.COMMAND_TAP -> onTap()

                // Without waiting for the end of the animation.
                KEYGUARD_GOING_AWAY -> if (coversBoth) screen.value = Screen.Home
            }
            return super.onCommand(action, x, y, z, extras, resultRequested)
        }

        @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
        override fun onWallpaperFlagsChanged(which: Int) = findScreen()

        /** The launchers only tell about the taps on their empty spots. */
        private fun onTap() {
            val now = System.currentTimeMillis()
            if (now - lastTap in 0..DOUBLE_TAP_MILLIS) {
                lastTap = 0
                if (!isPreview && screen.value == Screen.Home) advance(Trigger.DoubleTap)
            } else {
                lastTap = now
            }
        }

        private val coversBoth
            get() = !isPreview &&
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || wallpaperFlags.countOneBits() != 1)

        private fun findScreen() {
            screen.value = when {
                isPreview -> system.previewedScreen
                coversBoth -> if (isLocked()) Screen.Lock else Screen.Home
                wallpaperFlags == WallpaperManager.FLAG_LOCK -> Screen.Lock
                else -> Screen.Home
            }
        }

        private fun isLocked() = getSystemService<KeyguardManager>()?.isKeyguardLocked == true

        private fun advance(trigger: Trigger) = wallpaperApplication.update { advance(trigger, now()) }

        /** The timers only run while someone can see the wallpaper. The time spent hidden counts at the next look. */
        private suspend fun runTimer() {
            repository.update { advance(now()) }
            repository.states
                .map { state -> state.wallpaperOn(screen.value)?.let(state::nextChangeOf) }
                .distinctUntilChanged()
                .collectLatest { next ->
                    if (next == null) return@collectLatest
                    delay((next - now()).coerceAtLeast(0))
                    repository.update { advance(now()) }
                }
        }

        private fun sceneOf(state: AppState, screen: Screen): Scene? = state.wallpaperOn(screen)?.let { wallpaper ->
            state.media(wallpaper.mediaId)?.let { system.sceneOf(it, wallpaper.adjustment) }
        }

        private fun show(scene: Scene?) {
            shown = scene
            player.show(scene)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) notifyColorsChanged()
        }

        /** The system and the launcher take their colors from there. */
        @RequiresApi(Build.VERSION_CODES.O_MR1)
        override fun onComputeColors(): WallpaperColors? = shown?.let { scene ->
            BitmapFactory.decodeFile(scene.thumbnail.path)
                ?.let { WallpaperColors.fromBitmap(it.adjusted(scene.adjustment)) }
        }
    }

    private companion object {
        /** Sent by Android when the lock screen starts to leave. */
        const val KEYGUARD_GOING_AWAY = "android.wallpaper.keyguardgoingaway"
        const val DOUBLE_TAP_MILLIS = 500L
    }
}

private fun now() = System.currentTimeMillis()
