// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.playlists

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.LONGEST_NAME
import io.gitlab.kazualex.m3wallpaper.model.Playlist
import io.gitlab.kazualex.m3wallpaper.model.addPlaylist
import io.gitlab.kazualex.m3wallpaper.model.addToPlaylist
import io.gitlab.kazualex.m3wallpaper.model.mediaOf
import io.gitlab.kazualex.m3wallpaper.model.removeFromPlaylist
import io.gitlab.kazualex.m3wallpaper.ui.components.LocalMessages
import io.gitlab.kazualex.m3wallpaper.ui.components.MediaPicture
import io.gitlab.kazualex.m3wallpaper.ui.components.Sheet
import io.gitlab.kazualex.m3wallpaper.ui.components.TitleAndSubtitle
import io.gitlab.kazualex.m3wallpaper.ui.components.groupShape
import io.gitlab.kazualex.m3wallpaper.ui.text
import java.util.UUID
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map

/** Creates a playlist of these files, then gives its id to [onCreate]. */
@Composable
fun NewPlaylistDialog(
    media: List<String>,
    onChange: (StateChange) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    NameDialog(
        title = stringResource(R.string.new_playlist),
        name = "",
        onSave = { name ->
            val playlist = Playlist(UUID.randomUUID().toString(), name, media)
            onChange { addPlaylist(playlist) }
            onCreate(playlist.id)
        },
        onDismiss = onDismiss,
        modifier = modifier
    )
}

/** Asks for the name of a playlist. Left empty, it gets a default one. */
@Composable
fun NameDialog(
    title: String,
    name: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val defaultName = stringResource(R.string.my_playlist)
    val field = rememberTextFieldState(name)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    fun save() {
        onDismiss()
        onSave(field.text.toString().trim().ifEmpty { defaultName })
    }

    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(title) },
        text = {
            TextField(
                state = field,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.name)) },
                placeholder = { Text(defaultName) },
                inputTransformation = InputTransformation.maxLengthTrim(LONGEST_NAME),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                onKeyboardAction = { save() },
                lineLimits = TextFieldLineLimits.SingleLine
            )
        },
        confirmButton = { TextButton(::save) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

/** Adds the picked files to a playlist, or to a new one whose id is then given to [onAdd]. */
@Composable
fun AddToPlaylistSheet(
    media: Set<String>,
    state: AppState,
    onChange: (StateChange) -> Unit,
    onAdd: (newPlaylist: String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messages = LocalMessages.current
    val resources = LocalResources.current
    var isNaming by rememberSaveable { mutableStateOf(false) }
    if (isNaming) {
        NewPlaylistDialog(state.library.map { it.id }.filter { it in media }, onChange, onAdd, onDismiss, modifier)
        return
    }
    Sheet(stringResource(R.string.add_to_playlist), onDismiss, modifier) { close ->
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val count = state.playlists.size + 1
            TargetRow(stringResource(R.string.new_playlist), "", groupShape(0, count), onClick = { isNaming = true }) {
                Box(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_add), null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            state.playlists.forEachIndexed { index, playlist ->
                val size = playlist.items.size
                TargetRow(
                    title = playlist.name,
                    subtitle = pluralStringResource(R.plurals.wallpaper_count, size, size),
                    shape = groupShape(index + 1, count),
                    onClick = {
                        val added = state.library.map { it.id }.filter { it in media && it !in playlist.items }
                        onChange { addToPlaylist(playlist.id, added) }
                        close()
                        onAdd(null)
                        if (added.isEmpty()) {
                            messages.show(resources.getString(R.string.already_in, playlist.name))
                        } else {
                            messages.show(resources.addedTo(playlist, added.size)) {
                                onChange { removeFromPlaylist(playlist.id, added) }
                            }
                        }
                    }
                ) {
                    MediaPicture(state.mediaOf(playlist).firstOrNull(), Modifier.fillMaxSize())
                }
            }
        }
    }
}

fun Resources.addedTo(playlist: Playlist, count: Int) =
    getQuantityString(R.plurals.added_to, count, count, playlist.name)

@Composable
private fun TargetRow(
    title: String,
    subtitle: String,
    shape: Shape,
    onClick: () -> Unit,
    picture: @Composable () -> Unit
) {
    Surface(onClick, shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))) { picture() }
            TitleAndSubtitle(title, subtitle, Modifier.weight(1f))
        }
    }
}
