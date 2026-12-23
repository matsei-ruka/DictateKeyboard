/*
 * Copyright (C) 2026 Matsei Ruka (Dictate Voice spinoff)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.dictate.dictionary

import dev.patrickgold.florisboard.dictate.pill.PillRewrite

/**
 * The automatic correction pass that runs right after a transcription, before the text is inserted
 * (Dictate Voice). One quick request to the rewording model that cleans the transcript and applies the
 * custom dictionary — and nothing else: no restyling, no formality, same language.
 *
 * It is best-effort by construction. [shouldRun] says whether it is worth a request at all, [accept]
 * decides whether the answer is a correction of the dictation rather than commentary on it, and anything
 * that goes wrong lands on the transcript as it was (plus the deterministic dictionary pass that always
 * follows), so a dictation is never lost or delayed past [TIMEOUT_MS] by this step.
 */
object AutoCorrect {
    /** The longest the pass may hold up the text. */
    const val TIMEOUT_MS = 12_000L

    const val INSTRUCTION =
        "Lightly correct the following dictated text: fix obvious speech-recognition mistakes, " +
            "punctuation, capitalization and minor grammar slips, and drop filler words and false starts. " +
            "Keep the speaker's original language, wording, meaning and tone. Do not rewrite the style, " +
            "do not make it more formal, and do not add or remove information. Return only the corrected text."

    /** The same rule, folded into the single call of a model that transcribes the audio itself. */
    const val CHAT_AUDIO_INSTRUCTION =
        "In the transcript, also fix obvious recognition mistakes, punctuation, capitalization and minor " +
            "grammar slips and drop filler words, keeping the speaker's wording, meaning and tone."

    /** The request text: the instruction with the custom dictionary ([terms]) added. */
    fun instruction(terms: List<String>): String = CustomDictionary.withHint(INSTRUCTION, terms)

    /**
     * Whether to ask the model at all: the setting is on, a rewording provider can be asked (key and model
     * present), and the transcript has words in it.
     */
    fun shouldRun(enabled: Boolean, canReword: Boolean, transcript: String): Boolean =
        enabled && canReword && transcript.isNotBlank() && transcript.any { it.isLetterOrDigit() }

    /**
     * The model's [answer] as the corrected text, or null when it cannot be trusted as one: blank, or a
     * length so far from the original that it is commentary, an answer to the dictation or a truncation.
     */
    fun accept(answer: String, original: String): String? {
        val cleaned = PillRewrite.clean(answer, original) ?: return null
        val a = original.trim().length
        val b = cleaned.length
        if (a >= 20 && (b > a * 2.5 || b < a * 0.4)) return null
        if (a < 20 && b > a * 4 + 20) return null
        return cleaned
    }
}
