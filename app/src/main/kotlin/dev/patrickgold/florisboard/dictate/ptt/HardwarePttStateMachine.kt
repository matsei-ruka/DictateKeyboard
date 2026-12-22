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

/**
 * Turns the press ([Event.DOWN]) and release ([Event.UP]) of a hardware push-to-talk key into dictation
 * commands, so that both ways of using such a key work without a setting:
 *
 *  - **Hold to talk:** hold the key, speak, let go. A press held for at least [holdThresholdMs] ends the
 *    recording on release and sends it for transcription.
 *  - **Tap to toggle:** a quick tap starts recording and letting go keeps it running; the next press
 *    stops it and sends it (that press's release is ignored).
 *
 * While a transcription (or rewording) is running, a press cancels it, like a tap on the mic button.
 *
 * Pure Kotlin and free of Android types, so it is unit-tested directly ([HardwarePttStateMachineTest]).
 */
class HardwarePttStateMachine(
    private val holdThresholdMs: Long = HOLD_THRESHOLD_MS,
    private val dedupWindowMs: Long = DEDUP_WINDOW_MS,
) {
    enum class Event { DOWN, UP }

    /** What the dictation pipeline is doing when the key event arrives. */
    enum class Phase { IDLE, STARTING, RECORDING, BUSY }

    enum class Command {
        NONE,
        /** Start a new recording. */
        START,
        /** Stop the running recording and transcribe it. */
        STOP_AND_TRANSCRIBE,
        /** Cancel the transcription / rewording in flight. */
        CANCEL_BUSY,
    }

    private var lastDownAt = Long.MIN_VALUE
    private var lastUpAt = Long.MIN_VALUE

    /** When the press that started (or tried to start) the current recording happened. */
    private var pressStartedAt: Long? = null
    /** True between a DOWN and its UP. */
    private var keyHeld = false
    /** Set when a DOWN acted as "stop" or "cancel"; its matching UP must do nothing. */
    private var ignoreNextUp = false
    /** True once a quick tap released the key while the recording it started keeps running. */
    private var latchedByTap = false

    /**
     * Drops the duplicate delivery of one physical event. The same press reaches both a manifest and a
     * runtime receiver when both are registered (measured 1–3 ms apart on a Titan 2 Elite); two real
     * presses are never that close.
     */
    fun isDuplicate(event: Event, nowMs: Long): Boolean {
        val last = if (event == Event.DOWN) lastDownAt else lastUpAt
        val duplicate = last != Long.MIN_VALUE && nowMs - last in 0 until dedupWindowMs
        if (!duplicate) {
            if (event == Event.DOWN) lastDownAt = nowMs else lastUpAt = nowMs
        }
        return duplicate
    }

    fun onDown(nowMs: Long, phase: Phase): Command {
        keyHeld = true
        return when (phase) {
            Phase.BUSY -> {
                ignoreNextUp = true
                Command.CANCEL_BUSY
            }
            Phase.RECORDING, Phase.STARTING -> {
                // A press while the key is still held is not a new press (duplicate beyond the window).
                if (!latchedByTap && pressStartedAt != null && !releasedAfterStart()) {
                    Command.NONE
                } else {
                    ignoreNextUp = true
                    latchedByTap = false
                    pressStartedAt = null
                    Command.STOP_AND_TRANSCRIBE
                }
            }
            Phase.IDLE -> {
                ignoreNextUp = false
                latchedByTap = false
                pressStartedAt = nowMs
                releasedBeforeRecording = false
                Command.START
            }
        }
    }

    private var releasedBeforeRecording = false

    private fun releasedAfterStart(): Boolean = releasedBeforeRecording

    fun onUp(nowMs: Long, phase: Phase): Command {
        keyHeld = false
        if (ignoreNextUp) {
            ignoreNextUp = false
            return Command.NONE
        }
        val startedAt = pressStartedAt ?: return Command.NONE
        if (phase != Phase.RECORDING && phase != Phase.STARTING) {
            // The start never took (missing permission, no provider, …) — forget this press.
            pressStartedAt = null
            return Command.NONE
        }
        val heldFor = nowMs - startedAt
        return if (heldFor >= holdThresholdMs) {
            pressStartedAt = null
            Command.STOP_AND_TRANSCRIBE
        } else {
            latchedByTap = true
            releasedBeforeRecording = true
            Command.NONE
        }
    }

    /** The recording ended by some other route (mic button, cancel, keyboard hidden): reset the key state. */
    fun onDictationEnded() {
        pressStartedAt = null
        latchedByTap = false
        releasedBeforeRecording = false
        if (!keyHeld) ignoreNextUp = false
    }

    companion object {
        const val HOLD_THRESHOLD_MS = 400L
        const val DEDUP_WINDOW_MS = 50L
    }
}
