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
import dev.patrickgold.florisboard.ime.keyboard.SymAppShortcutTracker.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Sym + letter app shortcuts. Much of this is about what must *not* happen: Sym in a text field, and
 * any letter without an app, have to reach the app exactly as they did before the feature existed.
 */
class SymAppShortcutTrackerTest {

    private val shortcuts = HardwareAppShortcuts.Empty
        .with('m', "com.example.maps")
        .with('T', "org.telegram.messenger")

    private val sym = KeyEvent.KEYCODE_SYM
    private val m = KeyEvent.KEYCODE_M
    private val q = KeyEvent.KEYCODE_Q

    private fun SymAppShortcutTracker.down(
        keyCode: Int,
        inTextField: Boolean,
        now: Long = 0L,
        repeat: Int = 0,
        symMeta: Boolean = false,
        otherModifiers: Boolean = false,
    ) = onKeyDown(keyCode, repeat, symMeta, otherModifiers, inTextField, now, shortcuts)

    // ── Shortcut map ─────────────────────────────────────────────────────────────────────────────

    @Test
    fun `letters are stored lowercase and looked up case-insensitively`() {
        assertEquals("org.telegram.messenger", shortcuts.packageFor('t'))
        assertEquals("org.telegram.messenger", shortcuts.packageFor('T'))
        assertEquals(setOf("m", "t"), shortcuts.apps.keys)
    }

    @Test
    fun `assigning replaces, removing clears, and non-letters are ignored`() {
        val replaced = shortcuts.with('m', "com.other.maps")
        assertEquals("com.other.maps", replaced.packageFor('m'))
        assertNull(replaced.without('m').packageFor('m'))
        assertEquals(shortcuts, shortcuts.with('1', "x.y"))
        assertEquals(shortcuts, shortcuts.with('a', " "))
        assertEquals(shortcuts, shortcuts.without('z'))
        assertTrue(HardwareAppShortcuts.Empty.isEmpty)
        assertFalse(shortcuts.isEmpty)
    }

    @Test
    fun `one app may sit on several letters`() {
        val both = shortcuts.with('c', "com.example.maps")
        assertEquals(listOf('c', 'm'), both.lettersFor("com.example.maps"))
    }

    @Test
    fun `the map survives a round trip through preferences, and garbage reads as empty`() {
        val s = HardwareAppShortcuts.Serializer
        assertEquals(shortcuts, s.deserialize(s.serialize(shortcuts)))
        assertEquals(HardwareAppShortcuts.Empty, s.deserialize("not json"))
    }

    @Test
    fun `key codes map to letters a to z and nothing else`() {
        assertEquals('a', HardwareAppShortcuts.letterForKeyCode(KeyEvent.KEYCODE_A))
        assertEquals('z', HardwareAppShortcuts.letterForKeyCode(KeyEvent.KEYCODE_Z))
        assertNull(HardwareAppShortcuts.letterForKeyCode(KeyEvent.KEYCODE_0))
        assertNull(HardwareAppShortcuts.letterForKeyCode(KeyEvent.KEYCODE_SPACE))
        assertNull(HardwareAppShortcuts.letterForKeyCode(KeyEvent.KEYCODE_SYM))
    }

    // ── Chord: hold Sym, press a letter ──────────────────────────────────────────────────────────

    @Test
    fun `in a text field Sym itself always goes through`() {
        val t = SymAppShortcutTracker()
        assertEquals(Outcome.PassThrough, t.down(sym, inTextField = true))
        assertEquals(Outcome.PassThrough, t.down(sym, inTextField = true, repeat = 1))
        assertEquals(Outcome.PassThrough, t.onKeyUp(sym, 10))
        assertFalse(t.isArmed(10))
    }

