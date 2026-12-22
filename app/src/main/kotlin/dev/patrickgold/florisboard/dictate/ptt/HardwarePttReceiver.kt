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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock

/**
 * Receives the push-to-talk broadcasts a vendor sends to the "PTT app" chosen in its settings.
 *
 * Measured on a Unihertz Titan 2 Elite (Android 16, build V02.00.06): pressing the side key (Func1) in
 * "PTT key" mode sends an explicit broadcast with action [ACTION_PTT_DOWN] to the selected app, and
 * releasing it sends [ACTION_PTT_UP]; no extras, flags EXCLUDE_STOPPED_PACKAGES, and no activity is
 * launched, so the focused text field keeps focus.
 *
 * Declared exported in the manifest so the broadcast also starts the process when it is not running.
 */
class HardwarePttReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val event = when (intent.action) {
            ACTION_PTT_DOWN -> HardwarePttStateMachine.Event.DOWN
            ACTION_PTT_UP -> HardwarePttStateMachine.Event.UP
            else -> return
        }
        HardwarePttController.onEvent(context.applicationContext, event, SystemClock.elapsedRealtime())
    }

    companion object {
        const val ACTION_PTT_DOWN = "android.intent.action.PTT.down"
        const val ACTION_PTT_UP = "android.intent.action.PTT.up"
    }
}
