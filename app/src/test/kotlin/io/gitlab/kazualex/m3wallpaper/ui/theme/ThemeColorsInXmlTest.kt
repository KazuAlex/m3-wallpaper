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
import io.gitlab.kazualex.m3wallpaper.model.ThemeColor
import io.gitlab.kazualex.m3wallpaper.ui.splash.splashTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The launch screen of the system reads XML colors, which must match the Compose theme. */
@RunWith(AndroidJUnit4::class)
class ThemeColorsInXmlTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun lightSplash_matchesTheme() = ThemeColor.entries.forEach { assertSplashMatches(it, it.lightScheme) }

    @Test
    @Config(qualifiers = "night")
    fun darkSplash_matchesTheme() = ThemeColor.entries.forEach { assertSplashMatches(it, it.darkScheme) }

    /** The first launch, and all of them before Android 12, only know the theme of the manifest. */
    @Test
    fun firstSplash_isInTheDefaultColor() = assertEquals(R.style.Theme_M3Wallpaper_Splash, DEFAULT_COLOR.splashTheme)

    private fun assertSplashMatches(color: ThemeColor, scheme: ColorScheme) {
        val theme = context.resources.newTheme().apply { applyStyle(color.splashTheme, true) }
        fun assertColor(expected: Int, attribute: Int) {
            val value = TypedValue().also { theme.resolveAttribute(attribute, it, true) }
            assertEquals(color.name, expected, value.data)
        }

        assertColor(scheme.surface.toArgb(), androidx.core.splashscreen.R.attr.windowSplashScreenBackground)
        assertColor(scheme.primaryContainer.toArgb(), R.attr.splashLogoBackground)
        assertColor(scheme.inversePrimary.toArgb(), R.attr.splashLogoBack)
        assertColor(scheme.primary.toArgb(), R.attr.splashLogoFront)
        assertColor(scheme.onPrimary.toArgb(), R.attr.splashLogoPicture)
    }
}
