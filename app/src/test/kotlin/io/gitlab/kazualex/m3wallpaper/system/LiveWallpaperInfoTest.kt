// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.system

import android.app.WallpaperInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.GET_META_DATA
import android.service.wallpaper.WallpaperService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveWallpaperInfoTest {
    /** Its button would open the app again, over the page where Android asks to confirm the wallpaper. */
    @Test
    fun liveWallpaper_hasNoSettingsButton() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent(WallpaperService.SERVICE_INTERFACE).setPackage(context.packageName)
        val service = context.packageManager.queryIntentServices(intent, GET_META_DATA).single()
        assertNull(WallpaperInfo(context, service).settingsActivity)
    }
}
