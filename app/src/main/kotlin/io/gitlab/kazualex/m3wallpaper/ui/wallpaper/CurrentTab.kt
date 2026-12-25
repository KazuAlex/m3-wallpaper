// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.wallpaper

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.media.blur
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Battery
import io.gitlab.kazualex.m3wallpaper.model.BatteryRules
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Playlist
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.Wallpaper
import io.gitlab.kazualex.m3wallpaper.model.hasMotion
import io.gitlab.kazualex.m3wallpaper.model.hold
import io.gitlab.kazualex.m3wallpaper.model.next
import io.gitlab.kazualex.m3wallpaper.model.nextChangeOf
import io.gitlab.kazualex.m3wallpaper.model.playlistOf
import io.gitlab.kazualex.m3wallpaper.model.rhythmOf
import io.gitlab.kazualex.m3wallpaper.model.setSame
import io.gitlab.kazualex.m3wallpaper.model.wallpaperOn
import io.gitlab.kazualex.m3wallpaper.system.LocalWallpaperSystem
import io.gitlab.kazualex.m3wallpaper.system.OtherWallpaper
import io.gitlab.kazualex.m3wallpaper.system.Presence
import io.gitlab.kazualex.m3wallpaper.system.canAskForPictures
import io.gitlab.kazualex.m3wallpaper.ui.Page
import io.gitlab.kazualex.m3wallpaper.ui.components.BigButton
import io.gitlab.kazualex.m3wallpaper.ui.components.ChangingIcon
import io.gitlab.kazualex.m3wallpaper.ui.components.LocalMessages
import io.gitlab.kazualex.m3wallpaper.ui.components.Segment
import io.gitlab.kazualex.m3wallpaper.ui.components.SegmentedChoice
import io.gitlab.kazualex.m3wallpaper.ui.components.SwitchRow
import io.gitlab.kazualex.m3wallpaper.ui.fileSize
import io.gitlab.kazualex.m3wallpaper.ui.filledIcon
import io.gitlab.kazualex.m3wallpaper.ui.icon
import io.gitlab.kazualex.m3wallpaper.ui.nameRes
import io.gitlab.kazualex.m3wallpaper.ui.playlists.PlaylistRhythmSheet
import io.gitlab.kazualex.m3wallpaper.ui.text
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** What each screen of the phone shows now. */
@Composable
fun CurrentTab(
    state: AppState,
    target: Screen,
    onTarget: (Screen) -> Unit,
    onChange: (StateChange) -> Unit,
    onOpen: (Page) -> Unit,
    onPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Read again each time the app is opened. There is nothing to show before the first time.
    val presence = LocalWallpaperSystem.current.presence.collectAsStateWithLifecycle().value ?: return
    fun adjust(screen: Screen) {
        val wallpaper = state.wallpaperOn(screen) ?: return
        val (brightness, blur) = wallpaper.adjustment
        onOpen(Page.Preview(wallpaper.mediaId, wallpaper.playlistId, screen, brightness, blur, isForScreen = true))
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            Screen.entries.forEach { screen ->
                PhoneScreen(
                    screen = screen,
                    state = state,
                    presence = presence,
                    isSelected = screen == target,
                    onClick = {
                        when {
                            screen != target -> onTarget(screen)
                            state.isShownOn(screen, presence) -> adjust(screen)
                            else -> onPick()
                        }
                    },
                    // Not larger than on a phone held upright.
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = 200.dp)
                )
            }
        }
        SegmentedChoice(
            segments = Screen.entries.map {
                Segment(it, stringResource(it.nameRes), icon = if (it == target) it.filledIcon else it.icon)
            },
            selected = target,
            onSelect = onTarget
        )
        val battery by LocalWallpaperSystem.current.battery.collectAsStateWithLifecycle()
        if (state.battery.pauses(battery) && state.hasMotion(presence.screens)) {
            PausedCard(state.battery, battery, onAdjust = { onOpen(Page.Settings) })
        }
        val wallpaper = state.wallpaperOn(target)
        if (wallpaper != null && state.isShownOn(target, presence)) {
            WallpaperCard(wallpaper, target, state, onChange, onPick, onAdjust = { adjust(target) })
        } else {
            OtherWallpaperCard(presence.others[target], onPick)
        }
        if (presence.screens.isNotEmpty() && state.wallpapers.isNotEmpty()) SameSwitch(state, onChange)
    }
}

