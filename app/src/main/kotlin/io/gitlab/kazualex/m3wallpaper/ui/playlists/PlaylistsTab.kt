// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.playlists

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.Playlist
import io.gitlab.kazualex.m3wallpaper.model.mediaOf
import io.gitlab.kazualex.m3wallpaper.model.rhythmOf
import io.gitlab.kazualex.m3wallpaper.model.screensOfPlaylist
import io.gitlab.kazualex.m3wallpaper.system.visibleScreens
import io.gitlab.kazualex.m3wallpaper.ui.components.EmptyMessage
import io.gitlab.kazualex.m3wallpaper.ui.components.MediaPicture
import io.gitlab.kazualex.m3wallpaper.ui.library.UsedBadge
import io.gitlab.kazualex.m3wallpaper.ui.text

@Composable
fun PlaylistsTab(
    state: AppState,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null
) {
    if (state.playlists.isEmpty()) {
        EmptyMessage(
            icon = R.drawable.ic_playlists,
            title = stringResource(R.string.playlists_empty),
            text = stringResource(R.string.playlists_empty_text),
            modifier = modifier
        )
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (header != null) item { header() }
        items(state.playlists, key = { it.id }) { playlist ->
            PlaylistCard(playlist, state, onClick = { onOpen(playlist.id) }, modifier = Modifier.animateItem())
        }
    }
}

@Composable
private fun PlaylistCard(playlist: Playlist, state: AppState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val count = pluralStringResource(R.plurals.wallpaper_count, playlist.items.size, playlist.items.size)
    val rhythm = state.rhythmOf(playlist).text.replaceFirstChar { it.lowercase() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            PlaylistCover(state.mediaOf(playlist), Modifier.height(120.dp))
            Row(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(playlist.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "$count, $rhythm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.screensOfPlaylist(playlist.id, visibleScreens()).forEach {
                    UsedBadge(setOf(it), Modifier.size(32.dp))
                }
            }
        }
    }
}

/** The first pictures of a playlist, side by side. */
@Composable
fun PlaylistCover(media: List<Media>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHighest),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        media.take(COVER_PICTURES).forEach { MediaPicture(it, Modifier.weight(1f).fillMaxHeight()) }
    }
}

private const val COVER_PICTURES = 4

@Composable
fun NewPlaylistButton(onChange: (StateChange) -> Unit, onCreate: (String) -> Unit, modifier: Modifier = Modifier) {
    var isNaming by rememberSaveable { mutableStateOf(false) }
    MediumFloatingActionButton(
        onClick = { isNaming = true },
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.primary
    ) {
        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.new_playlist), Modifier.size(28.dp))
    }
    if (isNaming) NewPlaylistDialog(emptyList(), onChange, onCreate, onDismiss = { isNaming = false })
}
