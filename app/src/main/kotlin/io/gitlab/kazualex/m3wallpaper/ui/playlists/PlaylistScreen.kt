// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.playlists

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.Playlist
import io.gitlab.kazualex.m3wallpaper.model.changePlaylist
import io.gitlab.kazualex.m3wallpaper.model.deletePlaylist
import io.gitlab.kazualex.m3wallpaper.model.mediaOf
import io.gitlab.kazualex.m3wallpaper.model.removeFromPlaylist
import io.gitlab.kazualex.m3wallpaper.model.rhythmOf
import io.gitlab.kazualex.m3wallpaper.model.screensOfPlaylist
import io.gitlab.kazualex.m3wallpaper.model.undelete
import io.gitlab.kazualex.m3wallpaper.system.visibleScreens
import io.gitlab.kazualex.m3wallpaper.ui.Page
import io.gitlab.kazualex.m3wallpaper.ui.components.GroupTitle
import io.gitlab.kazualex.m3wallpaper.ui.components.LocalMessages
import io.gitlab.kazualex.m3wallpaper.ui.components.MainButton
import io.gitlab.kazualex.m3wallpaper.ui.components.MediaPicture
import io.gitlab.kazualex.m3wallpaper.ui.components.OptionRow
import io.gitlab.kazualex.m3wallpaper.ui.components.PageFrame
import io.gitlab.kazualex.m3wallpaper.ui.components.SwitchRow
import io.gitlab.kazualex.m3wallpaper.ui.components.groupShape
import io.gitlab.kazualex.m3wallpaper.ui.durationText
import io.gitlab.kazualex.m3wallpaper.ui.nameRes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** What a playlist contains, and how it goes from a wallpaper to the next. */
@Composable
fun PlaylistScreen(
    playlist: Playlist,
    state: AppState,
    onChange: (StateChange) -> Unit,
    onOpen: (Page) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messages = LocalMessages.current
    val resources = LocalResources.current
    val list = rememberLazyListState()
    val visible = visibleScreens()
    val inUse = stringResource(R.string.in_use)
    val media = state.mediaOf(playlist)
    val drag = rememberMediaDrag(media.map { it.id }, list) { order ->
        // Without losing a file added or removed in the meantime.
        onChange { changePlaylist(playlist.id) { copy(items = items.sortedBy(order::indexOf)) } }
    }

    PageFrame(
        title = playlist.name,
        onClose = onBack,
        modifier = modifier,
        actions = {
            RenameButton(playlist, onChange)
            IconButton(
                onClick = {
                    if (state.screensOfPlaylist(playlist.id, visible).isNotEmpty()) {
                        messages.show(inUse)
                    } else {
                        onChange { deletePlaylist(playlist.id) }
                        onBack()
                        messages.show(resources.getString(R.string.playlist_deleted)) { onChange { undelete(state) } }
                    }
                }
            ) {
                Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_playlist))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (media.isNotEmpty()) {
                item(key = "cover") {
                    val shape = RoundedCornerShape(28.dp)
                    PlaylistCover(media, Modifier.padding(bottom = 10.dp).height(168.dp).clip(shape).animateItem())
                }
            }
            if (media.isNotEmpty()) {
                item(key = "set") {
                    MainButton(
                        text = stringResource(R.string.set_wallpaper),
                        onClick = { onOpen(Page.Preview(media.first().id, playlist.id)) },
                        modifier = Modifier.padding(bottom = 10.dp),
                        icon = R.drawable.ic_wallpaper_filled
                    )
                }
            }
            item(key = "rhythm") { RhythmButton(playlist, state, onChange, groupShape(0, 2)) }
            item(key = "shuffle") {
                SwitchRow(
                    icon = R.drawable.ic_shuffle,
                    title = stringResource(R.string.shuffle),
                    checked = playlist.shuffle,
                    onChange = { onChange { changePlaylist(playlist.id) { copy(shuffle = it) } } },
                    shape = groupShape(1, 2)
                )
            }
            item(key = "count") {
                CountAndAdd(media.size, onAdd = { onOpen(Page.AddToPlaylist(playlist.id)) })
            }
            if (media.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.playlist_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp)
                    )
                }
            }
            itemsIndexed(drag.order.mapNotNull(state::media), key = { _, it -> it.id }) { index, item ->
                PlaylistItem(
                    media = item,
                    shape = groupShape(index, media.size),
                    drag = drag,
                    onRemove = {
                        if (media.size == 1 && state.screensOfPlaylist(playlist.id, visible).isNotEmpty()) {
                            messages.show(inUse)
                        } else {
                            onChange { removeFromPlaylist(playlist.id, listOf(item.id)) }
                            messages.show(resources.getString(R.string.media_removed, item.name)) {
                                onChange { undelete(state) }
                            }
                        }
                    },
                    modifier = if (drag.dragged == item.id) Modifier else Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun RenameButton(playlist: Playlist, onChange: (StateChange) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { isOpen = true }) {
        Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.rename))
    }
    if (isOpen) {
        NameDialog(
            title = stringResource(R.string.rename),
            name = playlist.name,
            onSave = { onChange { changePlaylist(playlist.id) { copy(name = it) } } },
            onDismiss = { isOpen = false }
        )
    }
}

@Composable
private fun CountAndAdd(count: Int, onAdd: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        GroupTitle(pluralStringResource(R.plurals.wallpaper_count, count, count))
        FilledTonalButton(onAdd, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
            Icon(painterResource(R.drawable.ic_add), null, Modifier.padding(end = 8.dp).size(20.dp))
            Text(stringResource(R.string.add))
        }
    }
}

@Composable
private fun PlaylistItem(
    media: Media,
    shape: Shape,
    drag: MediaDrag,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDragged = drag.dragged == media.id
    val color by animateColorAsState(
        MaterialTheme.colorScheme.run { if (isDragged) secondaryContainer else surfaceContainer }
    )
    val elevation by animateDpAsState(if (isDragged) 6.dp else 0.dp)
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier.draggedItem(drag, media.id),
        shape = if (isDragged) RoundedCornerShape(16.dp) else shape,
        color = color,
        shadowElevation = elevation
    ) {
        Row(
            modifier = Modifier.heightIn(min = 72.dp).padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MediaPicture(media, Modifier.size(44.dp, 56.dp).clip(RoundedCornerShape(8.dp)))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = media.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(stringResource(media.kind.nameRes), media.durationText).joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tint
                )
            }
            IconButton(onRemove) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    stringResource(R.string.remove_media, media.name),
                    tint = tint
                )
            }
            DragHandle(drag, media.id, stringResource(R.string.move_media, media.name))
        }
    }
}
