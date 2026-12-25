// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.BatteryRules
import io.gitlab.kazualex.m3wallpaper.ui.components.SwitchRow
import io.gitlab.kazualex.m3wallpaper.ui.components.Unfolding
import io.gitlab.kazualex.m3wallpaper.ui.components.ValueSlider
import io.gitlab.kazualex.m3wallpaper.ui.components.groupShape

/** When the videos stop to save the battery. */
@Composable
fun BatterySettings(rules: BatteryRules, onChange: (BatteryRules) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val title = stringResource(R.string.pause_low)
        val below = stringResource(R.string.below_percent, rules.limit)
        Column(Modifier.clip(groupShape(0, 2)).background(MaterialTheme.colorScheme.surfaceContainer)) {
            SwitchRow(
                title = title,
                checked = rules.pausesWhenLow,
                onChange = { onChange(rules.copy(pausesWhenLow = it)) },
                shape = RectangleShape,
                subtitle = if (rules.pausesWhenLow) below else stringResource(R.string.videos_always_play)
            )
            Unfolding(rules.pausesWhenLow) {
                ValueSlider(
                    value = rules.limit,
                    range = BatteryRules.LIMITS,
                    label = title,
                    text = below,
                    onChange = { onChange(rules.copy(limit = it)) },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    step = BatteryRules.STEP
                )
            }
        }
        SwitchRow(
            title = stringResource(R.string.pause_saver),
            checked = rules.pausesInSaver,
            onChange = { onChange(rules.copy(pausesInSaver = it)) },
            shape = groupShape(1, 2),
            subtitle = stringResource(R.string.pause_saver_text)
        )
    }
}
