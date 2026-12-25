// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.optimization

import android.Manifest.permission.POST_NOTIFICATIONS
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.get
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.FileInfo
import io.gitlab.kazualex.m3wallpaper.model.JobItem
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.OptimizationJob
import io.gitlab.kazualex.m3wallpaper.model.Step
import io.gitlab.kazualex.m3wallpaper.model.closeFinishedJob
import io.gitlab.kazualex.m3wallpaper.ui.components.ChangingIcon
import io.gitlab.kazualex.m3wallpaper.ui.components.MainButton
import io.gitlab.kazualex.m3wallpaper.ui.components.MediaPicture
import io.gitlab.kazualex.m3wallpaper.ui.components.OriginalPicture
import io.gitlab.kazualex.m3wallpaper.ui.components.PageFrame
import io.gitlab.kazualex.m3wallpaper.ui.components.groupShape
import io.gitlab.kazualex.m3wallpaper.ui.fileSize
import io.gitlab.kazualex.m3wallpaper.ui.icon
import io.gitlab.kazualex.m3wallpaper.ui.playlists.NewPlaylistDialog
import kotlin.math.abs
import kotlinx.coroutines.launch

/** The progress of an import, or of the files optimized again. Closing it does not stop them. */
@Composable
fun OptimizingScreen(
    state: AppState,
    onChange: (StateChange) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val job = state.job
    val isOver = job?.isOver == true
    fun close() {
        onChange { closeFinishedJob() }
        onBack()
    }

    var isNaming by rememberSaveable { mutableStateOf(false) }
    if (isNaming) {
        NewPlaylistDialog(
            media = job?.done.orEmpty().mapNotNull { it.mediaId },
            onChange = onChange,
            onCreate = {
                onChange { closeFinishedJob() }
                onOpenPlaylist(it)
            },
            onDismiss = { isNaming = false }
        )
    }

    BackHandler(onBack = ::close)
    PageFrame(
        title = stringResource(if (job?.isRedo == true) R.string.optimization else R.string.import_media),
        onClose = ::close,
        modifier = modifier,
        isTask = true,
        bottomBar = {
            ProgressButtons(
                isOver = isOver,
                onCreatePlaylist = { isNaming = true }.takeIf { job?.isRedo == false && job.done.isNotEmpty() },
                onClose = ::close
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(key = "progress") { ProgressCard(job, Modifier.padding(bottom = 10.dp)) }
            itemsIndexed(job?.items.orEmpty(), key = { index, _ -> index }) { index, item ->
                ItemRow(item, item.mediaId?.let(state::media), groupShape(index, job?.items.orEmpty().size))
            }
            item(key = "note") {
                Text(
                    text = stringResource(if (job?.isRedo == true) R.string.redo_note else R.string.import_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProgressCard(job: OptimizationJob?, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = when {
                    job?.isRedo == true -> stringResource(R.string.your_library)
                    job?.folder != null -> stringResource(R.string.from_folder, job.folder)
                    else -> stringResource(R.string.your_files)
                },
                style = MaterialTheme.typography.labelLarge
            )
            Text(
                text = progressTitle(job),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            val bar = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            val track = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
            if (job == null) {
                LinearWavyProgressIndicator(bar, trackColor = track)
            } else {
                val total = job.expected
                val progress by animateFloatAsState(if (total == 0) 1f else job.done.size.toFloat() / total)
                LinearWavyProgressIndicator({ progress }, bar, trackColor = track)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val isRedo = job?.isRedo == true
                val saved = job?.savedBytes ?: 0
                val part = Modifier.weight(1f)
                Figure(
                    value = "${job?.done.orEmpty().size}",
                    label = stringResource(if (isRedo) R.string.count_optimized else R.string.count_added),
                    modifier = part
                )
                Figure(
                    value = "${job?.skipped ?: 0}",
                    label = stringResource(if (isRedo) R.string.count_kept else R.string.count_known),
                    modifier = part
                )
                Figure(
                    value = fileSize(abs(saved)),
                    label = stringResource(if (saved < 0) R.string.more_space else R.string.space_saved),
                    modifier = part
                )
            }
        }
    }
}

@Composable
private fun progressTitle(job: OptimizationJob?): String {
    if (job == null) return stringResource(R.string.reading_files)
    val done = job.done.size
    return when {
        !job.isOver -> stringResource(R.string.optimizing, done + 1, job.expected)
        done == 0 && !job.isRedo -> stringResource(R.string.nothing_added)
        else -> finishedText(job)
    }
}

/** What a finished job brought. */
@Composable
fun finishedText(job: OptimizationJob): String {
    val text = if (job.isRedo) R.plurals.files_optimized else R.plurals.wallpapers_added
    return pluralStringResource(text, job.done.size, job.done.size)
}

@Composable
private fun Figure(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ItemRow(item: JobItem, media: Media?, shape: Shape) {
    val isSkipped = item.step.isOver && item.step != Step.Done
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(start = 12.dp, end = 16.dp)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val picture = Modifier.size(44.dp, 56.dp).clip(RoundedCornerShape(8.dp)).alpha(if (isSkipped) 0.5f else 1f)
            if (media != null) MediaPicture(media, picture) else OriginalPicture(item.uri, picture)
            Column(Modifier.weight(1f)) {
                Text(
                    text = media?.name ?: item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = itemText(item),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ChangingIcon(
                icon = item.step.icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.run {
                    if (item.step == Step.Working || item.step == Step.Done) primary else onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun itemText(item: JobItem) = when (item.step) {
    Step.Waiting -> stringResource(R.string.waiting)

    Step.Working -> when (item.codecs.size) {
        0 -> stringResource(R.string.reading_file)
        1 -> stringResource(R.string.converting_to, item.codecs.single().title)
        else -> stringResource(R.string.comparing, item.codecs.joinToString(", ") { it.title })
    }

    Step.Done -> "${infoText(item.before)} → ${infoText(item.after)}"

    Step.Duplicate -> stringResource(R.string.already_known)

    Step.Lost -> stringResource(R.string.original_lost)

    Step.Unreadable -> stringResource(R.string.unreadable)
}

/** Like "GIF 1.2 MB". */
@Composable
private fun infoText(info: FileInfo?) = if (info == null) "" else "${info.format} ${fileSize(info.bytes)}"

@get:DrawableRes
private val Step.icon
    get() = when (this) {
        Step.Waiting -> R.drawable.ic_timer
        Step.Working -> R.drawable.ic_compress
        Step.Done -> R.drawable.ic_check_circle
        Step.Duplicate -> R.drawable.ic_content_copy
        Step.Lost, Step.Unreadable -> R.drawable.ic_info
    }

@Composable
private fun ProgressButtons(isOver: Boolean, onCreatePlaylist: (() -> Unit)?, onClose: () -> Unit) {
    val context = LocalContext.current
    // Android asks before showing the notification of the files that go on without this page.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onClose() }
    Row(
        modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isOver) {
            if (onCreatePlaylist != null) {
                MainButton(
                    text = stringResource(R.string.create_playlist),
                    onClick = onCreatePlaylist,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.secondaryContainer
                )
            }
            MainButton(stringResource(R.string.done), onClose, Modifier.weight(1f))
        } else {
            MainButton(
                text = stringResource(R.string.continue_in_background),
                onClick = {
                    val asks = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        context.checkSelfPermission(POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    if (asks) permission.launch(POST_NOTIFICATIONS) else onClose()
                },
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.secondaryContainer
            )
        }
    }
}
