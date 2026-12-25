// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.playlists

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.Rhythm
import io.gitlab.kazualex.m3wallpaper.model.TIMER_MINUTES
import io.gitlab.kazualex.m3wallpaper.model.Trigger
import io.gitlab.kazualex.m3wallpaper.ui.components.MainButton
import io.gitlab.kazualex.m3wallpaper.ui.components.Sheet
import io.gitlab.kazualex.m3wallpaper.ui.components.Unfolding
import io.gitlab.kazualex.m3wallpaper.ui.components.ValueSlider
import io.gitlab.kazualex.m3wallpaper.ui.components.groupShape
import io.gitlab.kazualex.m3wallpaper.ui.icon
import io.gitlab.kazualex.m3wallpaper.ui.nameRes
import io.gitlab.kazualex.m3wallpaper.ui.text

/** What makes the wallpaper change. With a [default], null is one of the choices and means to follow it. */
@Composable
fun RhythmSheet(
    title: String,
    subtitle: String,
    rhythm: Rhythm?,
    onChange: (Rhythm?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    default: Rhythm? = null
) {
    val shown = rhythm ?: default ?: Rhythm()
    val count = Trigger.entries.size + if (default == null) 0 else 1
    Sheet(title, onDismiss, modifier, subtitle) { close ->
        Column(
            modifier = Modifier.selectableGroup().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (default != null) {
                RhythmRow(
                    icon = R.drawable.ic_settings,
                    title = stringResource(R.string.default_rhythm),
                    subtitle = default.text,
                    isSelected = rhythm == null,
                    shape = groupShape(0, count),
                    onSelect = { onChange(null) }
                )
            }
            Trigger.entries.forEachIndexed { index, trigger ->
                RhythmRow(
                    icon = trigger.icon,
                    title = stringResource(trigger.nameRes),
                    subtitle = when (trigger) {
                        Trigger.Timer -> shown.copy(trigger = Trigger.Timer).text
                        Trigger.Unlock -> stringResource(R.string.unlock_text)
                        Trigger.DoubleTap -> stringResource(R.string.double_tap_text)
                    },
                    isSelected = rhythm?.trigger == trigger,
                    shape = groupShape(index + count - Trigger.entries.size, count),
                    onSelect = { onChange(shown.copy(trigger = trigger)) }
                ) {
                    if (trigger == Trigger.Timer) TimerSlider(shown.minutes) { onChange(Rhythm(Trigger.Timer, it)) }
                }
            }
        }
        MainButton(stringResource(R.string.done), close, Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp))
    }
}

/** With more settings in [details] while it is selected. */
@Composable
private fun RhythmRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    isSelected: Boolean,
    shape: RoundedCornerShape,
    onSelect: () -> Unit,
    details: @Composable () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val color by animateColorAsState(if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh)
    Surface(
        shape = if (isSelected) RoundedCornerShape(20.dp) else shape,
        color = color,
        contentColor = if (isSelected) colors.onPrimaryContainer else colors.onSurface
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(isSelected, role = Role.RadioButton, onClick = onSelect)
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(painterResource(icon), null)
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium)
                }
                RadioButton(
                    selected = isSelected,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(
                        selectedColor = colors.onPrimaryContainer,
                        unselectedColor = colors.onSurface
                    )
                )
            }
            Unfolding(isSelected) { details() }
        }
    }
}

@Composable
private fun TimerSlider(minutes: Int, onChange: (Int) -> Unit) {
    val position = TIMER_MINUTES.indexOfLast { it <= minutes }.coerceAtLeast(0)
    ValueSlider(
        value = position,
        range = TIMER_MINUTES.indices,
        label = stringResource(R.string.timer),
        text = Rhythm(Trigger.Timer, minutes).text,
        onChange = { onChange(TIMER_MINUTES[it]) },
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)
    )
}
