// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.library

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.get
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.delete
import io.gitlab.kazualex.m3wallpaper.model.originalBytes
import io.gitlab.kazualex.m3wallpaper.model.totalBytes
import io.gitlab.kazualex.m3wallpaper.system.LocalWallpaperSystem
import io.gitlab.kazualex.m3wallpaper.ui.components.EmptyMessage
import io.gitlab.kazualex.m3wallpaper.ui.fileSize
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** What is picked in the library, and which files it shows. */
@Stable
class LibraryState(filter: MutableState<MediaKind?>, selected: MutableState<Set<String>?>) {
    /** Null for all the files. */
    var filter by filter

    /** Null when no file can be picked: a tap then opens the file. */
    var selected by selected

    val isSelecting get() = selected != null

    fun filtered(library: List<Media>) = library.filter { filter == null || it.kind == filter }

    fun toggle(id: String) {
        val current = selected.orEmpty()
        selected = if (id in current) current - id else current + id
    }
}

@Composable
fun rememberLibraryState(): LibraryState {
    val filter = rememberSaveable { mutableStateOf<MediaKind?>(null) }
    val selected = rememberSaveable { mutableStateOf<Set<String>?>(null) }
    return remember(filter, selected) { LibraryState(filter, selected) }
}

@Composable
fun LibraryTab(
    library: List<Media>,
    state: LibraryState,
    onOpen: (Media) -> Unit,
    usedOn: (Media) -> Set<Screen>,
    modifier: Modifier = Modifier
) {
    if (library.isEmpty()) {
        EmptyMessage(
            icon = R.drawable.ic_library,
            title = stringResource(R.string.library_empty),
            text = stringResource(R.string.library_empty_text),
            modifier = modifier
        )
        return
    }
    Column(modifier.fillMaxSize()) {
        Filters(state.filter, onSelect = { state.filter = it })
        LibraryStats(library)
        MediaGrid(
            library = state.filtered(library),
            selected = state.selected,
            onClick = { if (state.isSelecting) state.toggle(it.id) else onOpen(it) },
            onLongClick = { state.toggle(it.id) },
            usedOn = usedOn
        )
    }
}

@Composable
private fun LibraryStats(library: List<Media>) {
    val saved = (library.originalBytes - library.totalBytes).coerceAtLeast(0)
    Text(
        text = pluralStringResource(
            R.plurals.library_stats,
            library.size,
            library.size,
            fileSize(library.totalBytes),
            fileSize(saved)
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
    )
}

@Composable
fun Filters(selected: MediaKind?, onSelect: (MediaKind?) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        (listOf(null) + MediaKind.entries).forEach { kind ->
            FilterChip(
                selected = kind == selected,
                onClick = { onSelect(kind) },
                label = { Text(stringResource(kind.filterRes)) },
                leadingIcon = if (kind != selected) {
                    null
                } else {
                    { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(FilterChipDefaults.IconSize)) }
                }
            )
        }
    }
}

/** The bar that takes the place of the title while files are picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionBar(
    count: Int,
    onAdd: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        modifier = modifier,
        title = { Text(pluralStringResource(R.plurals.selected, count, count)) },
        navigationIcon = {
            IconButton(onCancel) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.cancel))
            }
        },
        actions = {
            IconButton(onAdd, enabled = count > 0) {
                Icon(painterResource(R.drawable.ic_playlist_add), stringResource(R.string.add_to_playlist))
            }
            IconButton(onDelete, enabled = count > 0) {
                Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    )
}

/** Picks a folder, or pictures and videos, to import. Only opens the current import when there is one. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ImportMenu(isImporting: Boolean, onImport: () -> Unit, modifier: Modifier = Modifier) {
    val system = LocalWallpaperSystem.current
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val folders = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        if (folder != null) {
            system.importFolder(folder)
            onImport()
        }
    }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) {
            system.importFiles(uris)
            onImport()
        }
    }
    fun pick(launch: () -> Unit) {
        isOpen = false
        if (isImporting) onImport() else launch()
    }

    BackHandler(isOpen) { isOpen = false }
    FloatingActionButtonMenu(
        expanded = isOpen,
        modifier = modifier,
        button = {
            val description = stringResource(if (isOpen) R.string.close_import_menu else R.string.import_media)
            ToggleFloatingActionButton(
                checked = isOpen,
                onCheckedChange = { isOpen = it },
                containerSize = ToggleFloatingActionButtonDefaults.containerSizeMedium(),
                containerCornerRadius = ToggleFloatingActionButtonDefaults.containerCornerRadiusMedium(),
                containerColor = ToggleFloatingActionButtonDefaults.containerColor(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.semantics { contentDescription = description }
            ) {
                Icon(
                    painter = painterResource(if (checkedProgress > 0.5f) R.drawable.ic_close else R.drawable.ic_add),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    ) {
        FloatingActionButtonMenuItem(
            onClick = { pick { folders.launch(null) } },
            icon = { Icon(painterResource(R.drawable.ic_folder), null) },
            text = { Text(stringResource(R.string.import_folder)) }
        )
        FloatingActionButtonMenuItem(
            onClick = {
                pick { files.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
            },
            icon = { Icon(painterResource(R.drawable.ic_library), null) },
            text = { Text(stringResource(R.string.images_and_videos)) }
        )
    }
}

@get:StringRes
private val MediaKind?.filterRes
    get() = when (this) {
        null -> R.string.filter_all
        MediaKind.Image -> R.string.filter_images
        MediaKind.Animated -> R.string.filter_animated
        MediaKind.Video -> R.string.filter_videos
    }
