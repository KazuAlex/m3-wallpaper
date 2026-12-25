// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.Look
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.ThemeColor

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
