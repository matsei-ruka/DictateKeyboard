package dev.patrickgold.florisboard.dictate.ptt

import dev.patrickgold.florisboard.dictate.DictateController.OutputTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClipboardFallbackRuleTest {
    @Test
    fun noTextFieldAtStartSelectsTheClipboardTarget() {
        assertEquals(OutputTarget.CLIPBOARD, PttOutputRules.targetForStart(textFieldFocused = false))
        assertEquals(OutputTarget.IME, PttOutputRules.targetForStart(textFieldFocused = true))
    }

    @Test
    fun clipboardTargetAlwaysCopies() {
        assertTrue(PttOutputRules.copyInsteadOfInsert(OutputTarget.CLIPBOARD, textFieldFocused = false, internalField = false, textEmpty = false))
        assertTrue(PttOutputRules.copyInsteadOfInsert(OutputTarget.CLIPBOARD, textFieldFocused = true, internalField = false, textEmpty = false))
    }

    @Test
    fun keyboardDictationCopiesOnlyWhenTheFieldIsGoneAtCommitTime() {
        assertFalse(PttOutputRules.copyInsteadOfInsert(OutputTarget.IME, textFieldFocused = true, internalField = false, textEmpty = false))
        assertTrue(PttOutputRules.copyInsteadOfInsert(OutputTarget.IME, textFieldFocused = false, internalField = false, textEmpty = false))
        assertFalse(PttOutputRules.copyInsteadOfInsert(OutputTarget.IME, textFieldFocused = false, internalField = true, textEmpty = false))
    }

    @Test
    fun otherTargetsAndEmptyTextNeverCopy() {
        assertFalse(PttOutputRules.copyInsteadOfInsert(OutputTarget.OVERLAY, textFieldFocused = false, internalField = false, textEmpty = false))
        assertFalse(PttOutputRules.copyInsteadOfInsert(OutputTarget.RECOGNITION_SERVICE, textFieldFocused = false, internalField = false, textEmpty = false))
        assertFalse(PttOutputRules.copyInsteadOfInsert(OutputTarget.CLIPBOARD, textFieldFocused = false, internalField = false, textEmpty = true))
    }

    @Test
    fun clipboardTargetSurvivesTheKeyboardWindowHiding() {
        assertTrue(PttOutputRules.survivesKeyboardHide(OutputTarget.CLIPBOARD))
        assertTrue(PttOutputRules.survivesKeyboardHide(OutputTarget.OVERLAY))
        assertFalse(PttOutputRules.survivesKeyboardHide(OutputTarget.IME))
    }
}
