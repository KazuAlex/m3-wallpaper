// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.delete
import io.gitlab.kazualex.m3wallpaper.model.needs
import io.gitlab.kazualex.m3wallpaper.model.screensOfMedia
import io.gitlab.kazualex.m3wallpaper.model.undelete
import io.gitlab.kazualex.m3wallpaper.system.LocalWallpaperSystem
import io.gitlab.kazualex.m3wallpaper.system.visibleScreens
import io.gitlab.kazualex.m3wallpaper.ui.components.AnimatedPages
import io.gitlab.kazualex.m3wallpaper.ui.components.LocalMessages
import io.gitlab.kazualex.m3wallpaper.ui.components.MessageHost
import io.gitlab.kazualex.m3wallpaper.ui.components.slideToTab
import io.gitlab.kazualex.m3wallpaper.ui.library.ImportMenu
import io.gitlab.kazualex.m3wallpaper.ui.library.LibraryState
import io.gitlab.kazualex.m3wallpaper.ui.library.LibraryTab
import io.gitlab.kazualex.m3wallpaper.ui.library.SelectionBar
import io.gitlab.kazualex.m3wallpaper.ui.library.rememberLibraryState
import io.gitlab.kazualex.m3wallpaper.ui.playlists.AddToPlaylistSheet
import io.gitlab.kazualex.m3wallpaper.ui.playlists.NewPlaylistButton
import io.gitlab.kazualex.m3wallpaper.ui.playlists.PlaylistsTab
import io.gitlab.kazualex.m3wallpaper.ui.wallpaper.CurrentTab

/** The three tabs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: AppState,
    onChange: (StateChange) -> Unit,
    currentTab: Tab,
    onSelectTab: (Tab) -> Unit,
    target: Screen,
    onTarget: (Screen) -> Unit,
    onOpen: (Page) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = currentTab != Tab.Current) { onSelectTab(Tab.Current) }

    val library = rememberLibraryState()
    BackHandler(enabled = library.isSelecting) { library.selected = null }

    var isAdding by rememberSaveable { mutableStateOf(false) }
    if (isAdding) {
        AddToPlaylistSheet(
            media = library.selected.orEmpty(),
            state = state,
            onChange = onChange,
            onAdd = { newPlaylist ->
                library.selected = null
                newPlaylist?.let { onOpen(Page.PlaylistContent(it)) }
            },
            onDismiss = { isAdding = false }
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            if (library.isSelecting) {
                SelectionBar(
                    count = library.selected.orEmpty().size,
                    onAdd = { isAdding = true },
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
            if (currentTab == Tab.Playlists) {
                NewPlaylistButton(onChange, onCreate = { onOpen(Page.PlaylistContent(it)) })
            }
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
        val visible = visibleScreens()
        AnimatedPages(currentTab, ::slideBetween, Modifier.padding(innerPadding)) { tab ->
            when (tab) {
                Tab.Current -> CurrentTab(
                    state = state,
                    target = target,
                    onTarget = onTarget,
                    onChange = onChange,
                    onOpen = onOpen,
                    onPick = { if (state.library.isEmpty()) onSelectTab(Tab.Library) else onOpen(Page.Pick(target)) }
                )

                Tab.Library -> LibraryTab(
                    library = state.library,
                    state = library,
                    onOpen = { onOpen(Page.Preview(it.id)) },
                    usedOn = { state.screensOfMedia(it.id, visible) }
                )

                Tab.Playlists -> PlaylistsTab(state, onOpen = { onOpen(Page.PlaylistContent(it)) })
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
    val visible = visibleScreens()
    val inUse = stringResource(R.string.in_use)
    val deleted = pluralStringResource(R.plurals.items_deleted, ids.size, ids.size)
    return {
        if (state.needs(ids, visible)) {
            messages.show(inUse)
        } else {
            onChange { delete(ids) }
            library.selected = null
            messages.show(deleted, onGone = system::forgetDeletedFiles, onUndo = { onChange { undelete(state) } })
        }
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
