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

import dev.patrickgold.florisboard.dictate.DictateController.OutputTarget

/** Pure rules for where a dictation's text goes: the focused field, or the clipboard. */
object PttOutputRules {
    fun targetForStart(textFieldFocused: Boolean): OutputTarget =
        if (textFieldFocused) OutputTarget.IME else OutputTarget.CLIPBOARD

    fun copyInsteadOfInsert(
        target: OutputTarget,
        textFieldFocused: Boolean,
        internalField: Boolean,
        textEmpty: Boolean,
    ): Boolean {
        if (textEmpty) return false
        return when (target) {
            OutputTarget.CLIPBOARD -> true
            OutputTarget.IME -> !internalField && !textFieldFocused
            else -> false
        }
    }

    /** Dictations the keyboard does not own are not stashed when its window hides. */
    fun survivesKeyboardHide(target: OutputTarget): Boolean = target != OutputTarget.IME
}
