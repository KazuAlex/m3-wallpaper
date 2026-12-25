// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.ui.components.MediaPicture
import io.gitlab.kazualex.m3wallpaper.ui.durationText
import io.gitlab.kazualex.m3wallpaper.ui.filledIcon
import io.gitlab.kazualex.m3wallpaper.ui.nameRes
import kotlinx.coroutines.flow.first

/** The files, three by three. With [selected], they show which ones are picked. */
@Composable
fun MediaGrid(
    library: List<Media>,
    selected: Set<String>?,
    onClick: (Media) -> Unit,
    onLongClick: ((Media) -> Unit)?,
    modifier: Modifier = Modifier,
    usedOn: (Media) -> Set<Screen> = { emptySet() }
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(112.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(library, key = { it.id }) { media ->
            MediaTile(
                media = media,
                isSelected = selected?.contains(media.id),
                usedOn = usedOn(media),
                onClick = { onClick(media) },
                onLongClick = onLongClick?.let { { it(media) } },
                modifier = Modifier.animateItem()
            )
        }
    }
}

@Composable
private fun MediaTile(
    media: Media,
    isSelected: Boolean?,
    usedOn: Set<Screen>,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val inset by animateDpAsState(if (isSelected == true) 10.dp else 0.dp)
    val radius by animateDpAsState(if (isSelected == true) 12.dp else 16.dp)
    val description = listOfNotNull(media.name, stringResource(media.kind.nameRes), media.durationText)
        .joinToString(", ")
    Box(
        modifier = modifier
            .height(188.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected == true) colors.primaryContainer else colors.surfaceContainerHigh)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics {
                contentDescription = description
                if (isSelected != null) this.selected = isSelected
            }
    ) {
        MediaPicture(media, Modifier.fillMaxSize().padding(inset).clip(RoundedCornerShape(radius)))
        if (media.kind != MediaKind.Image) KindTag(media, Modifier.align(Alignment.BottomStart).padding(8.dp))
        if (isSelected == null && usedOn.isNotEmpty()) {
            UsedBadge(usedOn, Modifier.align(Alignment.TopEnd).padding(8.dp).size(28.dp))
        }
        if (isSelected != null) Tick(isSelected, Modifier.align(Alignment.TopStart).padding(8.dp))
    }
}

/** How long a video lasts, or the format of an animated image. */
@Composable
private fun KindTag(media: Media, modifier: Modifier = Modifier) {
    val icon = if (media.kind == MediaKind.Video) R.drawable.ic_play else R.drawable.ic_animated_images
    Surface(modifier, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier.height(24.dp).padding(start = 4.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(icon), null, Modifier.size(16.dp))
            Text(media.durationText ?: media.original.format, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun Tick(isSelected: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val color by animateColorAsState(if (isSelected) colors.primary else Color.Black.copy(alpha = 0.32f))
    Box(
        modifier = modifier
            .size(24.dp)
            .background(color, CircleShape)
            .border(2.dp, if (isSelected) colors.primary else Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp), colors.onPrimary)
    }
}

/** Marks what is on the screens of the phone now. */
@Composable
fun UsedBadge(screens: Set<Screen>, modifier: Modifier = Modifier) {
    val icon = if (screens.size > 1) R.drawable.ic_wallpaper_filled else screens.first().filledIcon
    val description = stringResource(if (screens.size > 1) R.string.both_screens else screens.first().nameRes)
    Surface(modifier, shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
        Icon(painterResource(icon), description, Modifier.padding(5.dp))
    }
}
