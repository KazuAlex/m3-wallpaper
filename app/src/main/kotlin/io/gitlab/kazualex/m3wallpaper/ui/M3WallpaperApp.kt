// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.ui.components.AnimatedPages
import io.gitlab.kazualex.m3wallpaper.ui.components.slideAway
import io.gitlab.kazualex.m3wallpaper.ui.components.slideOver
import io.gitlab.kazualex.m3wallpaper.ui.components.slideToTab
import io.gitlab.kazualex.m3wallpaper.ui.settings.AboutScreen
import io.gitlab.kazualex.m3wallpaper.ui.settings.LicenseScreen
import io.gitlab.kazualex.m3wallpaper.ui.settings.SettingsScreen
import io.gitlab.kazualex.m3wallpaper.ui.splash.SplashScreen
import io.gitlab.kazualex.m3wallpaper.ui.theme.M3WallpaperTheme

@Composable
fun M3WallpaperApp(state: AppState, onChange: (StateChange) -> Unit, modifier: Modifier = Modifier) {
    // Saved, so the splash screen does not come back on rotation.
    val navigator = rememberSaveable(saver = Navigator.Saver) { Navigator(listOf(Page.Splash)) }
    var currentTab by rememberSaveable { mutableStateOf(Tab.Current) }
    // Keeps where the pages under the open one are scrolled.
    val savedPages = rememberSaveableStateHolder()

    M3WallpaperTheme(state.look, state.color) {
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
                    // Always in the colors of the logo, like the system splash screen before it.
                    Page.Splash -> M3WallpaperTheme(state.look) {
                        SplashScreen(onFinish = { navigator.replaceAll(Page.Home) })
                    }

                    Page.Home -> HomeScreen(
                        currentTab = currentTab,
                        onSelectTab = { currentTab = it },
                        onOpenSettings = { navigator.open(Page.Settings) }
                    )

                    Page.Settings -> SettingsScreen(state, onChange, navigator::open, navigator::back)

                    Page.About -> AboutScreen(navigator::open, navigator::back)

                    is Page.LicenseText -> LicenseScreen(page.license, navigator::back)
                }
            }
        }
    }
}

private fun betweenPages(from: OpenPage, to: OpenPage) = when {
    from.page == Page.Splash -> fadeIn() togetherWith fadeOut()
    to.depth > from.depth -> slideOver()
    else -> slideAway()
}.apply { targetContentZIndex = to.depth.toFloat() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(currentTab: Tab, onSelectTab: (Tab) -> Unit, onOpenSettings: () -> Unit) {
    BackHandler(enabled = currentTab != Tab.Current) { onSelectTab(Tab.Current) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { AnimatedPages(currentTab, ::slideBetween) { Text(stringResource(it.title)) } },
                actions = {
                    IconButton(onOpenSettings) {
                        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
                    }
                }
            )
        },
        bottomBar = { TabBar(currentTab, onSelectTab) }
    ) { innerPadding ->
        AnimatedPages(currentTab, ::slideBetween, Modifier.padding(innerPadding)) { TabPlaceholder(it) }
    }
}

private fun slideBetween(from: Tab, to: Tab) = slideToTab(isForward = to > from)

@Composable
private fun TabBar(currentTab: Tab, onSelect: (Tab) -> Unit) {
    ShortNavigationBar {
        Tab.entries.forEach { tab ->
            val selected = tab == currentTab
            ShortNavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = {
                    Crossfade(selected) {
                        Icon(painterResource(if (it) tab.selectedIcon else tab.icon), contentDescription = null)
                    }
                },
                label = { Text(stringResource(tab.label), maxLines = 1) },
                colors = ShortNavigationBarItemDefaults.colors(
                    selectedTextColorTopIconPosition = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun HomePreview() {
    M3WallpaperTheme { HomeScreen(Tab.Current, onSelectTab = {}, onOpenSettings = {}) }
}
