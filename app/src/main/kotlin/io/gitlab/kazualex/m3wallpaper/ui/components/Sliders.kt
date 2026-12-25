// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.components

import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/** Picks one value every [step]. [text] is how the current value is said aloud. */
@Composable
fun ValueSlider(
    value: Int,
    range: IntRange,
    label: String,
    text: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    step: Int = 1
) {
    val slider = rememberSliderState(
        value = value.toFloat(),
        trackRange = range.first.toFloat()..range.last.toFloat()
    )
    // The value may change without the finger, when it is reset.
    LaunchedEffect(value) { slider.value = value.toFloat() }
    Slider(
        state = slider,
        onValueChange = {
            val picked = (it / step).roundToInt() * step
            slider.value = picked.toFloat()
            if (picked != value) onChange(picked)
        },
        // From the edge of the screen, the finger moves the slider instead of going back.
        modifier = modifier.systemGestureExclusion().semantics {
            contentDescription = label
            stateDescription = text
        }
    )
}
