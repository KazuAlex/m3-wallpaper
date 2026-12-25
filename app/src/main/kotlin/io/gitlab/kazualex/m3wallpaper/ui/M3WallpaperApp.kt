// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.OptimizationJob
import io.gitlab.kazualex.m3wallpaper.model.closeFinishedJob
import io.gitlab.kazualex.m3wallpaper.model.delete
import io.gitlab.kazualex.m3wallpaper.model.undelete
import io.gitlab.kazualex.m3wallpaper.system.LocalWallpaperSystem
import io.gitlab.kazualex.m3wallpaper.system.WallpaperSystem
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
import io.gitlab.kazualex.m3wallpaper.ui.optimization.OptimizingScreen
import io.gitlab.kazualex.m3wallpaper.ui.optimization.finishedText
import io.gitlab.kazualex.m3wallpaper.ui.settings.AboutScreen
import io.gitlab.kazualex.m3wallpaper.ui.settings.LicenseScreen
import io.gitlab.kazualex.m3wallpaper.ui.settings.SettingsScreen
import io.gitlab.kazualex.m3wallpaper.ui.splash.SplashScreen
import io.gitlab.kazualex.m3wallpaper.ui.theme.M3WallpaperTheme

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
    // Keeps where the pages under the open one are scrolled.
    val savedPages = rememberSaveableStateHolder()

    M3WallpaperTheme(state.look, state.color) {
        FinishedJobMessage(state.job, isShown = navigator.current.page != Page.Optimizing, onChange)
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
                        state = state,
                        onChange = onChange,
                        currentTab = currentTab,
                        onSelectTab = { currentTab = it },
                        onOpen = navigator::open
                    )

                    Page.Optimizing -> OptimizingScreen(state, onChange, navigator::back)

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    state: AppState,
    onChange: (StateChange) -> Unit,
    currentTab: Tab,
    onSelectTab: (Tab) -> Unit,
    onOpen: (Page) -> Unit
) {
    BackHandler(enabled = currentTab != Tab.Current) { onSelectTab(Tab.Current) }

    val library = rememberLibraryState()
    BackHandler(enabled = library.isSelecting) { library.selected = null }

    Scaffold(
        topBar = {
            if (library.isSelecting) {
                SelectionBar(
                    count = library.selected.orEmpty().size,
                    onDelete = rememberDeletion(state, library, onChange),
                    onCancel = { library.selected = null }
                )
            } else {
                TopAppBar(
                    title = { AnimatedPages(currentTab, ::slideBetween) { Text(stringResource(it.title)) } },
                    actions = {
                        if (currentTab == Tab.Library && state.library.isNotEmpty()) {
                            IconButton(onClick = { library.selected = emptySet() }) {
                                Icon(painterResource(R.drawable.ic_select), stringResource(R.string.select))
                            }
                        }
                        IconButton(onClick = { onOpen(Page.Settings) }) {
                            Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
                        }
                    }
                )
            }
        },
        bottomBar = { if (!library.isSelecting) TabBar(currentTab, onSelectTab) },
        floatingActionButton = {
            if (currentTab == Tab.Library && !library.isSelecting) {
                ImportMenu(
                    isImporting = state.job?.isOver == false,
                    onImport = { onOpen(Page.Optimizing) },
                    // The menu has its own margins.
                    modifier = Modifier.offset(x = 16.dp, y = 16.dp)
                )
            }
        },
        snackbarHost = { MessageHost() }
    ) { innerPadding ->
        AnimatedPages(currentTab, ::slideBetween, Modifier.padding(innerPadding)) { tab ->
            when (tab) {
                Tab.Library -> LibraryTab(state.library, library, onOpen = {})
                else -> TabPlaceholder(tab)
            }
        }
    }
}

/** Deletes the picked files, and offers to put them back. */
@Composable
private fun rememberDeletion(state: AppState, library: LibraryState, onChange: (StateChange) -> Unit): () -> Unit {
    val messages = LocalMessages.current
    val system = LocalWallpaperSystem.current
    val ids = library.selected.orEmpty()
    val deleted = pluralStringResource(R.plurals.items_deleted, ids.size, ids.size)
    return {
        onChange { delete(ids) }
        library.selected = null
        messages.show(deleted, onGone = system::forgetDeletedFiles, onUndo = { onChange { undelete(state) } })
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
