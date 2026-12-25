// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.wallpaper

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.playlistOf
import io.gitlab.kazualex.m3wallpaper.model.screensOfMedia
import io.gitlab.kazualex.m3wallpaper.model.wallpaperOn
import io.gitlab.kazualex.m3wallpaper.system.visibleScreens
import io.gitlab.kazualex.m3wallpaper.ui.Page
import io.gitlab.kazualex.m3wallpaper.ui.components.PageFrame
import io.gitlab.kazualex.m3wallpaper.ui.components.Segment
import io.gitlab.kazualex.m3wallpaper.ui.components.SegmentedChoice
import io.gitlab.kazualex.m3wallpaper.ui.library.MediaGrid
import io.gitlab.kazualex.m3wallpaper.ui.nameRes
import io.gitlab.kazualex.m3wallpaper.ui.playlists.PlaylistsTab
import io.gitlab.kazualex.m3wallpaper.ui.playlists.RhythmButton
import kotlinx.coroutines.flow.first

/** Picks a file or a playlist for a [screen]. */
@Composable
fun PickScreen(
    screen: Screen,
    state: AppState,
    onChange: (StateChange) -> Unit,
    onOpen: (Page) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val current = state.wallpaperOn(screen)?.let(state::playlistOf)
    var isPlaylists by rememberSaveable { mutableStateOf(current != null) }
    val visible = visibleScreens()
    PageFrame(stringResource(screen.nameRes), onBack, modifier) { innerPadding ->
        Column(Modifier.padding(innerPadding)) {
            SegmentedChoice(
                segments = listOf(
                    Segment(false, stringResource(R.string.images_and_videos), icon = R.drawable.ic_library),
                    Segment(true, stringResource(R.string.tab_playlists), icon = R.drawable.ic_playlists)
                ),
                selected = isPlaylists,
                onSelect = { isPlaylists = it },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
            )
            if (isPlaylists) {
                PlaylistsTab(
                    state = state,
                    onOpen = { id ->
                        val first = state.playlist(id)?.items?.firstOrNull()
                        // An empty one has nothing to show yet: the user may fill it.
                        onOpen(
                            if (first == null) {
                                Page.PlaylistContent(id)
                            } else {
                                Page.Preview(first, id, view = screen, isForScreen = true)
                            }
                        )
                    },
                    header = current?.let {
                        {
                            RhythmButton(
                                playlist = it,
                                state = state,
                                onChange = onChange,
                                shape = RoundedCornerShape(28.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                    }
                )
            } else {
                MediaGrid(
                    library = state.library,
                    selected = null,
                    onClick = { onOpen(Page.Preview(it.id, view = screen, isForScreen = true)) },
                    onLongClick = null,
                    usedOn = { state.screensOfMedia(it.id, visible) }
                )
            }
        }
    }
}
