// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.splash

import androidx.annotation.StyleRes
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.ThemeColor

/** The launch screen of the system in this color. */
@get:StyleRes
val ThemeColor.splashTheme
    get() = when (this) {
        ThemeColor.Red -> R.style.Theme_M3Wallpaper_Splash_Red
        ThemeColor.Pink -> R.style.Theme_M3Wallpaper_Splash_Pink
        ThemeColor.Purple -> R.style.Theme_M3Wallpaper_Splash_Purple
        ThemeColor.DeepPurple -> R.style.Theme_M3Wallpaper_Splash_DeepPurple
        ThemeColor.Indigo -> R.style.Theme_M3Wallpaper_Splash
        ThemeColor.Blue -> R.style.Theme_M3Wallpaper_Splash_Blue
        ThemeColor.Cyan -> R.style.Theme_M3Wallpaper_Splash_Cyan
        ThemeColor.Teal -> R.style.Theme_M3Wallpaper_Splash_Teal
        ThemeColor.Green -> R.style.Theme_M3Wallpaper_Splash_Green
        ThemeColor.LightGreen -> R.style.Theme_M3Wallpaper_Splash_LightGreen
        ThemeColor.Amber -> R.style.Theme_M3Wallpaper_Splash_Amber
        ThemeColor.DeepOrange -> R.style.Theme_M3Wallpaper_Splash_DeepOrange
    }
