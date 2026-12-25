/*
 * Copyright (C) 2026 Matsei Ruka (Arianne spinoff)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.dictate.dictionary

import dev.patrickgold.florisboard.dictate.pill.PillRewrite

object AutoCorrect {
    const val TIMEOUT_MS = 12_000L

    const val INSTRUCTION =
        "Lightly correct the following dictated text: fix obvious speech-recognition mistakes, " +
            "punctuation, capitalization and minor grammar slips, and drop filler words and false starts. " +
            "Keep the speaker's original language, wording, meaning and tone. Do not rewrite the style, " +
            "do not make it more formal, and do not add or remove information. Return only the corrected text."

    const val CHAT_AUDIO_INSTRUCTION =
        "In the transcript, also fix obvious recognition mistakes, punctuation, capitalization and minor " +
            "grammar slips and drop filler words, keeping the speaker's wording, meaning and tone."

    /** The request text: the instruction with optional app-aware tone hint and custom dictionary terms. */
    fun instruction(terms: List<String>, toneHint: String = ""): String {
        val base = if (toneHint.isBlank()) {
            INSTRUCTION
        } else {
            "$INSTRUCTION ${toneHint.trim()}"
        }
        return CustomDictionary.withHint(base, terms)
    }

    fun shouldRun(enabled: Boolean, canReword: Boolean, transcript: String): Boolean =
        enabled && canReword && transcript.isNotBlank() && transcript.any { it.isLetterOrDigit() }

    fun accept(answer: String, original: String): String? {
        val cleaned = PillRewrite.clean(answer, original) ?: return null
        val a = original.trim().length
        val b = cleaned.length
        if (a >= 20 && (b > a * 2.5 || b < a * 0.4)) return null
        if (a < 20 && b > a * 4 + 20) return null
        return cleaned
    }
}
