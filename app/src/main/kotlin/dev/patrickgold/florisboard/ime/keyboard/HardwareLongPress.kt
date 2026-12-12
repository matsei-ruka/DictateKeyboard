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

import android.os.Handler
import android.os.Looper
import android.view.KeyCharacterMap
import android.view.KeyEvent
import dev.patrickgold.florisboard.FlorisImeService

/**
 * The Android side of [HardwareLongPressStateMachine]: reads the Alt character of a key from the device's
 * own key character map (so it matches what is printed on that keyboard, with no per-device tables) and
 * replaces the letter the app typed.
 */
class HardwareLongPress(
    private val isEnabled: () -> Boolean,
    private val delayMs: () -> Long,
) {
    private val handler = Handler(Looper.getMainLooper())

    private val machine = HardwareLongPressStateMachine(
        scheduler = { delay, action ->
            val runnable = Runnable { action() }
            handler.postDelayed(runnable, delay)
            LongPressScheduler.Cancellable { handler.removeCallbacks(runnable) }
        },
        listener = { typed, alternate -> replaceTypedLetter(typed, alternate) },
    )

    fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event == null) return false
        if (machine.isIdle && !isEnabled()) return false
        if (event.repeatCount > 0) return machine.onKeyDown(HardwareKeyPress(keyCode, event.repeatCount, null, null))
        machine.delayMs = delayMs().coerceAtLeast(MIN_DELAY_MS)
        val modifiers = KeyEvent.META_ALT_MASK or KeyEvent.META_CTRL_MASK or
            KeyEvent.META_META_MASK or KeyEvent.META_SYM_ON or KeyEvent.META_FUNCTION_ON
        return machine.onKeyDown(
            HardwareKeyPress(
                keyCode = keyCode,
                repeatCount = 0,
                typed = charOf(event.getUnicodeChar(event.metaState)),
                alternate = charOf(event.keyCharacterMap?.get(keyCode, KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON) ?: 0),
                hasModifier = event.metaState and modifiers != 0,
            )
        )
    }

    fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (machine.isIdle) return false
        return machine.onKeyUp(keyCode)
    }

    fun reset() = machine.reset()

    private fun charOf(unicode: Int): String? {
        if (unicode <= 0 || unicode and KeyCharacterMap.COMBINING_ACCENT != 0) return null
        return String(Character.toChars(unicode))
    }

    private fun replaceTypedLetter(typed: String, alternate: String) {
        val ic = FlorisImeService.currentInputConnection() ?: return
        ic.beginBatchEdit()
        try {
            // Only replace what the press typed: if the app did not take the letter, or the cursor moved,
            // leave the field alone rather than delete someone else's character.
            if (ic.getTextBeforeCursor(typed.length, 0)?.toString() != typed) return
            if (!ic.deleteSurroundingText(typed.length, 0)) return
            ic.commitText(alternate, 1)
        } finally {
            ic.endBatchEdit()
        }
    }

    companion object {
        const val MIN_DELAY_MS = 150L
    }
}
