// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.system

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.background
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.DEFAULT_COLOR
import io.gitlab.kazualex.m3wallpaper.model.ThemeColor
import io.gitlab.kazualex.m3wallpaper.ui.theme.darkScheme
import io.gitlab.kazualex.m3wallpaper.ui.theme.lightScheme
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherIconTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun shownEntries() = context.packageManager.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName),
        0
    ).map { it.activityInfo.name.substringAfterLast('.') }

    @Test
    fun onlyOneIcon_isShownAtATime() {
        assertEquals(listOf(DEFAULT_COLOR.name), shownEntries())
        for (color in ThemeColor.entries + DEFAULT_COLOR) {
            setLauncherIcon(context, color)
            assertEquals(listOf(color.name), shownEntries())
        }
    }

    @Test
    @Config(sdk = [26])
    fun onlyOneIcon_isShownAtATimeOnOldPhones() = onlyOneIcon_isShownAtATime()

    @Test
    fun lightIcons_haveTheColorsOfTheTheme() = ThemeColor.entries.forEach { assertIconMatches(it, it.lightScheme) }

    @Test
    @Config(qualifiers = "night")
    fun darkIcons_haveTheColorsOfTheTheme() = ThemeColor.entries.forEach { assertIconMatches(it, it.darkScheme) }

    private fun assertIconMatches(color: ThemeColor, scheme: ColorScheme) {
        val manager = context.packageManager
        val entry = manager.getActivityInfo(launcherEntry(context, color), MATCH_DISABLED_COMPONENTS)
        val icon = entry.loadIcon(manager) as AdaptiveIconDrawable
        val foreground = icon.foreground.toBitmap(108, 108)
        assertEquals(color.name, scheme.primaryContainer.toArgb(), icon.background.toBitmap(108, 108).getPixel(54, 54))
        assertEquals(color.name, scheme.inversePrimary.toArgb(), foreground.getPixel(73, 45))
        assertEquals(color.name, scheme.primary.toArgb(), foreground.getPixel(42, 48))
        assertEquals(color.name, scheme.onPrimary.toArgb(), foreground.getPixel(50, 72))
    }
}
