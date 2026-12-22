/*
 * Copyright (C) 2026 DevEmperor (Dictate)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.dictate.ptt

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import dev.patrickgold.florisboard.R

/**
 * A microphone foreground service held only while a hardware-PTT dictation runs with no text field in
 * front (its result goes to the clipboard). Without a visible keyboard or activity, Android 14+ treats
 * microphone capture as background use and silences it unless a microphone foreground service runs.
 * Started from the PTT broadcast, which the system sends for a user action on the hardware key.
 */
class PttMicForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm?.createNotificationChannel(
                    NotificationChannel(CHANNEL, getString(R.string.dictate__ptt_notification_channel), NotificationManager.IMPORTANCE_LOW),
                )
            }
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, CHANNEL)
            } else {
                @Suppress("DEPRECATION") Notification.Builder(this)
            }
            val notification = builder
                .setSmallIcon(R.drawable.ic_dictate_overlay_mic)
                .setContentTitle(getString(R.string.dictate__ptt_notification_recording))
                .setOngoing(true)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIF_ID, notification)
            }
            running = true
        } catch (t: Throwable) {
            // Includes ForegroundServiceStartNotAllowedException: keep going, the capture may still work.
            running = false
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "dictate_ptt_recording"
        private const val NOTIF_ID = 0x505454
        @Volatile var running = false
            private set

        /** Returns false when the service could not even be started (caller carries on regardless). */
        fun start(context: Context): Boolean = runCatching {
            val intent = Intent(context, PttMicForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent) else context.startService(intent)
            true
        }.getOrDefault(false)

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, PttMicForegroundService::class.java)) }
        }
    }
}
