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

/**
 * A hardware key-down, reduced to what the long-press logic needs (so it can be tested without Android).
 *
 * @property typed The character the press types with its current meta state, or null if none.
 * @property alternate The character the same key gives with Alt held (the symbol printed on it, on most
 *  phone keyboards), or null if the key has none.
 * @property hasModifier Alt, Ctrl, Meta, Sym or Fn is held: the user is already choosing the character.
 */
data class HardwareKeyPress(
    val keyCode: Int,
    val repeatCount: Int,
    val typed: String?,
    val alternate: String?,
    val hasModifier: Boolean = false,
)

/** Runs an action after a delay on the thread that delivers key events, and can call it off. */
fun interface LongPressScheduler {
    fun schedule(delayMs: Long, action: () -> Unit): Cancellable

    fun interface Cancellable {
        fun cancel()
    }
}

/**
 * Long press on a physical key types its Alt character: holding M on a keyboard that prints "." on it
 * gives ".", without reaching for Alt.
 *
 * - The first key-down is left alone, so the app types the letter at once: no typing latency.
 * - If the key is still down after [delayMs], the letter it typed is replaced by the key's Alt character.
 *   Releasing earlier keeps the letter. Releasing after it changes nothing again.
 * - While such a key is held its key repeats are swallowed, so neither "mmmm" nor "...." appears.
 * - A key without an Alt character, a key pressed with a modifier, and a key that does not type a letter
 *   keep their usual behaviour, auto-repeat included.
 * - Pressing another key while one is still pending (fast rolling typing) calls the pending one off, so
 *   only a deliberate hold is ever read as a long press.
 */
class HardwareLongPressStateMachine(
    private val scheduler: LongPressScheduler,
    private val listener: Listener,
    var delayMs: Long = DEFAULT_DELAY_MS,
) {
    fun interface Listener {
        /** The key was held: replace [typed], which it typed just before the cursor, with [alternate]. */
        fun onLongPress(typed: String, alternate: String)
    }

    private class Pending(val typed: String, val alternate: String, var timer: LongPressScheduler.Cancellable?)

    private val pending = HashMap<Int, Pending>()
    private val held = HashSet<Int>()

    /** Whether no key is being tracked. */
    val isIdle: Boolean
        get() = pending.isEmpty() && held.isEmpty()

    /**
     * Handles a key-down. Returns true when the event is consumed (a swallowed repeat); false when it has to
     * go on as usual, which is always the case for the first key-down.
     */
    fun onKeyDown(press: HardwareKeyPress): Boolean {
        if (press.repeatCount > 0) {
            return press.keyCode in held
        }
        cancelAllPending()
        held.remove(press.keyCode)
        if (press.hasModifier) return false
        val typed = press.typed ?: return false
        val alternate = press.alternate ?: return false
        if (!isSingleLetter(typed) || alternate.isEmpty() || alternate == typed) return false

        val entry = Pending(typed, alternate, null)
        pending[press.keyCode] = entry
        held.add(press.keyCode)
        entry.timer = scheduler.schedule(delayMs) { fire(press.keyCode, entry) }
        return false
    }

    /** Handles a key-up. Never consumes it: its key-down went on to the app too. */
    fun onKeyUp(keyCode: Int): Boolean {
        pending.remove(keyCode)?.timer?.cancel()
        held.remove(keyCode)
        return false
    }

    /** Forgets every tracked key (the field changed, the keyboard went away). */
    fun reset() {
        cancelAllPending()
        held.clear()
    }

    private fun fire(keyCode: Int, entry: Pending) {
        if (pending[keyCode] !== entry) return
        pending.remove(keyCode)
        listener.onLongPress(entry.typed, entry.alternate)
    }

    private fun cancelAllPending() {
        if (pending.isEmpty()) return
        for (entry in pending.values) entry.timer?.cancel()
        pending.clear()
    }

    companion object {
        const val DEFAULT_DELAY_MS = 300L

        fun isSingleLetter(s: String): Boolean =
            s.isNotEmpty() && s.codePointCount(0, s.length) == 1 && Character.isLetter(s.codePointAt(0))
    }
}
