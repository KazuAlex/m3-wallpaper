// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.system

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.graphics.drawable.toBitmap
import io.gitlab.kazualex.m3wallpaper.model.Battery
import io.gitlab.kazualex.m3wallpaper.model.Screen
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Which [screens] show the wallpapers of this app, and what is on the [others]. */
data class Presence(
    val screens: Set<Screen> = emptySet(),
    val others: Map<Screen, OtherWallpaper> = emptyMap(),
    /** Whether the user picked both screens at once in the page of Android. */
    val isShared: Boolean = false
) {
    /** The screens that the user just picked there, when the app was already on the [old] ones: Android does not say. */
    fun pickedAfter(old: Set<Screen>) = if (isShared) screens else (screens - old).ifEmpty { screens }
}

/** A wallpaper set with another app. What the app may know of it depends on the version of Android. */
class OtherWallpaper(
    /** Of the live wallpaper. Null for a picture. */
    val name: String?,
    val picture: Bitmap?,
    /** Its main colors, when they are all that Android tells. */
    val colors: List<Int> = emptyList()
)

/** Until Android 12, a permission lets the app read the picture. Later versions keep it for the system. */
fun Context.canAskForPictures() = Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2 && !canReadPictures()

private fun Context.canReadPictures() = Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2 &&
    checkSelfPermission(READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

internal fun Context.readPresence(): Presence {
    val manager = WallpaperManager.getInstance(this)
    val ours = Screen.entries.filter { manager.infoOf(it)?.packageName == packageName }.toSet()
    return Presence(
        screens = ours,
        others = (Screen.entries - ours).associateWith { readOther(manager, it) },
        isShared = manager.flagOf(Screen.Lock) == WallpaperManager.FLAG_SYSTEM
    )
}

/** The lock screen has no wallpaper of its own when both screens have the same. */
private fun WallpaperManager.flagOf(screen: Screen) =
    if (screen == Screen.Lock && getWallpaperId(WallpaperManager.FLAG_LOCK) >= 0) {
        WallpaperManager.FLAG_LOCK
    } else {
        WallpaperManager.FLAG_SYSTEM
    }

/** Null for a picture. */
private fun WallpaperManager.infoOf(screen: Screen) = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> getWallpaperInfo(flagOf(screen))

    // Before Android 14, only a picture could be on the lock screen alone.
    flagOf(screen) == WallpaperManager.FLAG_LOCK -> null

    else -> wallpaperInfo
}

private fun Context.readOther(manager: WallpaperManager, screen: Screen): OtherWallpaper {
    val info = manager.infoOf(screen)
    val picture = when {
        info != null -> info.loadThumbnail(packageManager)?.toBitmap()
        canReadPictures() -> manager.readPicture(manager.flagOf(screen))
        else -> null
    }
    val colors = if (picture == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        manager.getWallpaperColors(manager.flagOf(screen))
            ?.run { listOfNotNull(primaryColor, secondaryColor, tertiaryColor).map { it.toArgb() } }
    } else {
        null
    }
    return OtherWallpaper(info?.loadLabel(packageManager)?.toString(), picture, colors.orEmpty())
}

/** Lint asks for the permissions of the later versions, on which this is never called. */
@SuppressLint("MissingPermission")
private fun WallpaperManager.readPicture(flag: Int): Bitmap? = try {
    getWallpaperFile(flag)?.use { file ->
        // As small as a preview needs.
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFileDescriptor(file.fileDescriptor, null, options)
        options.inSampleSize = (options.outHeight / PICTURE_HEIGHT).coerceAtLeast(1)
        options.inJustDecodeBounds = false
        BitmapFactory.decodeFileDescriptor(file.fileDescriptor, null, options)
    }
} catch (_: SecurityException) {
    null
}

private const val PICTURE_HEIGHT = 800

/** The battery now, then each time it changes. */
internal fun Context.batteryStates(): Flow<Battery> = callbackFlow {
    val power = getSystemService<PowerManager>()!!
    var level = 100
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_BATTERY_CHANGED) {
                val full = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, full) * 100 / full
            }
            trySend(Battery(level, power.isPowerSaveMode))
        }
    }
    val events = IntentFilter().apply {
        addAction(Intent.ACTION_BATTERY_CHANGED)
        addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
    }
    ContextCompat.registerReceiver(this@batteryStates, receiver, events, ContextCompat.RECEIVER_NOT_EXPORTED)
    awaitClose { unregisterReceiver(receiver) }
}
