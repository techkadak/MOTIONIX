package com.motionix.studio.export

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.motionix.studio.MainActivity
import com.motionix.studio.MotionixApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground Service keeping long 1080p/4K hardware exports alive when the screen turns off
 * or the user switches apps, with real progress & cancellation broadcast.
 */
class MotionixExportService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                _cancelRequested.value = true
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            ACTION_UPDATE_PROGRESS -> {
                val pct = intent.getIntExtra(EXTRA_PERCENT, 0)
                val stage = intent.getStringExtra(EXTRA_STAGE) ?: "Rendering video..."
                startForeground(NOTIFICATION_ID, buildNotification(stage, pct))
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            else -> {
                _cancelRequested.value = false
                startForeground(NOTIFICATION_ID, buildNotification("Preparing export...", 0))
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(stage: String, percent: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val cancelIntent = PendingIntent.getService(
            this, 1,
            Intent(this, MotionixExportService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, MotionixApplication.CHANNEL_EXPORT)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("MOTIONIX Export ($percent%)")
            .setContentText(stage)
            .setOngoing(true)
            .setProgress(100, percent.coerceIn(0, 100), percent == 0)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent)
            .build()
    }

    companion object {
        const val NOTIFICATION_ID = 4096
        const val ACTION_START = "com.motionix.studio.EXPORT_START"
        const val ACTION_UPDATE_PROGRESS = "com.motionix.studio.EXPORT_PROGRESS"
        const val ACTION_CANCEL = "com.motionix.studio.EXPORT_CANCEL"
        const val ACTION_STOP = "com.motionix.studio.EXPORT_STOP"
        const val EXTRA_PERCENT = "extra_percent"
        const val EXTRA_STAGE = "extra_stage"

        private val _cancelRequested = MutableStateFlow(false)
        val cancelRequested: StateFlow<Boolean> = _cancelRequested.asStateFlow()

        fun resetCancelFlag() {
            _cancelRequested.value = false
        }
    }
}
