// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import io.gitlab.kazualex.m3wallpaper.R

/** The app's logo in the chosen colors, on its round background. */
@Composable
fun Logo(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.clip(CircleShape).background(colors.primaryContainer)) {
        Icon(painterResource(R.drawable.logo_back), null, Modifier.matchParentSize(), colors.inversePrimary)
        Icon(painterResource(R.drawable.logo_front), null, Modifier.matchParentSize(), colors.primary)
        Icon(painterResource(R.drawable.logo_picture), null, Modifier.matchParentSize(), colors.onPrimary)
    }
}
