// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.Look
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Quality
import io.gitlab.kazualex.m3wallpaper.model.Rhythm
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.ThemeColor
import io.gitlab.kazualex.m3wallpaper.model.Trigger

@get:StringRes
val Look.nameRes
    get() = when (this) {
        Look.Light -> R.string.theme_light
        Look.Dark -> R.string.theme_dark
        Look.System -> R.string.theme_system
    }

@get:DrawableRes
val Look.icon
    get() = when (this) {
        Look.Light -> R.drawable.ic_light_mode
        Look.Dark -> R.drawable.ic_dark_mode
        Look.System -> R.drawable.ic_brightness_auto
    }

@get:StringRes
val ThemeColor.nameRes
    get() = when (this) {
        ThemeColor.Red -> R.string.color_red
        ThemeColor.Pink -> R.string.color_pink
        ThemeColor.Purple -> R.string.color_purple
        ThemeColor.DeepPurple -> R.string.color_deep_purple
        ThemeColor.Indigo -> R.string.color_indigo
        ThemeColor.Blue -> R.string.color_blue
        ThemeColor.Cyan -> R.string.color_cyan
        ThemeColor.Teal -> R.string.color_teal
        ThemeColor.Green -> R.string.color_green
        ThemeColor.LightGreen -> R.string.color_light_green
        ThemeColor.Amber -> R.string.color_amber
        ThemeColor.DeepOrange -> R.string.color_deep_orange
    }

@get:StringRes
val MediaKind.nameRes
    get() = when (this) {
        MediaKind.Image -> R.string.kind_image
        MediaKind.Animated -> R.string.kind_animated
        MediaKind.Video -> R.string.kind_video
    }

@get:DrawableRes
val Trigger.icon
    get() = when (this) {
        Trigger.Timer -> R.drawable.ic_timer
        Trigger.Unlock -> R.drawable.ic_unlock
        Trigger.DoubleTap -> R.drawable.ic_tap
    }

/** Like "Every 30 min". */
val Rhythm.text
    @Composable get() = when (trigger) {
        Trigger.Unlock -> stringResource(R.string.on_unlock)

        Trigger.DoubleTap -> stringResource(R.string.on_double_tap)

        Trigger.Timer -> when {
            minutes == 1 -> stringResource(R.string.every_minute)
            minutes < 60 -> stringResource(R.string.every_minutes, minutes)
            minutes == 60 -> stringResource(R.string.every_hour)
            minutes < 24 * 60 -> pluralStringResource(R.plurals.every_hours, minutes / 60, minutes / 60)
            else -> stringResource(R.string.every_day)
        }
    }

@get:StringRes
val Trigger.nameRes
    get() = when (this) {
        Trigger.Timer -> R.string.timer
        Trigger.Unlock -> R.string.unlock
        Trigger.DoubleTap -> R.string.double_tap
    }

@get:StringRes
val Quality.nameRes
    get() = when (this) {
        Quality.Small -> R.string.quality_small
        Quality.Balanced -> R.string.quality_balanced
        Quality.Best -> R.string.quality_best
    }

@get:StringRes
val Screen.nameRes
    get() = if (this == Screen.Home) R.string.home_screen else R.string.lock_screen

@get:DrawableRes
val Screen.icon
    get() = if (this == Screen.Home) R.drawable.ic_home else R.drawable.ic_lock

@get:DrawableRes
val Screen.filledIcon
    get() = if (this == Screen.Home) R.drawable.ic_home_filled else R.drawable.ic_lock_filled