private fun AppState.isShownOn(screen: Screen, presence: Presence) =
    screen in presence.screens && wallpaperOn(screen) != null

@Composable
private fun PhoneScreen(
    screen: Screen,
    state: AppState,
    presence: Presence,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wallpaper = state.wallpaperOn(screen)
    val name = stringResource(screen.nameRes)
    if (wallpaper != null && state.isShownOn(screen, presence)) {
        val media = state.media(wallpaper.mediaId)
        val still = rememberStill(media, wallpaper.adjustment)
        MiniScreen(screen, "$name, ${media?.name}", isSelected, still?.isBright == true, onClick, modifier) {
            Crossfade(still, animationSpec = tween(FADE_MILLIS)) {
                if (it != null) Image(it.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            val battery by LocalWallpaperSystem.current.battery.collectAsStateWithLifecycle()
            if (state.battery.pauses(battery) && media != null && media.kind != MediaKind.Image) {
                Surface(
                    modifier = Modifier.align(Alignment.Center).size(48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.inverseSurface
                ) { Icon(painterResource(R.drawable.ic_pause), null, Modifier.padding(12.dp)) }
            }
        }
    } else {
        val other = presence.others[screen]
        val isBright = other?.colors?.firstOrNull()?.let { ColorUtils.calculateLuminance(it) > 0.5 } == true
        val title = other?.name ?: stringResource(R.string.wallpaper_of_phone)
        MiniScreen(screen, "$name, $title", isSelected, isBright, onClick, modifier) { OtherPicture(other) }
    }
}

private const val FADE_MILLIS = 600

/** The picture of a wallpaper that is not from this app, or at least its colors. */
@Composable
private fun OtherPicture(other: OtherWallpaper?) {
    val picture = remember(other) { other?.picture?.asImageBitmap() }
    val colors = other?.colors.orEmpty().map(::Color)
    if (picture != null) {
        Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } else if (colors.isNotEmpty()) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    if (colors.size ==
                        1
                    ) {
                        colors + colors
                    } else {
                        colors
                    }
                )
            )
        )
    }
}

/** Why the videos do not play. */
@Composable
private fun PausedCard(rules: BatteryRules, battery: Battery, onAdjust: () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_battery), null)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.videos_paused), style = MaterialTheme.typography.labelLarge)
                Text(
                    text = if (rules.isTooLow(battery)) {
                        stringResource(R.string.battery_below_limit, battery.level, rules.limit)
                    } else {
                        stringResource(R.string.battery_saver_on)
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            TextButton(onAdjust, colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)) {
                Text(stringResource(R.string.adjust))
            }
        }
    }
}

@Composable
private fun WallpaperCard(
    wallpaper: Wallpaper,
    screen: Screen,
    state: AppState,
    onChange: (StateChange) -> Unit,
    onPick: () -> Unit,
    onAdjust: () -> Unit
) {
    val media = state.media(wallpaper.mediaId) ?: return
    val playlist = state.playlistOf(wallpaper)
    InfoCard(
        kind = stringResource(if (playlist == null) media.kind.nameRes else R.string.playlist),
        title = playlist?.name ?: media.name
    ) {
        if (playlist == null) {
            val formats = setOf(media.original.format, media.format).joinToString(" → ")
            Text("$formats, ${fileSize(media.bytes)}", style = MaterialTheme.typography.bodyMedium)
        } else {
            PlaylistProgress(wallpaper, playlist, state, onChange)
        }
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BigButton(onPick, height = 48.dp) { CardButtonText(stringResource(R.string.change)) }
            BigButton(onAdjust, height = 48.dp, color = MaterialTheme.colorScheme.surface) {
                CardButtonText(stringResource(R.string.adjust))
            }
            Spacer(Modifier.weight(1f))
            if (playlist != null) {
                val isHeld = wallpaper.isHeld
                IconButton(onClick = { onChange { hold(screen, !isHeld, System.currentTimeMillis()) } }) {
                    ChangingIcon(
                        icon = if (isHeld) R.drawable.ic_play else R.drawable.ic_pause,
                        contentDescription = stringResource(
                            if (isHeld) R.string.resume_changing else R.string.stop_changing
                        ),
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = { onChange { next(screen, System.currentTimeMillis()) } }) {
                    Icon(painterResource(R.drawable.ic_skip_next), stringResource(R.string.next_wallpaper))
                }
            }
        }
    }
}

