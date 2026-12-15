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

/**
 * What the keyboard puts on screen while a physical keyboard is in use.
 *
 * Android's own rule is all or nothing: with a hardware keyboard the input view is hidden, and the
 * "Show on-screen keyboard" preference brings all of it back. Devices that are built around a keyboard
 * (a Unihertz Titan, a BlackBerry-style phone, a tablet in a keyboard case) want the part in between —
 * the strip with the suggestions, the microphone and the quick actions, but no keys under it, because
 * the keys are already in the user's hands. That is [SMARTBAR_ONLY].
 *
 * Kept apart from the service so the decision can be read, and tested, as one rule.
 */
enum class PhysicalKeyboardUi {
    /** Nothing: the platform's default with a hardware keyboard. */
    HIDDEN,

    /** The Smartbar alone, without the key layout below it. */
    SMARTBAR_ONLY,

    /** The whole keyboard, as without a hardware keyboard. */
    FULL;

    /** Whether the input view is shown at all. */
    val isInputViewShown: Boolean
        get() = this != HIDDEN

    companion object {
        /**
         * @param systemShowsInputView what the platform would decide on its own — true when there is
         *  no hardware keyboard, it is folded away, or the system setting asks for the on-screen one.
         * @param showOnScreenKeyboard the keyboard's own "Show on-screen keyboard" preference, which
         *  wins over [showSmartbarOnly]: the user who asked for all of it gets all of it.
         * @param showSmartbarOnly the "Show only the Smartbar" preference.
         * @param smartbarEnabled whether the Smartbar is switched on at all; without it the strip would
         *  be an empty window, so the view stays hidden as before.
         */
        fun evaluate(
            systemShowsInputView: Boolean,
            showOnScreenKeyboard: Boolean,
            showSmartbarOnly: Boolean,
            smartbarEnabled: Boolean,
        ): PhysicalKeyboardUi = when {
            systemShowsInputView || showOnScreenKeyboard -> FULL
            showSmartbarOnly && smartbarEnabled -> SMARTBAR_ONLY
            else -> HIDDEN
        }

        /**
         * Whether a character typed on the hardware keyboard may end the word in front of it, the way a
         * punctuation key on the screen does — and so has to pass the corrector first.
         *
         * Letters, digits, whitespace (the space bar has its own path), control characters and
         * combining marks never do. Whether a mark that may end a word actually does (the `@` and the
         * dots of an address, an apostrophe inside a word) is the suggestion provider's call, asked
         * afterwards exactly as for the on-screen keys.
         */
        fun mayEndWord(codePoint: Int): Boolean {
            if (codePoint <= 0) return false
            if (Character.isLetterOrDigit(codePoint)) return false
            if (Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)) return false
            if (Character.isISOControl(codePoint)) return false
            return when (Character.getType(codePoint).toByte()) {
                Character.NON_SPACING_MARK,
                Character.COMBINING_SPACING_MARK,
                Character.ENCLOSING_MARK,
                Character.FORMAT,
                Character.PRIVATE_USE,
                Character.SURROGATE,
                Character.UNASSIGNED -> false
                else -> true
            }
        }
    }
}
