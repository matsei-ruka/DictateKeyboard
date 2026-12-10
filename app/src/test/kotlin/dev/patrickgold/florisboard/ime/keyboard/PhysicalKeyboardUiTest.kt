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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What is on screen while a hardware keyboard is in use, and which hardware characters go past the
 * corrector. The first half is mostly about what must *not* change: with the new preference off, every
 * combination has to land where it did before it existed.
 */
class PhysicalKeyboardUiTest {

    // ── What is shown ────────────────────────────────────────────────────────────────────────────

    @Test
    fun `without a hardware keyboard in use the whole keyboard is shown, whatever the preferences`() {
        for (onScreen in listOf(false, true)) for (smartbarOnly in listOf(false, true)) for (smartbar in listOf(false, true)) {
            assertEquals(
                PhysicalKeyboardUi.FULL,
                PhysicalKeyboardUi.evaluate(
                    systemShowsInputView = true,
                    showOnScreenKeyboard = onScreen,
                    showSmartbarOnly = smartbarOnly,
                    smartbarEnabled = smartbar,
                ),
            )
        }
    }

    @Test
    fun `with the new preference off a hardware keyboard hides everything, as before`() {
        val ui = PhysicalKeyboardUi.evaluate(
            systemShowsInputView = false,
            showOnScreenKeyboard = false,
            showSmartbarOnly = false,
            smartbarEnabled = true,
        )
        assertEquals(PhysicalKeyboardUi.HIDDEN, ui)
        assertFalse(ui.isInputViewShown)
    }

    @Test
    fun `show on-screen keyboard still brings all of it back, and wins over the Smartbar alone`() {
        for (smartbarOnly in listOf(false, true)) {
            assertEquals(
                PhysicalKeyboardUi.FULL,
                PhysicalKeyboardUi.evaluate(
                    systemShowsInputView = false,
                    showOnScreenKeyboard = true,
                    showSmartbarOnly = smartbarOnly,
                    smartbarEnabled = true,
                ),
            )
        }
    }

    @Test
    fun `the Smartbar alone is shown when asked for`() {
        val ui = PhysicalKeyboardUi.evaluate(
            systemShowsInputView = false,
            showOnScreenKeyboard = false,
            showSmartbarOnly = true,
            smartbarEnabled = true,
        )
        assertEquals(PhysicalKeyboardUi.SMARTBAR_ONLY, ui)
        assertTrue(ui.isInputViewShown)
    }

    @Test
    fun `a switched-off Smartbar is not shown as an empty window`() {
        assertEquals(
            PhysicalKeyboardUi.HIDDEN,
            PhysicalKeyboardUi.evaluate(
                systemShowsInputView = false,
                showOnScreenKeyboard = false,
                showSmartbarOnly = true,
                smartbarEnabled = false,
            ),
        )
    }

    // ── Which hardware characters end a word ─────────────────────────────────────────────────────

    @Test
    fun `punctuation and symbols may end a word`() {
        for (c in ".,;:!?)]}\"'@/-¿¡…।") {
            assertTrue(PhysicalKeyboardUi.mayEndWord(c.code), "'$c' should be offered to the corrector")
        }
    }

    @Test
    fun `letters, digits and spaces never do`() {
        for (c in "aZèßжا日7٣") {
            assertFalse(PhysicalKeyboardUi.mayEndWord(c.code), "'$c' is part of a word")
        }
        for (c in " \t\n\u00A0") {
            assertFalse(PhysicalKeyboardUi.mayEndWord(c.code), "whitespace has its own path")
        }
    }

    @Test
    fun `control characters, combining marks and nothing at all never do`() {
        assertFalse(PhysicalKeyboardUi.mayEndWord(0))
        assertFalse(PhysicalKeyboardUi.mayEndWord(-1))
        assertFalse(PhysicalKeyboardUi.mayEndWord(0x08)) // backspace
        assertFalse(PhysicalKeyboardUi.mayEndWord(0x1B)) // escape
        assertFalse(PhysicalKeyboardUi.mayEndWord(0x0301)) // combining acute accent
        assertFalse(PhysicalKeyboardUi.mayEndWord(0x200D)) // zero-width joiner
    }
}