@Composable
private fun CardButtonText(text: String) =
    Text(text, Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelLarge, maxLines = 1)

@Composable
private fun InfoCard(kind: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(kind, style = MaterialTheme.typography.labelLarge)
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            content()
        }
    }
}

/** When the playlist goes on, and how long there is to wait. */
@Composable
private fun PlaylistProgress(
    wallpaper: Wallpaper,
    playlist: Playlist,
    state: AppState,
    onChange: (StateChange) -> Unit
) {
    var isRhythmOpen by rememberSaveable { mutableStateOf(false) }
    val rhythm = state.rhythmOf(playlist)
    val next = state.nextChangeOf(wallpaper)
    val now = rememberNow(PROGRESS_MILLIS)
    Column {
        Row(
            modifier = Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val label = stringResource(R.string.change_wallpaper)
            Surface(
                onClick = { isRhythmOpen = true },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.semantics { onClick(label, null) }
            ) {
                Row(
                    modifier = Modifier.height(32.dp).padding(start = 8.dp, end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painterResource(rhythm.trigger.icon), null, Modifier.size(18.dp))
                    Text(rhythm.text, style = MaterialTheme.typography.labelLarge)
                }
            }
            Text(
                text = when {
                    wallpaper.isHeld -> stringResource(R.string.on_hold)
                    next != null -> timeLeftText(next - now)
                    else -> ""
                },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (next != null) {
            val length = (next - wallpaper.changedAt).toFloat()
            LinearProgressIndicator(
                progress = { ((now - wallpaper.changedAt) / length).coerceIn(0.03f, 0.97f) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                drawStopIndicator = {}
            )
        }
    }
    if (isRhythmOpen) PlaylistRhythmSheet(playlist, state, onChange, onDismiss = { isRhythmOpen = false })
}

private const val PROGRESS_MILLIS = 5_000L

/** Like "Next in 12 min". */
@Composable
private fun timeLeftText(millis: Long): String {
    val minutes = ((millis + 59_999) / 60_000).toInt().coerceAtLeast(1)
    return if (minutes < 60) {
        stringResource(R.string.next_in_minutes, minutes)
    } else {
        stringResource(R.string.next_in_hours, minutes / 60, minutes % 60)
    }
}

@Composable
private fun OtherWallpaperCard(other: OtherWallpaper?, onPick: () -> Unit) {
    val system = LocalWallpaperSystem.current
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { system.refresh() }
    InfoCard(
        kind = stringResource(R.string.set_elsewhere),
        title = other?.name ?: stringResource(R.string.wallpaper_of_phone)
    ) {
        val canAsk = other != null && other.name == null && context.canAskForPictures()
        if (other?.picture == null && !canAsk) {
            Text(stringResource(R.string.only_colors), style = MaterialTheme.typography.bodyMedium)
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigButton(onPick, height = 48.dp) { CardButtonText(stringResource(R.string.change)) }
            if (canAsk) {
                BigButton(
                    onClick = { permission.launch(READ_EXTERNAL_STORAGE) },
                    height = 48.dp,
                    color = MaterialTheme.colorScheme.surface
                ) { CardButtonText(stringResource(R.string.show_picture)) }
            }
        }
    }
}

@Composable
private fun SameSwitch(state: AppState, onChange: (StateChange) -> Unit) {
    val messages = LocalMessages.current
    val resources = LocalResources.current
    val setter = rememberWallpaperSetter(state, onChange) { messages.show(resources.getString(it.updatedRes)) }
    val wallpaper = state.wallpaperOn(Screen.Home)
    SwitchRow(
        title = stringResource(R.string.same_wallpaper),
        checked = state.isSame,
        onChange = { isSame ->
            if (isSame) {
                if (wallpaper != null) setter.set(wallpaper, Screen.entries.toSet())
            } else {
                onChange { setSame(false) }
            }
        },
        shape = RoundedCornerShape(20.dp)
    )
}
