package com.motionix.studio

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MotionixApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val exportChannel = NotificationChannel(
                CHANNEL_EXPORT,
                "Video & 4K Export",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background hardware rendering and MP4 export progress"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(exportChannel)
        }
    }

    companion object {
        const val CHANNEL_EXPORT = "motionix_export_channel"
    }
}
