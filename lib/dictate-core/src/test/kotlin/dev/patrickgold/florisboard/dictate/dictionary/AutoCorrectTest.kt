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

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith

class AutoCorrectTest : FunSpec({

    context("the request") {
        test("it asks for a light correction in the same language and tone, not a rewrite") {
            AutoCorrect.INSTRUCTION shouldContain "original language"
            AutoCorrect.INSTRUCTION shouldContain "tone"
            AutoCorrect.INSTRUCTION shouldContain "do not make it more formal"
            AutoCorrect.INSTRUCTION shouldContain "Return only the corrected text"
        }

        test("the custom dictionary rides along, after the instruction") {
            val request = AutoCorrect.instruction(listOf("BNESIM", "Omnisage"))
            request shouldStartWith AutoCorrect.INSTRUCTION
            request shouldContain "BNESIM, Omnisage"
        }

        test("without a dictionary it is the bare instruction") {
            AutoCorrect.instruction(emptyList()) shouldBe AutoCorrect.INSTRUCTION
        }
    }

    context("whether it runs") {
        test("only when it is on, a model can be asked, and there are words") {
            AutoCorrect.shouldRun(enabled = true, canReword = true, transcript = "ciao a tutti") shouldBe true
            AutoCorrect.shouldRun(enabled = false, canReword = true, transcript = "ciao a tutti") shouldBe false
            AutoCorrect.shouldRun(enabled = true, canReword = false, transcript = "ciao a tutti") shouldBe false
        }

        test("a blank or punctuation-only transcript is not worth a request") {
            AutoCorrect.shouldRun(true, true, "") shouldBe false
            AutoCorrect.shouldRun(true, true, "   ") shouldBe false
            AutoCorrect.shouldRun(true, true, "...") shouldBe false
        }
    }

    context("trusting the answer") {
        val original = "allora ieri sono andato in bnesin e abbiamo parlato del progetto nuovo"

        test("a correction of about the same length is taken, cleaned") {
            AutoCorrect.accept(
                "  Allora, ieri sono andato in BNESIM e abbiamo parlato del nuovo progetto.\n",
                original,
            ) shouldBe "Allora, ieri sono andato in BNESIM e abbiamo parlato del nuovo progetto."
        }

        test("quotes and frame tags around the whole answer are removed") {
            AutoCorrect.accept("\"Hello there, how are you doing today?\"", "hello there how are you doing today") shouldBe
                "Hello there, how are you doing today?"
            AutoCorrect.accept("<text>Good morning everyone.</text>", "good morning everyone") shouldBe
                "Good morning everyone."
        }

        test("a blank answer falls back") {
            AutoCorrect.accept("", original).shouldBeNull()
            AutoCorrect.accept("  \n ", original).shouldBeNull()
        }

        test("commentary much longer than the dictation falls back") {
            AutoCorrect.accept("x".repeat(original.length * 3), original).shouldBeNull()
        }

        test("a truncated answer falls back") {
            AutoCorrect.accept("Allora, ieri", original).shouldBeNull()
        }

        test("a short dictation may grow a little with punctuation, not into an essay") {
            AutoCorrect.accept("Ok, va bene.", "ok va bene") shouldBe "Ok, va bene."
            AutoCorrect.accept("I'm sorry, but I need more context before I can help with that request at all.", "ok")
                .shouldBeNull()
        }

        test("what comes back is never the instruction itself") {
            AutoCorrect.INSTRUCTION shouldNotContain "<text>"
        }
    }
})
