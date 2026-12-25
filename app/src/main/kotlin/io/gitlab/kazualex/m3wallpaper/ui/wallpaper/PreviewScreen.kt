// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.wallpaper

import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.media.blur
import io.gitlab.kazualex.m3wallpaper.model.Adjustment
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.Playlist
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.Wallpaper
import io.gitlab.kazualex.m3wallpaper.system.visibleScreens
import io.gitlab.kazualex.m3wallpaper.ui.Page
import io.gitlab.kazualex.m3wallpaper.ui.components.AnimatedPages
import io.gitlab.kazualex.m3wallpaper.ui.components.LocalMessages
import io.gitlab.kazualex.m3wallpaper.ui.components.MainButton
import io.gitlab.kazualex.m3wallpaper.ui.components.MessageHost
import io.gitlab.kazualex.m3wallpaper.ui.components.Segment
import io.gitlab.kazualex.m3wallpaper.ui.components.SegmentedChoice
import io.gitlab.kazualex.m3wallpaper.ui.components.ValueSlider
import io.gitlab.kazualex.m3wallpaper.ui.durationText
import io.gitlab.kazualex.m3wallpaper.ui.fileSize
import io.gitlab.kazualex.m3wallpaper.ui.filledIcon
import io.gitlab.kazualex.m3wallpaper.ui.icon
import io.gitlab.kazualex.m3wallpaper.ui.nameRes
import io.gitlab.kazualex.m3wallpaper.ui.playlists.RhythmButton
import kotlinx.coroutines.flow.map

/** The wallpaper on the whole screen, to adjust it before setting it. */
@Composable
fun PreviewScreen(
    page: Page.Preview,
    state: AppState,
    onChange: (StateChange) -> Unit,
    onSet: (Set<Screen>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playlist = page.playlistId?.let(state::playlist)
    val items = playlist?.items.orEmpty()
    var mediaId by rememberSaveable { mutableStateOf(page.mediaId) }
    val media = state.media(mediaId) ?: return
    var brightness by rememberSaveable { mutableIntStateOf(page.brightness) }
    var blur by rememberSaveable { mutableIntStateOf(page.blur) }
    var view by rememberSaveable { mutableStateOf(page.view) }
    var hasTools by rememberSaveable { mutableStateOf(true) }
    val adjustment = Adjustment(brightness, blur)
    val still = rememberStill(media, adjustment)
    val messages = LocalMessages.current
    val resources = LocalResources.current
    val setter = rememberWallpaperSetter(state, onChange) { screens ->
        onSet(screens)
        messages.show(resources.getString(screens.updatedRes))
    }

    fun turn(by: Int) {
        mediaId = items[(items.indexOf(mediaId) + by).mod(items.size)]
    }

    if (still != null) StatusBarIcons(areDark = still.isTopBright)
    Box(modifier.fillMaxSize()) {
        WallpaperView(media, adjustment, still, Modifier.fillMaxSize())
        AnimatedPages(view, { _, _ -> fadeIn() togetherWith fadeOut() }) {
            ScreenOverlay(it, still?.isBright == true)
        }
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = null,
                indication = null,
                onClickLabel = stringResource(R.string.toggle_tools)
            ) { hasTools = !hasTools }
        )
        AnimatedVisibility(hasTools, enter = slideInVertically { -it }, exit = slideOutVertically { -it }) {
            TopTools(
                view = view,
                onView = { view = it },
                onReset = {
                    brightness = 100
                    blur = 0
                }.takeIf { adjustment != Adjustment() },
                onBack = onBack
            )
        }
        AnimatedVisibility(
            visible = hasTools,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    Modifier.navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 16.dp)
                ) {
                    PreviewTitle(media, playlist, onTurn = ::turn)
                    AdjustmentSlider(
                        icon = R.drawable.ic_brightness,
                        name = stringResource(R.string.brightness),
                        text = stringResource(R.string.percent, brightness),
                        value = brightness,
                        range = Adjustment.BRIGHTNESS,
                        onChange = { brightness = it }
                    )
                    AdjustmentSlider(
                        icon = R.drawable.ic_blur,
                        name = stringResource(R.string.blur),
                        text = if (blur == 0) stringResource(R.string.none) else stringResource(R.string.percent, blur),
                        value = blur,
                        range = Adjustment.BLUR,
                        onChange = { blur = it }
                    )
                    if (playlist != null) {
                        RhythmButton(
                            playlist = playlist,
                            state = state,
                            onChange = onChange,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.padding(top = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }
                    SetButton(
                        suggested = page.view.takeIf { page.isForScreen },
                        onPick = { screens ->
                            val now = System.currentTimeMillis()
                            setter.set(Wallpaper(mediaId, playlist?.id, adjustment, now), screens)
                        }
                    )
                }
            }
        }
        MessageHost(Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

/** Here the status bar is over the wallpaper: its icons no longer follow the theme of the app. */
@Composable
private fun StatusBarIcons(areDark: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, areDark) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val before = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = areDark
        onDispose { bars.isAppearanceLightStatusBars = before }
    }
}

@Composable
private fun TopTools(view: Screen, onView: (Screen) -> Unit, onReset: (() -> Unit)?, onBack: () -> Unit) {
    val colors = IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    )
    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledIconButton(onBack, Modifier.size(48.dp), colors = colors) {
            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
        }
        SegmentedChoice(
            segments = Screen.entries.map {
                Segment(it, "", stringResource(it.nameRes), if (it == view) it.filledIcon else it.icon)
            },
            selected = view,
            onSelect = onView,
            modifier = Modifier.width(146.dp)
        )
        if (onReset == null) {
            Spacer(Modifier.size(48.dp))
        } else {
            FilledIconButton(onReset, Modifier.size(48.dp), colors = colors) {
                Icon(painterResource(R.drawable.ic_reset), stringResource(R.string.reset_adjustments))
            }
        }
    }
}

@Composable
private fun PreviewTitle(media: Media, playlist: Playlist?, onTurn: (Int) -> Unit) {
    val items = playlist?.items.orEmpty()
    val details = if (playlist == null) {
        listOfNotNull(stringResource(media.kind.nameRes), media.durationText, fileSize(media.bytes))
    } else {
        listOf(stringResource(R.string.place_in_list, items.indexOf(media.id) + 1, items.size), media.name)
    }
    Row(Modifier.heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = playlist?.name ?: media.name,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = details.joinToString(", "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (items.size > 1) {
            IconButton(onClick = { onTurn(-1) }) {
                Icon(painterResource(R.drawable.ic_skip_previous), stringResource(R.string.previous_wallpaper))
            }
            IconButton(onClick = { onTurn(1) }) {
                Icon(painterResource(R.drawable.ic_skip_next), stringResource(R.string.next_wallpaper))
            }
        }
    }
}

@Composable
private fun AdjustmentSlider(
    @DrawableRes icon: Int,
    name: String,
    text: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), null)
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
    ValueSlider(value, range, name, text, onChange, step = Adjustment.STEP)
}

@Composable
private fun SetButton(suggested: Screen?, onPick: (Set<Screen>?) -> Unit) {
    val visible = visibleScreens()
    val isUpToAndroid = visible.isEmpty() || (suggested != null && suggested !in visible)
    var isOpen by rememberSaveable { mutableStateOf(false) }
    MainButton(
        text = stringResource(R.string.set_wallpaper),
        onClick = { if (isUpToAndroid) onPick(null) else isOpen = true },
        modifier = Modifier.padding(top = 12.dp)
    )
    if (isOpen) ApplySheet(visible, suggested, onPick, onDismiss = { isOpen = false })
}
