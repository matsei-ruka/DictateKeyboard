/*
 * Copyright (C) 2026 DevEmperor (Dictate)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.ime.keyboard

import android.view.KeyEvent

/**
 * Sym + letter on a hardware keyboard opens an app, from wherever the keyboard is bound.
 *
 * Two ways in, both ending on the same letter:
 *
 * - **Chord.** Hold Sym and press a letter. Works in a text field and outside one.
 * - **Sequence.** Outside a text field — a home screen, a list, a game — tap Sym on its own, then press
 *   a letter within [armTimeoutMs]. Tapping Sym again cancels.
 *
 * What it must not do is get in the way of Sym as it is used today. In a text field the Sym key itself
 * is never consumed, so whatever the app or the system does with it still happens; only a letter that
 * actually has an app is taken, and an unassigned letter goes through with Sym held exactly as before.
 * Outside a text field, where Sym has nothing to type into, Sym is consumed and an unassigned letter is
 * answered (the caller says so) instead of being sent on.
 *
 * Every key down that is taken has its repeats and its key up taken as well, so an app never sees half
 * of a key press. Platform-free apart from key-code constants, so the whole state machine is tested on
 * the JVM; the clock comes in as an argument for the same reason.
 */
class SymAppShortcutTracker(
    private val armTimeoutMs: Long = DEFAULT_ARM_TIMEOUT_MS,
) {
    /** What the caller does with a key event. */
    sealed interface Outcome {
        /** Not ours: hand the event on unchanged. */
        data object PassThrough : Outcome

        /** Ours, and nothing else to do. */
        data object Consume : Outcome

        /** Ours: open [packageName], which [letter] is assigned to. */
        data class Launch(val letter: Char, val packageName: String) : Outcome

        /** Ours: Sym was tapped alone outside a text field and the next letter is now awaited. */
        data object Armed : Outcome

        /** Ours: a second Sym tap cancelled the waiting. */
        data object Disarmed : Outcome

        /** Ours: a shortcut letter was pressed that has no app. */
        data class Unassigned(val letter: Char) : Outcome
    }

    private var symHeld = false
    private var symDownConsumed = false
    private var keyUsedWhileSymHeld = false
    private var armedUntil: Long? = null
    private val swallowed = mutableSetOf<Int>()

    /** Whether a Sym tap is waiting for its letter at [nowMs]. */
    fun isArmed(nowMs: Long): Boolean = armedUntil?.let { nowMs <= it } == true

    /**
     * @param symMetaOn whether the event carries META_SYM_ON — the platform's own view of Sym being
     *  held, which also covers a Sym press that reached us before this tracker existed.
     * @param otherModifiersOn whether Alt, Ctrl or Meta is held: those chords belong to the system and
     *  the app (Alt + Sym switches the layout on many devices), so they are never shortcuts.
     * @param inTextField whether an editable field is focused.
     */
    fun onKeyDown(
        keyCode: Int,
        repeatCount: Int,
        symMetaOn: Boolean,
        otherModifiersOn: Boolean,
        inTextField: Boolean,
        nowMs: Long,
        shortcuts: HardwareAppShortcuts,
    ): Outcome {
        if (keyCode in swallowed) return Outcome.Consume

        if (keyCode == KeyEvent.KEYCODE_SYM) {
            if (repeatCount == 0 || !symHeld) {
                symHeld = true
                keyUsedWhileSymHeld = false
                symDownConsumed = !inTextField && !otherModifiersOn
            }
            return if (symDownConsumed) Outcome.Consume else Outcome.PassThrough
        }

        if (keyCode in PURE_MODIFIERS) return Outcome.PassThrough

        val armed = isArmed(nowMs)
        armedUntil = null
        val held = symHeld || symMetaOn
        if (symHeld) keyUsedWhileSymHeld = true

        val letter = HardwareAppShortcuts.letterForKeyCode(keyCode)
        if (letter == null || otherModifiersOn || repeatCount > 0) return Outcome.PassThrough
        if (!held && !armed) return Outcome.PassThrough

        val pkg = shortcuts.packageFor(letter)
        if (pkg != null) {
            swallowed += keyCode
            return Outcome.Launch(letter, pkg)
        }
        if (!inTextField) {
            swallowed += keyCode
            return Outcome.Unassigned(letter)
        }
        return Outcome.PassThrough
    }

    fun onKeyUp(keyCode: Int, nowMs: Long): Outcome {
        if (keyCode == KeyEvent.KEYCODE_SYM) {
            val consumed = symDownConsumed
            val used = keyUsedWhileSymHeld
            val wasHeld = symHeld
            symHeld = false
            symDownConsumed = false
            keyUsedWhileSymHeld = false
            if (!consumed || !wasHeld) return Outcome.PassThrough
            if (used) return Outcome.Consume
            return if (isArmed(nowMs)) {
                armedUntil = null
                Outcome.Disarmed
            } else {
                armedUntil = nowMs + armTimeoutMs
                Outcome.Armed
            }
        }
        if (swallowed.remove(keyCode)) return Outcome.Consume
        return Outcome.PassThrough
    }

    /** Forgets a waiting Sym tap, e.g. when the feature is switched off. Pending key ups are kept. */
    fun disarm() {
        armedUntil = null
    }

    companion object {
        /** How long a lone Sym tap waits for its letter. */
        const val DEFAULT_ARM_TIMEOUT_MS = 5_000L

        private val PURE_MODIFIERS = setOf(
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT,
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT,
            KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT,
            KeyEvent.KEYCODE_FUNCTION, KeyEvent.KEYCODE_CAPS_LOCK,
            KeyEvent.KEYCODE_NUM_LOCK, KeyEvent.KEYCODE_SCROLL_LOCK,
        )
    }
}