    @Test
    fun `in a text field Sym plus an assigned letter launches and swallows the whole letter press`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = true)
        assertEquals(Outcome.Launch('m', "com.example.maps"), t.down(m, inTextField = true))
        assertEquals(Outcome.Consume, t.down(m, inTextField = true, repeat = 1))
        assertEquals(Outcome.Consume, t.onKeyUp(m, 20))
        assertEquals(Outcome.PassThrough, t.onKeyUp(sym, 30))
        // The next plain M is just an M again.
        assertEquals(Outcome.PassThrough, t.down(m, inTextField = true))
        assertEquals(Outcome.PassThrough, t.onKeyUp(m, 40))
    }

    @Test
    fun `in a text field Sym plus an unassigned letter keeps its usual meaning`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = true)
        assertEquals(Outcome.PassThrough, t.down(q, inTextField = true))
        assertEquals(Outcome.PassThrough, t.onKeyUp(q, 10))
    }

    @Test
    fun `the platform's Sym meta state counts as held`() {
        val t = SymAppShortcutTracker()
        assertEquals(Outcome.Launch('m', "com.example.maps"), t.down(m, inTextField = true, symMeta = true))
    }

    @Test
    fun `Alt, Ctrl or Meta with Sym is never a shortcut`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = true)
        assertEquals(Outcome.PassThrough, t.down(m, inTextField = true, otherModifiers = true))
        val outside = SymAppShortcutTracker()
        assertEquals(Outcome.PassThrough, outside.down(sym, inTextField = false, otherModifiers = true))
        assertEquals(Outcome.PassThrough, outside.onKeyUp(sym, 10))
        assertFalse(outside.isArmed(10))
    }

    @Test
    fun `Shift while Sym is held does not use up the chord`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = true)
        assertEquals(Outcome.PassThrough, t.down(KeyEvent.KEYCODE_SHIFT_LEFT, inTextField = true))
        assertEquals(Outcome.Launch('t', "org.telegram.messenger"), t.down(KeyEvent.KEYCODE_T, inTextField = true))
    }

    @Test
    fun `outside a text field the chord launches and Sym is consumed without arming`() {
        val t = SymAppShortcutTracker()
        assertEquals(Outcome.Consume, t.down(sym, inTextField = false))
        assertEquals(Outcome.Launch('m', "com.example.maps"), t.down(m, inTextField = false))
        assertEquals(Outcome.Consume, t.onKeyUp(m, 10))
        assertEquals(Outcome.Consume, t.onKeyUp(sym, 20))
        assertFalse(t.isArmed(20))
    }

    @Test
    fun `outside a text field an unassigned letter is answered, not sent on`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = false)
        assertEquals(Outcome.Unassigned('q'), t.down(q, inTextField = false))
        assertEquals(Outcome.Consume, t.onKeyUp(q, 10))
    }

    @Test
    fun `a key up that arrives after focus moved to the launched app is still swallowed`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = false)
        t.down(m, inTextField = false)
        // The launched app has a focused text field by the time the keys come up.
        assertEquals(Outcome.Consume, t.onKeyUp(m, 10))
        assertEquals(Outcome.Consume, t.onKeyUp(sym, 20))
    }

    // ── Sequence: tap Sym, then a letter ─────────────────────────────────────────────────────────

    @Test
    fun `outside a text field a lone Sym tap arms and the next letter launches`() {
        val t = SymAppShortcutTracker(armTimeoutMs = 1_000)
        assertEquals(Outcome.Consume, t.down(sym, inTextField = false, now = 0))
        assertEquals(Outcome.Armed, t.onKeyUp(sym, 50))
        assertTrue(t.isArmed(500))
        assertEquals(Outcome.Launch('m', "com.example.maps"), t.down(m, inTextField = false, now = 600))
        assertFalse(t.isArmed(600))
        assertEquals(Outcome.Consume, t.onKeyUp(m, 650))
    }

    @Test
    fun `an armed Sym answers an unassigned letter and then lets go`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = false); t.onKeyUp(sym, 0)
        assertEquals(Outcome.Unassigned('q'), t.down(q, inTextField = false, now = 100))
        assertEquals(Outcome.Consume, t.onKeyUp(q, 150))
        assertEquals(Outcome.PassThrough, t.down(q, inTextField = false, now = 200))
    }

    @Test
    fun `a second Sym tap cancels`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = false); t.onKeyUp(sym, 0)
        t.down(sym, inTextField = false, now = 100)
        assertEquals(Outcome.Disarmed, t.onKeyUp(sym, 150))
        assertEquals(Outcome.PassThrough, t.down(m, inTextField = false, now = 200))
    }

    @Test
    fun `the waiting runs out`() {
        val t = SymAppShortcutTracker(armTimeoutMs = 1_000)
        t.down(sym, inTextField = false); t.onKeyUp(sym, 0)
        assertEquals(Outcome.PassThrough, t.down(m, inTextField = false, now = 1_001))
    }

    @Test
    fun `any other key cancels the waiting and goes through`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = false); t.onKeyUp(sym, 0)
        assertEquals(Outcome.PassThrough, t.down(KeyEvent.KEYCODE_DPAD_DOWN, inTextField = false, now = 10))
        assertEquals(Outcome.PassThrough, t.down(m, inTextField = false, now = 20))
    }

    @Test
    fun `a modifier between the Sym tap and the letter keeps the waiting`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = false); t.onKeyUp(sym, 0)
        assertEquals(Outcome.PassThrough, t.down(KeyEvent.KEYCODE_SHIFT_LEFT, inTextField = false, now = 10))
        assertEquals(Outcome.Launch('m', "com.example.maps"), t.down(m, inTextField = false, now = 20))
    }

    @Test
    fun `armed, then a text field takes focus - an unassigned letter is typed, not eaten`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = false); t.onKeyUp(sym, 0)
        assertEquals(Outcome.PassThrough, t.down(q, inTextField = true, now = 10))
        assertEquals(Outcome.PassThrough, t.onKeyUp(q, 20))
    }

    @Test
    fun `Sym held with a non-letter key does not arm on release`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = false)
        assertEquals(Outcome.PassThrough, t.down(KeyEvent.KEYCODE_1, inTextField = false))
        assertEquals(Outcome.Consume, t.onKeyUp(sym, 10))
        assertFalse(t.isArmed(10))
    }

    @Test
    fun `disarm forgets a waiting tap`() {
        val t = SymAppShortcutTracker()
        t.down(sym, inTextField = false); t.onKeyUp(sym, 0)
        t.disarm()
        assertFalse(t.isArmed(1))
    }
}
