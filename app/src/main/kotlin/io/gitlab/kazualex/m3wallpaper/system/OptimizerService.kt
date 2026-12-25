// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.system

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.gitlab.kazualex.m3wallpaper.MainActivity
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.OptimizationJob
import io.gitlab.kazualex.m3wallpaper.model.start
import io.gitlab.kazualex.m3wallpaper.wallpaperApplication
import kotlin.math.min
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Keeps the app running while it optimizes files, even if the user leaves it. */
class OptimizerService : Service() {
    private val scope = MainScope()
    private var work: Job? = null
    private var lastStart = 0

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStart = startId
        show(null)
        if (work == null) {
            work = scope.launch {
                val updates = launch { wallpaperApplication.repository.states.collect { show(it.job) } }
                do {
                    val handled = lastStart
                    wallpaperApplication.system.optimizer.run()
                    // Unless another job started in the meantime.
                } while (!stopSelfResult(handled))
                updates.cancel()
            }
        }
        return START_NOT_STICKY
    }

    private fun show(job: OptimizationJob?) {
        // Not with ServiceCompat, which ignores the type for media.
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM -> startForeground(
                NOTIFICATION,
                notification(job),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
            )

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                startForeground(NOTIFICATION, notification(job), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

            else -> startForeground(NOTIFICATION, notification(job))
        }
    }

    private fun notification(job: OptimizationJob?): Notification {
        val channel = NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
            .setName(getString(R.string.optimization))
            .build()
        NotificationManagerCompat.from(this).createNotificationChannel(channel)
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val count = job?.expected ?: 0
        val done = job?.done?.size ?: 0
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_library)
            .setContentTitle(getString(R.string.optimizing, min(done + 1, count), count))
            .setProgress(count, done, count == 0)
            .setContentIntent(open)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /** Android limits the time of this service in a day. The job goes on the next time the app opens. */
    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()

    override fun onDestroy() = scope.cancel()

    companion object {
        private const val CHANNEL = "optimization"
        private const val NOTIFICATION = 1

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, OptimizerService::class.java))
            } catch (_: IllegalStateException) {
                // The app left the screen in the meantime. The job goes on the next time it opens.
            }
        }
    }
}
