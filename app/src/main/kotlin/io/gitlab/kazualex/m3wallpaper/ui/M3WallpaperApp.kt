// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.OptimizationJob
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.apply
import io.gitlab.kazualex.m3wallpaper.model.closeFinishedJob
import io.gitlab.kazualex.m3wallpaper.model.delete
import io.gitlab.kazualex.m3wallpaper.model.undelete
import io.gitlab.kazualex.m3wallpaper.system.LocalWallpaperSystem
import io.gitlab.kazualex.m3wallpaper.system.WallpaperSystem
import io.gitlab.kazualex.m3wallpaper.ui.changelog.ChangelogScreen
import io.gitlab.kazualex.m3wallpaper.ui.changelog.WhatsNew
import io.gitlab.kazualex.m3wallpaper.ui.components.AnimatedPages
import io.gitlab.kazualex.m3wallpaper.ui.components.LocalMessages
import io.gitlab.kazualex.m3wallpaper.ui.components.MessageHost
import io.gitlab.kazualex.m3wallpaper.ui.components.rememberMessages
import io.gitlab.kazualex.m3wallpaper.ui.components.slideAway
import io.gitlab.kazualex.m3wallpaper.ui.components.slideOver
import io.gitlab.kazualex.m3wallpaper.ui.components.slideToTab
import io.gitlab.kazualex.m3wallpaper.ui.library.ImportMenu
import io.gitlab.kazualex.m3wallpaper.ui.library.LibraryState
import io.gitlab.kazualex.m3wallpaper.ui.library.LibraryTab
import io.gitlab.kazualex.m3wallpaper.ui.library.SelectionBar
import io.gitlab.kazualex.m3wallpaper.ui.library.rememberLibraryState
import io.gitlab.kazualex.m3wallpaper.ui.optimization.OptimizationScreen
import io.gitlab.kazualex.m3wallpaper.ui.optimization.OptimizingScreen
import io.gitlab.kazualex.m3wallpaper.ui.optimization.finishedText
import io.gitlab.kazualex.m3wallpaper.ui.playlists.AddToPlaylistScreen
import io.gitlab.kazualex.m3wallpaper.ui.playlists.PlaylistScreen
import io.gitlab.kazualex.m3wallpaper.ui.settings.AboutScreen
import io.gitlab.kazualex.m3wallpaper.ui.settings.LicenseScreen
import io.gitlab.kazualex.m3wallpaper.ui.settings.SettingsScreen
import io.gitlab.kazualex.m3wallpaper.ui.splash.SplashScreen
import io.gitlab.kazualex.m3wallpaper.ui.theme.M3WallpaperTheme
import io.gitlab.kazualex.m3wallpaper.ui.wallpaper.PickScreen
import io.gitlab.kazualex.m3wallpaper.ui.wallpaper.PreviewScreen
import kotlinx.coroutines.flow.first

@Composable
fun M3WallpaperApp(
    state: AppState,
    onChange: (StateChange) -> Unit,
    system: WallpaperSystem,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalWallpaperSystem provides system, LocalMessages provides rememberMessages()) {
        AppPages(state, onChange, modifier)
    }
}

@Composable
private fun AppPages(state: AppState, onChange: (StateChange) -> Unit, modifier: Modifier = Modifier) {
    // Saved, so the splash screen does not come back on rotation.
    val navigator = rememberSaveable(saver = Navigator.Saver) { Navigator(listOf(Page.Splash)) }
    var currentTab by rememberSaveable { mutableStateOf(Tab.Current) }
    var target by rememberSaveable { mutableStateOf(Screen.Home) }
    // Keeps where the pages under the open one are scrolled.
    val savedPages = rememberSaveableStateHolder()

    fun openPlaylist(id: String) {
        currentTab = Tab.Playlists
        navigator.replaceAll(Page.Home, Page.PlaylistContent(id))
    }

    fun showUpdated(screens: Set<Screen>) {
        if (target !in screens) target = screens.first()
        currentTab = Tab.Current
        navigator.replaceAll(Page.Home)
    }

    M3WallpaperTheme(state.look, state.color) {
        FinishedJobMessage(state.job, isShown = navigator.current.page != Page.Optimizing, onChange)
        if (navigator.current.page == Page.Home) {
            WhatsNew(state.seenVersion, onSee = { version -> onChange { copy(seenVersion = version) } })
        }
        AnimatedPages(
            page = navigator.current,
            transform = ::betweenPages,
            modifier = modifier.background(MaterialTheme.colorScheme.surface)
        ) { shown ->
            BackHandler(enabled = shown.depth > 1, onBack = navigator::back)
            DisposableEffect(Unit) {
                onDispose { if (shown !in navigator) savedPages.removeState(shown.toString()) }
            }
            savedPages.SaveableStateProvider(shown.toString()) {
                when (val page = shown.page) {
                    Page.Splash -> SplashScreen(onFinish = { navigator.replaceAll(Page.Home) })

                    Page.Home -> HomeScreen(
                        state = state,
                        onChange = onChange,
                        currentTab = currentTab,
                        onSelectTab = { currentTab = it },
                        target = target,
                        onTarget = { target = it },
                        onOpen = navigator::open
                    )

                    Page.Optimizing -> OptimizingScreen(state, onChange, ::openPlaylist, navigator::back)

                    is Page.Pick -> PickScreen(page.screen, state, onChange, navigator::open, navigator::back)

                    is Page.Preview -> PreviewScreen(page, state, onChange, ::showUpdated, navigator::back)

                    is Page.PlaylistContent -> state.playlist(page.id).orLast()?.let {
                        PlaylistScreen(it, state, onChange, navigator::open, navigator::back)
                    }

                    is Page.AddToPlaylist -> state.playlist(page.id).orLast()?.let {
                        AddToPlaylistScreen(it, state, onChange, navigator::back)
                    }

                    Page.Settings -> SettingsScreen(state, onChange, navigator::open, navigator::back)

                    Page.Optimization -> OptimizationScreen(state, onChange, navigator::open, navigator::back)

                    Page.About -> AboutScreen(navigator::open, navigator::back)

                    Page.Changelog -> ChangelogScreen(navigator::back)

                    is Page.LicenseText -> LicenseScreen(page.license, navigator::back)
                }
            }
        }
    }
}

private fun betweenPages(from: OpenPage, to: OpenPage) = when {
    from.page == Page.Splash -> fadeIn() togetherWith fadeOut()
    to.depth >= from.depth -> slideOver()
    else -> slideAway()
}.apply { targetContentZIndex = to.depth.toFloat() }

/** Tells that a job went to its end while its page was closed. */
@Composable
private fun FinishedJobMessage(job: OptimizationJob?, isShown: Boolean, onChange: (StateChange) -> Unit) {
    if (!isShown || job?.isOver != true) return
    val messages = LocalMessages.current
    val text = finishedText(job)
    val currentOnChange by rememberUpdatedState(onChange)
    LaunchedEffect(Unit) {
        if (job.done.isNotEmpty()) messages.show(text)
        currentOnChange { closeFinishedJob() }
    }
}

/** The last value that was not null, for a page that is still closing when what it shows is deleted. */
@Composable
private fun <T : Any> T?.orLast(): T? {
    val last = remember { arrayOfNulls<Any>(1) }
    if (this != null) last[0] = this
    @Suppress("UNCHECKED_CAST")
    return last[0] as T?
}
