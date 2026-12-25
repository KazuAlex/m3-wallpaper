// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.optimization

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Optimization
import io.gitlab.kazualex.m3wallpaper.model.Quality
import io.gitlab.kazualex.m3wallpaper.model.originalBytes
import io.gitlab.kazualex.m3wallpaper.model.outdated
import io.gitlab.kazualex.m3wallpaper.model.totalBytes
import io.gitlab.kazualex.m3wallpaper.system.LocalWallpaperSystem
import io.gitlab.kazualex.m3wallpaper.ui.Page
import io.gitlab.kazualex.m3wallpaper.ui.components.GroupTitle
import io.gitlab.kazualex.m3wallpaper.ui.components.MainButton
import io.gitlab.kazualex.m3wallpaper.ui.components.RadioRow
import io.gitlab.kazualex.m3wallpaper.ui.components.Segment
import io.gitlab.kazualex.m3wallpaper.ui.components.SegmentedChoice
import io.gitlab.kazualex.m3wallpaper.ui.components.SubPage
import io.gitlab.kazualex.m3wallpaper.ui.components.groupShape
import io.gitlab.kazualex.m3wallpaper.ui.fileSize
import io.gitlab.kazualex.m3wallpaper.ui.nameRes

/** How the files are made lighter. */
@Composable
fun OptimizationScreen(
    state: AppState,
    onChange: (StateChange) -> Unit,
    onOpen: (Page) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val system = LocalWallpaperSystem.current
    val settings = state.optimization
    fun change(settings: Optimization) = onChange { copy(optimization = settings) }
    SubPage(
        title = stringResource(R.string.optimization),
        onClose = onBack,
        modifier = modifier,
        bottomBar = { RedoButton(state, onOpen) }
    ) {
        SavedCard(state.library)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GroupTitle(stringResource(R.string.quality))
            SegmentedChoice(
                segments = Quality.entries.map { Segment(it, stringResource(it.nameRes)) },
                selected = settings.quality,
                onSelect = { change(settings.copy(quality = it)) }
            )
            Note(stringResource(settings.quality.textRes))
        }
        val (images, videos) = state.library.partition { it.kind == MediaKind.Image }
        CodecGroup(
            title = stringResource(R.string.videos_and_animated),
            icon = R.drawable.ic_movie,
            codecs = Codec.of(MediaKind.Video),
            selected = settings.videoCodec,
            library = videos,
            onSelect = { change(settings.copy(videoCodec = it)) }
        )
        CodecGroup(
            title = stringResource(R.string.filter_images),
            icon = R.drawable.ic_image,
            codecs = Codec.of(MediaKind.Image),
            selected = settings.imageCodec,
            library = images,
            onSelect = { change(settings.copy(imageCodec = it)) }
        )
        Note(stringResource(R.string.optimization_note, system.screen.width, system.screen.height))
    }
}

@Composable
private fun Note(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = 8.dp)
)

@Composable
private fun SavedCard(library: List<Media>) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val before = library.originalBytes
            val after = library.totalBytes
            Text(stringResource(R.string.space_saved_title), style = MaterialTheme.typography.labelLarge)
            Text(fileSize((before - after).coerceAtLeast(0)), style = MaterialTheme.typography.displaySmall)
            Text(
                text = stringResource(R.string.originals_and_app, fileSize(before), fileSize(after)),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/** With the codecs that the phone supports first. The others are there to say why they are missing. */
@Composable
private fun CodecGroup(
    title: String,
    @DrawableRes icon: Int,
    codecs: List<Codec>,
    selected: Codec?,
    library: List<Media>,
    onSelect: (Codec?) -> Unit
) {
    val supported = LocalWallpaperSystem.current.codecs
    val rows = listOf(null) + codecs.sortedBy { it !in supported }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupTitle(title)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            rows.forEachIndexed { index, codec ->
                val isSupported = codec == null || codec in supported
                RadioRow(
                    icon = if (codec == null) R.drawable.ic_auto else icon,
                    title = codec?.fullTitle ?: stringResource(R.string.automatic),
                    subtitle = when {
                        codec == null -> stringResource(R.string.automatic_text)
                        isSupported -> stringResource(R.string.same_codec)
                        else -> stringResource(R.string.unsupported_codec)
                    },
                    isSelected = codec == selected,
                    shape = groupShape(index, rows.size),
                    onSelect = { onSelect(codec) },
                    isEnabled = isSupported,
                    restColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    if (codec == null && library.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.library_codecs, library.formats()),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(start = 60.dp, end = 20.dp, bottom = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Like "3 in AVIF, 1 in WebP", from the most common. */
@Composable
private fun List<Media>.formats() = groupingBy { it.format }.eachCount().entries.sortedByDescending { it.value }
    .map { (format, count) -> stringResource(R.string.count_in_format, count, format) }.joinToString(", ")

@Composable
private fun RedoButton(state: AppState, onOpen: (Page) -> Unit) {
    val system = LocalWallpaperSystem.current
    val isBusy = state.job?.isOver == false
    val count = state.outdated.size
    MainButton(
        text = when {
            isBusy -> stringResource(R.string.see_progress)
            count > 0 -> pluralStringResource(R.plurals.redo_files, count, count)
            else -> stringResource(R.string.library_up_to_date)
        },
        onClick = {
            if (!isBusy) system.redo()
            onOpen(Page.Optimizing)
        },
        modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        enabled = isBusy || count > 0,
        icon = if (isBusy || count > 0) R.drawable.ic_compress else R.drawable.ic_check
    )
}

@get:StringRes
private val Quality.textRes
    get() = when (this) {
        Quality.Small -> R.string.quality_small_text
        Quality.Balanced -> R.string.quality_balanced_text
        Quality.Best -> R.string.quality_best_text
    }

/** Like "Balanced, automatic". */
val Optimization.text: String
    @Composable get() {
        val locale = LocalConfiguration.current.locales[0]
        val automatic = stringResource(R.string.automatic).replaceFirstChar { it.lowercase(locale) }
        val codecs = listOf(videoCodec, imageCodec).map { it?.title ?: automatic }.distinct()
        return "${stringResource(quality.nameRes)}, ${codecs.joinToString(" + ")}"
    }
