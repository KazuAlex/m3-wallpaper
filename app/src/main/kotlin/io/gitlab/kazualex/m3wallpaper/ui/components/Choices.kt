// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.start
import io.gitlab.kazualex.m3wallpaper.ui.icon

/** One of the choices of a [SegmentedChoice]. */
data class Segment<T>(
    val value: T,
    val label: String,
    val description: String = label,
    @param:DrawableRes val icon: Int? = null
)

/** Choices side by side. The chosen one takes the shape of a pill. */
@Composable
fun <T> SegmentedChoice(segments: List<Segment<T>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        segments.forEachIndexed { index, segment ->
            val isSelected = segment.value == selected
            val start by animateDpAsState(if (isSelected || index == 0) 24.dp else 8.dp)
            val end by animateDpAsState(if (isSelected || index == segments.lastIndex) 24.dp else 8.dp)
            val color by animateColorAsState(
                MaterialTheme.colorScheme.run { if (isSelected) primary else surfaceContainerHighest }
            )
            Surface(
                color = color,
                contentColor = MaterialTheme.colorScheme.run { if (isSelected) onPrimary else onSurfaceVariant },
                shape = RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier
                        .selectable(isSelected, role = Role.RadioButton) { onSelect(segment.value) }
                        .height(48.dp)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    segment.icon?.let {
                        Icon(
                            painter = painterResource(it),
                            // Said here when there is no text next to it.
                            contentDescription = segment.description.takeIf { segment.label.isEmpty() },
                            modifier = Modifier.size(if (segment.label.isEmpty()) 24.dp else 20.dp)
                        )
                    }
                    if (segment.label.isNotEmpty()) {
                        Text(
                            text = segment.label,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            modifier = if (segment.description == segment.label) {
                                Modifier
                            } else {
                                Modifier.clearAndSetSemantics { contentDescription = segment.description }
                            }
                        )
                    }
                }
            }
        }
    }
}

/** A title and a subtitle on their own background, between two parts such as an icon and a switch. */
@Composable
fun OptionRow(
    title: String,
    subtitle: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    start: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(modifier)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        start()
        TitleAndSubtitle(title, subtitle, Modifier.weight(1f))
        end()
    }
}

@Composable
fun OptionRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    end: @Composable () -> Unit = {}
) {
    OptionRow(
        title = title,
        subtitle = subtitle,
        shape = shape,
        modifier = modifier,
        start = {
            // As wide as a picture, for the titles to be aligned.
            Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        end = end
    )
}

/** One of several choices, with more settings in [details] while it is selected. */
@Composable
fun RadioRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    isSelected: Boolean,
    shape: RoundedCornerShape,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    restColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    details: @Composable () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val color by animateColorAsState(if (isSelected) colors.primaryContainer else restColor)
    Surface(
        modifier = modifier,
        shape = if (isSelected) RoundedCornerShape(20.dp) else shape,
        color = color,
        contentColor = if (isSelected) colors.onPrimaryContainer else colors.onSurface
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(isSelected, isEnabled, Role.RadioButton, onClick = onSelect)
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
                if (isEnabled) {
                    RadioButton(
                        selected = isSelected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = colors.onPrimaryContainer,
                            unselectedColor = colors.onSurface
                        )
                    )
                } else {
                    Icon(painterResource(R.drawable.ic_close), null)
                }
            }
            Unfolding(isSelected) { details() }
        }
    }
}

@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    @DrawableRes icon: Int? = null
) {
    OptionRow(
        title = title,
        subtitle = subtitle,
        shape = shape,
        modifier = modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange),
        start = { icon?.let { Icon(painterResource(it), null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } }
    ) {
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun TitleAndSubtitle(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = 8.dp).semantics { heading() }
    )
}
