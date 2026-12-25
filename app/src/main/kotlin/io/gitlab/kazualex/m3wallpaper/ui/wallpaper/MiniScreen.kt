// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.wallpaper

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.ui.components.Logo
import java.text.SimpleDateFormat
import java.util.Date
import kotlinx.coroutines.delay

/** The width of the screen for which the overlay is drawn. */
private const val OVERLAY_WIDTH = 412f

/** What the phone shows over its wallpaper, simplified, at the scale of the place it has. */
@Composable
fun ScreenOverlay(screen: Screen, isBright: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val scaled = Density(constraints.maxWidth / OVERLAY_WIDTH)
        val color = if (isBright) Color.Black.copy(alpha = 0.87f) else Color.White
        val shadow = if (isBright) null else Shadow(Color.Black.copy(alpha = 0.5f), blurRadius = 8f)
        CompositionLocalProvider(
            LocalDensity provides scaled,
            LocalTextStyle provides LocalTextStyle.current.copy(color = color, shadow = shadow)
        ) {
            // Only there to look like the phone.
            Box(Modifier.fillMaxSize().clearAndSetSemantics {}) {
                if (screen == Screen.Home) HomeOverlay() else LockOverlay()
            }
        }
    }
}

@Composable
private fun BoxScope.HomeOverlay() {
    Text(
        text = dateText(rememberNow(MINUTE)),
        fontSize = 24.sp,
        lineHeight = 32.sp,
        modifier = Modifier.padding(start = 24.dp, top = 124.dp)
    )
    Column(
        modifier = Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        repeat(2) { row ->
            Row {
                repeat(4) { column ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (row == 0 && column == 0) {
                            Logo(Modifier.size(60.dp))
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.run {
                                    if ((row + column) % 2 == 0) secondaryContainer else primaryContainer
                                },
                                modifier = Modifier.size(60.dp),
                                content = {}
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.LockOverlay() {
    val now = rememberNow(MINUTE)
    val context = LocalContext.current
    Column(
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(dateText(now), fontSize = 22.sp, lineHeight = 28.sp)
        val time = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        Text(DateFormat.format(time, now).toString(), fontSize = 104.sp, lineHeight = 112.sp, letterSpacing = (-2).sp)
    }
    Row(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .padding(start = 32.dp, end = 32.dp, bottom = 40.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        repeat(2) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.size(56.dp),
                content = {}
            )
        }
    }
}

/** Like "Friday, December 25". */
@Composable
private fun dateText(now: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(now, locale) {
        SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd"), locale).format(Date(now))
            .replaceFirstChar { it.titlecase(locale) }
    }
}

private const val MINUTE = 60_000L

/** The current time, read again every [period] milliseconds, on the dot. */
@Composable
fun rememberNow(period: Long): Long {
    val now by produceState(System.currentTimeMillis(), period) {
        while (true) {
            delay(period - System.currentTimeMillis() % period)
            value = System.currentTimeMillis()
        }
    }
    return now
}

/** A small copy of a screen of the phone. */
@Composable
fun MiniScreen(
    screen: Screen,
    description: String,
    isSelected: Boolean,
    isBright: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    picture: @Composable BoxScope.() -> Unit
) {
    val ring by animateColorAsState(
        MaterialTheme.colorScheme.primary.copy(alpha = if (isSelected) 1f else 0f)
    )
    Box(
        modifier = modifier
            .aspectRatio(186f / 352f)
            .clip(RoundedCornerShape(32.dp))
            .border(3.dp, ring, RoundedCornerShape(32.dp))
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description }
    ) {
        val shape = RoundedCornerShape(26.dp)
        Box(
            Modifier.fillMaxSize().padding(
                6.dp
            ).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            picture()
            ScreenOverlay(screen, isBright)
        }
    }
}
