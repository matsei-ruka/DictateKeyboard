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

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import dev.patrickgold.florisboard.FlorisImeService
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.dictate.DictateController
import dev.patrickgold.florisboard.dictate.overlay.DictateAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Drives [DictateController] from a hardware push-to-talk key (see [HardwarePttReceiver]).
 *
 * Output: into the focused text field when there is one, otherwise to the clipboard (Luca's request:
 * "se non sei su di un campo di testo copia su clipboard"). A dictation started into a field whose
 * connection is gone by the time the transcript arrives is copied to the clipboard as well, see
 * [DictateController].
 */
object HardwarePttController {
    private val machine = HardwarePttStateMachine()
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observing = false
    /** True while the current dictation was started by the PTT key. */
    @Volatile private var pttDictationActive = false
    @Volatile private var micForegroundRequested = false

    fun onEvent(context: Context, event: HardwarePttStateMachine.Event, nowMs: Long) {
        if (machine.isDuplicate(event, nowMs)) return
        main.post { handle(context, event, nowMs) }
    }

    private fun handle(context: Context, event: HardwarePttStateMachine.Event, nowMs: Long) {
        ensureObserver(context)
        val phase = currentPhase()
        val command = when (event) {
            HardwarePttStateMachine.Event.DOWN -> machine.onDown(nowMs, phase)
            HardwarePttStateMachine.Event.UP -> machine.onUp(nowMs, phase)
        }
        when (command) {
            HardwarePttStateMachine.Command.NONE -> Unit
            HardwarePttStateMachine.Command.START -> start(context)
            HardwarePttStateMachine.Command.STOP_AND_TRANSCRIBE -> {
                buzz(context, 40)
                DictateController.stopAndTranscribeOrWhenStarted(context)
            }
            HardwarePttStateMachine.Command.CANCEL_BUSY -> {
                buzz(context, 20)
                DictateController.onMicClick(context)
            }
        }
    }

    private fun currentPhase(): HardwarePttStateMachine.Phase = when (DictateController.state.value) {
        is DictateController.UiState.Recording -> HardwarePttStateMachine.Phase.RECORDING
        is DictateController.UiState.Transcribing, is DictateController.UiState.Rewording ->
            HardwarePttStateMachine.Phase.BUSY
        else -> if (DictateController.isStartingRecording()) {
            HardwarePttStateMachine.Phase.STARTING
        } else {
            HardwarePttStateMachine.Phase.IDLE
        }
    }

    private fun start(context: Context) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(context, R.string.dictate__ptt_mic_permission, Toast.LENGTH_LONG).show()
            machine.onDictationEnded()
            return
        }
        val target = PttOutputRules.targetForStart(isTextFieldFocused(context))
        if (target == DictateController.OutputTarget.CLIPBOARD) startMicForeground(context)
        pttDictationActive = true
        buzz(context, 30)
        DictateController.onMicClick(context, target)
    }

    /**
     * A text field is focused when the keyboard is bound to an editor that accepts text and the keyboard
     * window is on screen. With a hardware keyboard the window may show only the Smartbar, which still
     * counts as shown.
     */
    fun isTextFieldFocused(context: Context): Boolean = FlorisImeService.hasFocusedTextField()

    private fun startMicForeground(context: Context) {
        micForegroundRequested = true
        if (DictateAccessibilityService.isRunning) {
            // Already running and system-bound: promoting it avoids the background-start restriction.
            DictateAccessibilityService.startMicForegroundFromOutside()
        } else {
            PttMicForegroundService.start(context)
        }
    }

    private fun stopMicForeground(context: Context) {
        if (!micForegroundRequested) return
        micForegroundRequested = false
        DictateAccessibilityService.stopMicForegroundFromOutside()
        PttMicForegroundService.stop(context)
    }

    private fun endPttDictation(context: Context) {
        pttDictationActive = false
        machine.onDictationEnded()
        stopMicForeground(context)
    }

    private fun ensureObserver(context: Context) {
        if (observing) return
        observing = true
        scope.launch {
            DictateController.state.collect { state ->
                if (!pttDictationActive) return@collect
                val busy = state is DictateController.UiState.Recording ||
                    state is DictateController.UiState.Transcribing ||
                    state is DictateController.UiState.Rewording ||
                    DictateController.isStartingRecording()
                if (!busy) {
                    // Give a start that is still being set up a moment before deciding it ended.
                    main.postDelayed({
                        if (pttDictationActive && currentPhase() == HardwarePttStateMachine.Phase.IDLE) {
                            endPttDictation(context)
                        }
                    }, 300)
                }
            }
        }
    }

    private fun buzz(context: Context, ms: Long) {
        runCatching {
            val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(android.os.VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION") v.vibrate(ms)
            }
        }
    }
}
