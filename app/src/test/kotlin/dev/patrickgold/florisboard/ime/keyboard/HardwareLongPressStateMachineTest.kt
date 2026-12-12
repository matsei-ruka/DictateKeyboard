/*
 * Copyright (C) 2026 The FlorisBoard Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.patrickgold.florisboard.ime.keyboard

import android.view.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HardwareLongPressStateMachineTest {
    /** A manual clock: timers fire only when the test advances time. */
    private class FakeScheduler : LongPressScheduler {
        var now = 0L
        private val timers = mutableListOf<Triple<Long, () -> Unit, BooleanArray>>()
        override fun schedule(delayMs: Long, action: () -> Unit): LongPressScheduler.Cancellable {
            val cancelled = booleanArrayOf(false)
            timers += Triple(now + delayMs, action, cancelled)
            return LongPressScheduler.Cancellable { cancelled[0] = true }
        }
        fun advance(ms: Long) {
            now += ms
            val due = timers.filter { it.first <= now && !it.third[0] }
            timers.removeAll(due)
            due.forEach { it.third[0] = true; it.second() }
        }
        val activeTimers: Int get() = timers.count { !it.third[0] }
    }

    private val scheduler = FakeScheduler()
    private val replacements = mutableListOf<Pair<String, String>>()
    private val machine = HardwareLongPressStateMachine(scheduler, { t, a -> replacements += t to a }, 300L)

    private val m = KeyEvent.KEYCODE_M
    private val e = KeyEvent.KEYCODE_E
    private val k = KeyEvent.KEYCODE_K

    private fun down(code: Int, typed: String?, alt: String?, repeat: Int = 0, modifier: Boolean = false) =
        machine.onKeyDown(HardwareKeyPress(code, repeat, typed, alt, modifier))

    @Test
    fun `a short press types the letter and nothing else`() {
        assertFalse(down(m, "m", "."))
        scheduler.advance(120)
        assertFalse(machine.onKeyUp(m))
        scheduler.advance(1000)
        assertTrue(replacements.isEmpty())
        assertTrue(machine.isIdle)
    }

    @Test
    fun `the first key-down is never consumed, so typing has no latency`() {
        assertFalse(down(m, "m", "."))
        assertFalse(down(e, "e", "2"))
    }

    @Test
    fun `holding past the delay replaces the letter with the Alt symbol`() {
        down(m, "m", ".")
        scheduler.advance(299)
        assertTrue(replacements.isEmpty())
        scheduler.advance(1)
        assertEquals(listOf("m" to "."), replacements)
    }

    @Test
    fun `key repeats of a held key are swallowed before and after the long press`() {
        down(m, "m", ".")
        assertTrue(down(m, null, null, repeat = 1))
        scheduler.advance(300)
        assertTrue(down(m, null, null, repeat = 2))
        assertTrue(down(m, null, null, repeat = 3))
        assertEquals(1, replacements.size)
    }

    @Test
    fun `releasing after the long press changes nothing more`() {
        down(m, "m", ".")
        scheduler.advance(400)
        assertFalse(machine.onKeyUp(m))
        scheduler.advance(1000)
        assertEquals(listOf("m" to "."), replacements)
        assertTrue(machine.isIdle)
    }

    @Test
    fun `uppercase letters get the same Alt symbol`() {
        down(m, "M", ".")
        scheduler.advance(300)
        assertEquals(listOf("M" to "."), replacements)
    }

    @Test
    fun `a key without an Alt symbol keeps its normal auto-repeat`() {
        assertFalse(down(k, "k", null))
        assertFalse(down(k, null, null, repeat = 1))
        scheduler.advance(1000)
        assertTrue(replacements.isEmpty())
        assertEquals(0, scheduler.activeTimers)
    }

    @Test
    fun `a press with a modifier held is left alone`() {
        assertFalse(down(m, ".", ".", modifier = true))
        assertFalse(down(m, null, null, repeat = 1))
        scheduler.advance(1000)
        assertTrue(replacements.isEmpty())
    }

    @Test
    fun `keys that do not type a letter are left alone`() {
        assertFalse(down(KeyEvent.KEYCODE_SPACE, " ", " "))
        assertFalse(down(KeyEvent.KEYCODE_1, "1", "!"))
        assertFalse(down(KeyEvent.KEYCODE_DEL, null, null))
        scheduler.advance(1000)
        assertTrue(replacements.isEmpty())
        assertTrue(machine.isIdle)
    }

    @Test
    fun `an Alt character equal to the letter is not a long press`() {
        assertFalse(down(m, "m", "m"))
        assertTrue(machine.isIdle)
    }

    @Test
    fun `rolling into the next key calls the pending long press off`() {
        down(m, "m", ".")
        scheduler.advance(150)
        down(e, "e", "2")
        machine.onKeyUp(m)
        scheduler.advance(200)
        assertTrue(replacements.isEmpty())
        scheduler.advance(100)
        assertEquals(listOf("e" to "2"), replacements)
    }

    @Test
    fun `a new press of the same key starts a fresh long press`() {
        down(m, "m", ".")
        machine.onKeyUp(m)
        down(m, "m", ".")
        scheduler.advance(300)
        assertEquals(listOf("m" to "."), replacements)
    }

    @Test
    fun `reset forgets pending and held keys`() {
        down(m, "m", ".")
        machine.reset()
        scheduler.advance(1000)
        assertTrue(replacements.isEmpty())
        assertFalse(down(m, null, null, repeat = 1))
        assertTrue(machine.isIdle)
    }

    @Test
    fun `the delay can be changed`() {
        machine.delayMs = 500
        down(m, "m", ".")
        scheduler.advance(400)
        assertTrue(replacements.isEmpty())
        scheduler.advance(100)
        assertEquals(1, replacements.size)
    }

    @Test
    fun `non-latin letters work too`() {
        down(KeyEvent.KEYCODE_A, "ф", "@")
        scheduler.advance(300)
        assertEquals(listOf("ф" to "@"), replacements)
    }
}
