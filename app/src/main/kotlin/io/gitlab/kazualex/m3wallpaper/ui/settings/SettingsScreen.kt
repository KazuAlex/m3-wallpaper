// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.LANGUAGES
import io.gitlab.kazualex.m3wallpaper.model.Look
import io.gitlab.kazualex.m3wallpaper.model.Rhythm
import io.gitlab.kazualex.m3wallpaper.model.ThemeColor
import io.gitlab.kazualex.m3wallpaper.model.appLanguage
import io.gitlab.kazualex.m3wallpaper.model.setRhythm
import io.gitlab.kazualex.m3wallpaper.ui.Page
import io.gitlab.kazualex.m3wallpaper.ui.components.GroupTitle
import io.gitlab.kazualex.m3wallpaper.ui.components.Logo
import io.gitlab.kazualex.m3wallpaper.ui.components.OptionRow
import io.gitlab.kazualex.m3wallpaper.ui.components.Segment
import io.gitlab.kazualex.m3wallpaper.ui.components.SegmentedChoice
import io.gitlab.kazualex.m3wallpaper.ui.components.SubPage
import io.gitlab.kazualex.m3wallpaper.ui.components.groupShape
import io.gitlab.kazualex.m3wallpaper.ui.icon
import io.gitlab.kazualex.m3wallpaper.ui.nameRes
import io.gitlab.kazualex.m3wallpaper.ui.optimization.text
import io.gitlab.kazualex.m3wallpaper.ui.playlists.RhythmSheet
import io.gitlab.kazualex.m3wallpaper.ui.text
import io.gitlab.kazualex.m3wallpaper.ui.theme.M3WallpaperTheme
import io.gitlab.kazualex.m3wallpaper.ui.theme.seed
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map

@Composable
fun SettingsScreen(
    state: AppState,
    onChange: (StateChange) -> Unit,
    onOpen: (Page) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    SubPage(stringResource(R.string.settings), onBack, modifier) {
        IconCard()
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GroupTitle(stringResource(R.string.theme))
            SegmentedChoice(
                segments = Look.entries.map { Segment(it, stringResource(it.nameRes), icon = it.icon) },
                selected = state.look,
                onSelect = { onChange { copy(look = it) } }
            )
        }
        Column {
            GroupTitle(stringResource(R.string.main_color))
            Text(
                text = stringResource(R.string.main_color_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 12.dp)
            )
            ColorPicker(state.color, onSelect = { onChange { copy(color = it) } })
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GroupTitle(stringResource(R.string.tab_playlists))
            DefaultTimerRow(
                rhythm = state.rhythm,
                onChange = { onChange { setRhythm(null, it, System.currentTimeMillis()) } }
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GroupTitle(stringResource(R.string.battery))
            BatterySettings(state.battery, onChange = { onChange { copy(battery = it) } })
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            OptionRow(
                icon = R.drawable.ic_compress,
                title = stringResource(R.string.optimization),
                subtitle = state.optimization.text,
                shape = groupShape(0, 2),
                modifier = Modifier.clickable { onOpen(Page.Optimization) }
            )
            LanguageRow(groupShape(1, 2))
        }
        AboutRow(onOpen = { onOpen(Page.About) })
    }
}

/** The app icon as it will be in the launcher. */
@Composable
private fun IconCard() {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.app_icon), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.app_icon_text), style = MaterialTheme.typography.bodyMedium)
            }
            Logo(Modifier.background(MaterialTheme.colorScheme.surface, CircleShape).padding(4.dp).size(64.dp))
        }
    }
}

@Composable
private fun ColorPicker(selected: ThemeColor, onSelect: (ThemeColor) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ThemeColor.entries.chunked(COLORS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { Swatch(it, it == selected, onClick = { onSelect(it) }, modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Swatch(color: ThemeColor, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val outerRadius by animateDpAsState(if (isSelected) 20.dp else 28.dp)
    val innerRadius by animateDpAsState(if (isSelected) 13.dp else 21.dp)
    val ring = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .border(3.dp, ring, RoundedCornerShape(outerRadius))
                .padding(7.dp)
                .background(color.seed, RoundedCornerShape(innerRadius)),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                val tint = if (color.seed.luminance() > LIGHT_SEED) Color.Black else Color.White
                Icon(painterResource(R.drawable.ic_check), null, tint = tint)
            }
        }
        Text(
            text = stringResource(color.nameRes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.run { if (isSelected) onSurface else onSurfaceVariant },
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DefaultTimerRow(rhythm: Rhythm, onChange: (Rhythm) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    OptionRow(
        icon = rhythm.trigger.icon,
        title = stringResource(R.string.default_timer),
        subtitle = rhythm.text,
        shape = groupShape(0, 1),
        modifier = Modifier.clickable { isOpen = true }
    )
    if (isOpen) {
        RhythmSheet(
            title = stringResource(R.string.default_timer),
            subtitle = stringResource(R.string.default_timer_text),
            rhythm = rhythm,
            onChange = { onChange(it ?: rhythm) },
            onDismiss = { isOpen = false }
        )
    }
}

@Composable
private fun LanguageRow(shape: Shape) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val current = LocalConfiguration.current.locales[0].appLanguage
    OptionRow(
        icon = R.drawable.ic_translate,
        title = stringResource(R.string.language),
        subtitle = LANGUAGES.getValue(current),
        shape = shape,
        modifier = Modifier.clickable { isOpen = true }
    )
    if (isOpen) {
        AlertDialog(
            onDismissRequest = { isOpen = false },
            title = { Text(stringResource(R.string.language)) },
            text = {
                Column(Modifier.selectableGroup()) {
                    LANGUAGES.forEach { (code, name) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(code == current, role = Role.RadioButton) {
                                    isOpen = false
                                    // Same setting as the one in the phone's own settings.
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
                                }
                                .height(56.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = code == current, onClick = null)
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun AboutRow(onOpen: () -> Unit) {
    OptionRow(
        start = { Logo(Modifier.size(48.dp)) },
        title = stringResource(R.string.app_name),
        subtitle = stringResource(R.string.about_text),
        shape = groupShape(0, 1),
        modifier = Modifier.clickable(onClick = onOpen)
    ) {
        Icon(painterResource(R.drawable.ic_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val COLORS_PER_ROW = 4

/** Above this luminance, a black check mark is easier to see than a white one. */
private const val LIGHT_SEED = 0.3f

@PreviewLightDark
@Composable
private fun SettingsPreview() {
    M3WallpaperTheme { SettingsScreen(AppState(), onChange = {}, onOpen = {}, onBack = {}) }
}
