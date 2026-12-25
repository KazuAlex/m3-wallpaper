// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.theme

import android.content.Context
import android.util.TypedValue
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.DEFAULT_COLOR
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The system splash screen and the app icon read XML colors, which must match the Compose theme. */
@RunWith(AndroidJUnit4::class)
class ThemeColorsInXmlTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val light = DEFAULT_COLOR.lightScheme
    private val dark = DEFAULT_COLOR.darkScheme

    @Test
    fun lightPhone_matchesTheme() {
        assertSplashMatches(light, R.style.Theme_M3Wallpaper_Splash)
        assertSplashMatches(dark, R.style.Theme_M3Wallpaper_Splash_Dark)
        assertIconMatches(light)
    }

    @Test
    @Config(qualifiers = "night")
    fun darkPhone_matchesTheme() {
        assertSplashMatches(dark, R.style.Theme_M3Wallpaper_Splash)
        assertSplashMatches(light, R.style.Theme_M3Wallpaper_Splash_Light)
        assertIconMatches(dark)
    }

    private fun assertIconMatches(scheme: ColorScheme) {
        assertEquals(scheme.primaryContainer.toArgb(), context.getColor(R.color.icon_background))
        assertEquals(scheme.inversePrimary.toArgb(), context.getColor(R.color.icon_back))
        assertEquals(scheme.primary.toArgb(), context.getColor(R.color.icon_front))
        assertEquals(scheme.onPrimary.toArgb(), context.getColor(R.color.icon_picture))
    }

    private fun assertSplashMatches(scheme: ColorScheme, style: Int) {
        val theme = context.resources.newTheme().apply { applyStyle(style, true) }
        fun color(attribute: Int) = TypedValue().also { theme.resolveAttribute(attribute, it, true) }.data

        assertEquals(scheme.surface.toArgb(), color(androidx.core.splashscreen.R.attr.windowSplashScreenBackground))
        assertEquals(scheme.primaryContainer.toArgb(), color(R.attr.splashLogoBackground))
        assertEquals(scheme.inversePrimary.toArgb(), color(R.attr.splashLogoBack))
        assertEquals(scheme.primary.toArgb(), color(R.attr.splashLogoFront))
        assertEquals(scheme.onPrimary.toArgb(), color(R.attr.splashLogoPicture))
    }
}
