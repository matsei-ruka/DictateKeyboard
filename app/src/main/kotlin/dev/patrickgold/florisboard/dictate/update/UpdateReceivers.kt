/*
 * Copyright (C) 2026 Matsei Ruka (Dictate Voice spinoff)
 *
 * The self-update system is Righetta's (matsei-ruka/righetta), carried over with the package renamed.
 * Licensed under the Apache License, Version 2.0.
 */

package dev.patrickgold.florisboard.dictate.update

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import dev.patrickgold.florisboard.app.FlorisAppActivity
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The automatic check. Righetta schedules it through WorkManager every 12 hours; Dictate has no WorkManager
 * and the keyboard process is started by the system all day, so the same 12-hour rule is applied whenever
 * the app, the keyboard or the floating pill comes up: [maybeCheck] runs at most once per interval.
 */
object UpdateScheduler {
    private val INTERVAL_MS = TimeUnit.HOURS.toMillis(12)
    private var lastRunElapsed = Long.MIN_VALUE

    fun maybeCheck(context: Context, force: Boolean = false) {
        // Google Play builds are updated by Play only; the self-updater never runs there.
        if (dev.patrickgold.florisboard.BuildConfig.ARIANNE_PLAY) return
        val app = context.applicationContext
        val now = android.os.SystemClock.elapsedRealtime()
        synchronized(this) {
            if (!force && lastRunElapsed != Long.MIN_VALUE && now - lastRunElapsed < INTERVAL_MS) return
            lastRunElapsed = now
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // The preference store loads after the process starts; wait for it before reading a setting.
                (app as? dev.patrickgold.florisboard.FlorisApplication)?.preferenceStoreLoaded
                    ?.let { loaded -> loaded.first { it } }
                val prefs = UpdatePreferences().current()
                if (!prefs.autoUpdateCheck) return@launch
                // Restore the stored offer first so the banner shows at once, then ask the network.
                UpdateCoordinator(app).restore()
                UpdateCoordinator(app).check(manual = false)
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) throw error
            }
        }
    }
}

/** The Later / Skip / Update buttons on the update notification. */
class UpdateActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val coordinator = UpdateCoordinator(context)
                when (intent.action) {
                    ACTION_LATER -> coordinator.later()
                    ACTION_SKIP -> coordinator.skip()
                    ACTION_UPDATE -> context.startActivity(
                        Intent(context, FlorisAppActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            .putExtra(EXTRA_INSTALL_UPDATE, true),
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_UPDATE = "dev.ruka.dictatevoice.action.UPDATE_INSTALL"
        const val ACTION_LATER = "dev.ruka.dictatevoice.action.UPDATE_LATER"
        const val ACTION_SKIP = "dev.ruka.dictatevoice.action.UPDATE_SKIP"
        const val EXTRA_INSTALL_UPDATE = "dev.ruka.dictatevoice.extra.INSTALL_UPDATE"
    }
}

/** The PackageInstaller's answer: asks the system to show its confirmation when it wants one. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val session = intent.getIntExtra(EXTRA_SESSION, intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1))
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        UpdateLog.line("install", "session $session ${statusName(status)} $message".trim())
        UpdateLog.persist(context)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirm == null) {
                    UpdateLog.line("install", "ERROR missing user-action intent")
                    UpdateBus.status(UpdateStatus.Failed)
                    return
                }
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    val options = ActivityOptions.makeBasic()
                    if (Build.VERSION.SDK_INT >= 34) {
                        options.pendingIntentBackgroundActivityStartMode =
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    }
                    context.startActivity(confirm, options.toBundle())
                    UpdateLog.line("install", "opened the system install screen")
                } catch (error: Throwable) {
                    UpdateLog.error("install", error)
                    UpdateBus.status(UpdateStatus.Failed)
                }
                UpdateLog.persist(context)
            }
            PackageInstaller.STATUS_SUCCESS -> {
                UpdateBus.offer(null)
                UpdateBus.status(UpdateStatus.UpToDate)
            }
            else -> UpdateBus.status(UpdateStatus.Failed)
        }
    }

    companion object {
        const val EXTRA_SESSION = "dev.ruka.dictatevoice.INSTALL_SESSION"

        fun statusName(code: Int): String = when (code) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> "STATUS_PENDING_USER_ACTION"
            PackageInstaller.STATUS_SUCCESS -> "STATUS_SUCCESS"
            PackageInstaller.STATUS_FAILURE -> "STATUS_FAILURE"
            PackageInstaller.STATUS_FAILURE_ABORTED -> "STATUS_FAILURE_ABORTED"
            PackageInstaller.STATUS_FAILURE_BLOCKED -> "STATUS_FAILURE_BLOCKED"
            PackageInstaller.STATUS_FAILURE_CONFLICT -> "STATUS_FAILURE_CONFLICT"
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "STATUS_FAILURE_INCOMPATIBLE"
            PackageInstaller.STATUS_FAILURE_INVALID -> "STATUS_FAILURE_INVALID"
            PackageInstaller.STATUS_FAILURE_STORAGE -> "STATUS_FAILURE_STORAGE"
            else -> "STATUS_$code"
        }
    }
}
