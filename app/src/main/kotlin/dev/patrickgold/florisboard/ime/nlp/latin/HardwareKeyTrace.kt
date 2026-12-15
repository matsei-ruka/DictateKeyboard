/*
 * Copyright (C) 2026 DevEmperor (Dictate)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.ime.nlp.latin

/**
 * What a physical keystroke does to [TouchTrace] (issue #318).
 *
 * The trace is how word learning knows a word was typed rather than pasted or dictated, and only the
 * on-screen keys ever wrote to it — so on a hardware keyboard no word was ever learned. A physical key
 * carries no position, which the trace already handles: the character is kept and only the spatial
 * evidence is dropped.
 *
 * Kept as a pure decision, separate from the [android.view.KeyEvent] plumbing, so it can be tested.
 */
object HardwareKeyTrace {

    enum class Action { APPEND, POP, RESET, NONE }

    // android.view.KeyEvent codes, repeated here so this object stays free of Android.
    private const val KEYCODE_SPACE = 62
    private const val KEYCODE_ENTER = 66
    private const val KEYCODE_DEL = 67
    private const val KEYCODE_NUMPAD_ENTER = 160

    /**
     * @param keyCode the key's [android.view.KeyEvent] code.
     * @param unicodeChar what the key types with the current modifiers, 0 for none; negative for a dead
     *  key (the combining-accent flag is the sign bit).
     * @param isModifier whether the key is a modifier (Shift, Alt, Sym…), which types nothing itself.
     */
    fun actionFor(keyCode: Int, unicodeChar: Int, isModifier: Boolean): Action = when {
        isModifier -> Action.NONE
        keyCode == KEYCODE_DEL -> Action.POP
        // Space and Enter end the word through their own paths, which read the trace first and reset it
        // after; resetting here would empty it before the word is offered for learning.
        keyCode == KEYCODE_SPACE || keyCode == KEYCODE_ENTER || keyCode == KEYCODE_NUMPAD_ENTER -> Action.NONE
        unicodeChar > 0 && isWordChar(unicodeChar.toChar()) -> Action.APPEND
        // Punctuation, a dead key, an arrow, anything else: the word as recorded no longer matches what
        // is being composed.
        else -> Action.RESET
    }

    private fun isWordChar(c: Char): Boolean =
        Character.isLetterOrDigit(c) || c == '\'' || c == '\u2019'
}
