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

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Autocorrect and word learning on a physical keyboard: the strength setting on the path without tap
 * evidence ([AutoCommitGate.allowsWithoutTouch]) and hardware keystrokes reaching [TouchTrace]
 * ([HardwareKeyTrace]), which is what lets a word typed on one be learned at all.
 */
class HardwareAutoCorrectTest {

    @AfterTest
    fun cleanUp() = TouchTrace.reset()

    private fun balanced(typed: String, fix: String) =
        AutoCommitGate.allowsWithoutTouch(typed, fix, AutoCorrectStrength.BALANCED)

    @Test
    fun `cautious never swaps without tap evidence`() {
        assertFalse(AutoCommitGate.allowsWithoutTouch("teh", "the", AutoCorrectStrength.CAUTIOUS))
        assertFalse(AutoCommitGate.allowsWithoutTouch("hrllo", "hello", AutoCorrectStrength.CAUTIOUS))
    }

    @Test
    fun `aggressive keeps the old single-edit rule`() {
        assertTrue(AutoCommitGate.allowsWithoutTouch("tasto", "testo", AutoCorrectStrength.AGGRESSIVE))
    }

    @Test
    fun `balanced fixes the slips a hand makes`() {
        assertTrue(balanced("teh", "the"), "two letters swapped")
        assertTrue(balanced("hrllo", "hello"), "r sits next to e")
        assertTrue(balanced("gane", "game"), "n sits next to m")
        assertTrue(balanced("helo", "hello"), "a doubled letter dropped")
        assertTrue(balanced("helllo", "hello"), "a doubled letter added")
        assertTrue(balanced("perche", "perche"), "accents only, the fold is equal")
    }

    @Test
    fun `balanced leaves deliberate-looking spellings alone`() {
        assertFalse(balanced("tasto", "testo"), "a and e are not neighbours")
        assertFalse(balanced("hallo", "hello"), "a and e are not neighbours")
        assertFalse(balanced("cat", "cast"), "an inserted letter that is not a double")
        assertFalse(balanced("bat", "tab"), "letters swapped across a gap")
        assertFalse(balanced("abcd", "wxyz"))
    }

    @Test
    fun `qwerty neighbours`() {
        assertTrue(AutoCommitGate.areQwertyNeighbours('e', 'r'))
        assertTrue(AutoCommitGate.areQwertyNeighbours('e', 'd'))
        assertTrue(AutoCommitGate.areQwertyNeighbours('d', 'e'))
        assertTrue(AutoCommitGate.areQwertyNeighbours('n', 'j'))
        assertFalse(AutoCommitGate.areQwertyNeighbours('q', 'p'))
        assertFalse(AutoCommitGate.areQwertyNeighbours('e', 'e'))
        assertFalse(AutoCommitGate.areQwertyNeighbours('é', 'e'))
    }

    // KeyEvent codes, as the hardware path passes them.
    private val keyA = 29
    private val keySpace = 62
    private val keyDel = 67
    private val keyShift = 59
    private val keyComma = 55

    private fun type(word: String) {
        for (c in word) {
            assertEquals(HardwareKeyTrace.Action.APPEND, HardwareKeyTrace.actionFor(keyA, c.code, false))
            TouchTrace.commit(c.toString())
        }
    }

    @Test
    fun `a word typed on a physical keyboard counts as typed`() {
        type("Klabauter")
        assertTrue(TouchTrace.wasFullyTyped("Klabauter"))
        // …but carries no positions for the touch decoder.
        assertNull(TouchTrace.pointsFor("Klabauter"))
    }

    @Test
    fun `backspace keeps the trace aligned`() {
        type("ciaox")
        assertEquals(HardwareKeyTrace.Action.POP, HardwareKeyTrace.actionFor(keyDel, 0, false))
        TouchTrace.pop()
        assertTrue(TouchTrace.wasFullyTyped("ciao"))
    }

    @Test
    fun `modifiers, space and enter leave the trace to their own paths`() {
        assertEquals(HardwareKeyTrace.Action.NONE, HardwareKeyTrace.actionFor(keyShift, 0, true))
        assertEquals(HardwareKeyTrace.Action.NONE, HardwareKeyTrace.actionFor(keySpace, ' '.code, false))
        assertEquals(HardwareKeyTrace.Action.NONE, HardwareKeyTrace.actionFor(66, '\n'.code, false))
    }

    @Test
    fun `punctuation, dead keys and navigation end the record`() {
        assertEquals(HardwareKeyTrace.Action.RESET, HardwareKeyTrace.actionFor(keyComma, ','.code, false))
        assertEquals(HardwareKeyTrace.Action.RESET, HardwareKeyTrace.actionFor(keyA, Int.MIN_VALUE or '\u0301'.code, false))
        assertEquals(HardwareKeyTrace.Action.RESET, HardwareKeyTrace.actionFor(21, 0, false)) // DPAD_LEFT
    }

    @Test
    fun `apostrophes and digits stay inside the word`() {
        assertEquals(HardwareKeyTrace.Action.APPEND, HardwareKeyTrace.actionFor(75, '\''.code, false))
        assertEquals(HardwareKeyTrace.Action.APPEND, HardwareKeyTrace.actionFor(8, '1'.code, false))
        assertEquals(HardwareKeyTrace.Action.APPEND, HardwareKeyTrace.actionFor(keyA, 'è'.code, false))
    }
}
