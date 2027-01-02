/*
 * Copyright (C) 2026 Matsei Ruka (Dictate Voice spinoff)
 *
 * The self-update system is Righetta's (matsei-ruka/righetta), carried over with the package renamed.
 * Licensed under the Apache License, Version 2.0.
 */

package dev.patrickgold.florisboard.dictate.update

import android.content.Context
import dev.patrickgold.florisboard.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the settings screen, the home banner and the notification ask of the updater. */
object UpdateActions {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The user was sent to the "install unknown apps" screen; the install goes on when they come back. */
    @Volatile
    private var installWhenPermitted = false

    fun check(context: Context) {
        if (BuildConfig.ARIANNE_PLAY) return
        val app = context.applicationContext
        UpdateLog.load(app)
        scope.launch { UpdateCoordinator(app).check(manual = true) }
    }

    fun restore(context: Context) {
        if (BuildConfig.ARIANNE_PLAY) return
        val app = context.applicationContext
        scope.launch { UpdateCoordinator(app).restore() }
    }

    fun accept(context: Context) {
        if (BuildConfig.ARIANNE_PLAY) return
        val app = context.applicationContext
        scope.launch {
            when (val result = UpdateCoordinator(app).install()) {
                is IntentOrNull.Settings -> {
                    installWhenPermitted = true
                    withContext(Dispatchers.Main) { runCatching { app.startActivity(result.intent) } }
                }
                IntentOrNull.None -> Unit
            }
        }
    }

    fun later(context: Context) {
        val app = context.applicationContext
        scope.launch { UpdateCoordinator(app).later() }
    }

    fun skip(context: Context) {
        val app = context.applicationContext
        scope.launch { UpdateCoordinator(app).skip() }
    }

    /** The settings app came to the front. */
    fun onResume(context: Context) {
        val app = context.applicationContext
        AppVisibility.resumed.set(true)
        UpdateNotifier.cancel(app)
        if (installWhenPermitted) {
            installWhenPermitted = false
            if (UpdateInstaller(app).canInstall()) accept(app)
        }
    }

    fun onPause() {
        AppVisibility.resumed.set(false)
    }
}
