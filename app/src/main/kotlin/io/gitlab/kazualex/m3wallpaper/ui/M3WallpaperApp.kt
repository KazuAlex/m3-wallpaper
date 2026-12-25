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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.ui.components.AnimatedPages
import io.gitlab.kazualex.m3wallpaper.ui.components.slideToTab
import io.gitlab.kazualex.m3wallpaper.ui.splash.SplashScreen
import io.gitlab.kazualex.m3wallpaper.ui.theme.M3WallpaperTheme

private enum class Screen { Splash, Home }

@Composable
fun M3WallpaperApp(state: AppState, modifier: Modifier = Modifier) {
    // Saved, so the splash screen does not come back on rotation.
    var screen by rememberSaveable { mutableStateOf(Screen.Splash) }
    var currentTab by rememberSaveable { mutableStateOf(Tab.Current) }

    M3WallpaperTheme(state.look, state.color) {
        AnimatedPages(
            page = screen,
            transform = { _, _ -> fadeIn() togetherWith fadeOut() },
            modifier = modifier.background(MaterialTheme.colorScheme.surface)
        ) { shown ->
            when (shown) {
                // Always in the colors of the logo, like the system splash screen before it.
                Screen.Splash -> M3WallpaperTheme(state.look) { SplashScreen(onFinish = { screen = Screen.Home }) }

                Screen.Home -> HomeScreen(currentTab, onSelectTab = { currentTab = it })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(currentTab: Tab, onSelectTab: (Tab) -> Unit) {
    BackHandler(enabled = currentTab != Tab.Current) { onSelectTab(Tab.Current) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { AnimatedPages(currentTab, ::slideBetween) { Text(stringResource(it.title)) } }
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
    M3WallpaperTheme { HomeScreen(Tab.Current, onSelectTab = {}) }
}
