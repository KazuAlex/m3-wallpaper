// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.playlists

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Playlist
import io.gitlab.kazualex.m3wallpaper.model.addToPlaylist
import io.gitlab.kazualex.m3wallpaper.ui.components.LocalMessages
import io.gitlab.kazualex.m3wallpaper.ui.components.MainButton
import io.gitlab.kazualex.m3wallpaper.ui.components.PageFrame
import io.gitlab.kazualex.m3wallpaper.ui.library.Filters
import io.gitlab.kazualex.m3wallpaper.ui.library.MediaGrid
import io.gitlab.kazualex.m3wallpaper.ui.library.rememberLibraryState
import kotlinx.coroutines.flow.map

/** The files of the library that are not in the playlist yet. */
@Composable
fun AddToPlaylistScreen(
    playlist: Playlist,
    state: AppState,
    onChange: (StateChange) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messages = LocalMessages.current
    val resources = LocalResources.current
    val library = rememberLibraryState()
    val picked = library.selected.orEmpty()
    // Not without the new ones: they would leave the page before it is closed.
    val known = remember { playlist.items.toSet() }
    PageFrame(
        title = stringResource(R.string.add_to, playlist.name),
        onClose = onBack,
        modifier = modifier,
        isTask = true,
        bottomBar = {
            MainButton(
                text = if (picked.isEmpty()) {
                    stringResource(R.string.pick_wallpapers)
                } else {
                    pluralStringResource(R.plurals.add_count, picked.size, picked.size)
                },
                onClick = {
                    onChange { addToPlaylist(playlist.id, state.library.map { it.id }.filter { it in picked }) }
                    onBack()
                    messages.show(resources.addedTo(playlist, picked.size))
                },
                modifier = Modifier.navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                enabled = picked.isNotEmpty()
            )
        }
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding)) {
            Filters(library.filter, onSelect = { library.filter = it }, modifier = Modifier.padding(bottom = 12.dp))
            MediaGrid(
                library = library.filtered(state.library).filter { it.id !in known },
                selected = picked,
                onClick = { library.toggle(it.id) },
                onLongClick = null
            )
        }
    }
}
