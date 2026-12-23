/*
 * Copyright (C) 2026 Matsei Ruka (Dictate Voice spinoff)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.dictate.pill

import dev.patrickgold.florisboard.dictate.data.prompts.DictatePromptDefaults
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf

class PillRewriteTest : FunSpec({

    context("the three prompts") {
        test("each one is the agreed wording") {
            PillRewriteAction.FIX_GRAMMAR.instruction shouldBe
                "Fix grammar, spelling, and punctuation in the following text. Keep the original language, " +
                "meaning, and tone. Return only the corrected text."
            PillRewriteAction.IMPROVE_WRITING.instruction shouldBe
                "Improve the clarity, flow, and wording of the following text while keeping the original " +
                "language and meaning. Return only the improved text."
            PillRewriteAction.MAKE_FORMAL.instruction shouldBe
                "Rewrite the following text in a clear, polite, professional, formal tone while keeping the " +
                "original language and meaning. Return only the rewritten text."
        }

        test("all of them keep the language and ask for the bare text") {
            for (action in PillRewriteAction.entries) {
                action.instruction shouldContain "language"
                action.instruction shouldContain "Return only"
            }
        }

        test("the request carries the dictation inside the text frame") {
            val request = DictatePromptDefaults.buildRewordingRequest(
                PillRewriteAction.FIX_GRAMMAR.instruction, null, "ciao come stai oggi",
            )
            request shouldContain "<text>\nciao come stai oggi\n</text>"
        }
    }

    context("cleaning the answer") {
        test("plain text is kept, trimmed") {
            PillRewrite.clean("  Ciao, come stai oggi?\n", "ciao come stai oggi") shouldBe "Ciao, come stai oggi?"
        }

        test("quotes around the whole answer go, unless the dictation had them") {
            PillRewrite.clean("\"Hello there.\"", "hello there") shouldBe "Hello there."
            PillRewrite.clean("\u00ABCiao a tutti.\u00BB", "ciao a tutti") shouldBe "Ciao a tutti."
            PillRewrite.clean("\"Hello there.\"", "\"hello there\"") shouldBe "\"Hello there.\""
        }

        test("quotes inside the answer stay") {
            PillRewrite.clean("He said \"yes\" and \"no\".", "he said yes and no") shouldBe
                "He said \"yes\" and \"no\"."
            PillRewrite.clean("\"One\" and \"two\"", "one and two") shouldBe "\"One\" and \"two\""
        }

        test("the frame tags a model copies back are removed") {
            PillRewrite.clean("<text>\nGood morning.\n</text>", "good morning") shouldBe "Good morning."
        }

        test("a blank answer is no answer") {
            PillRewrite.clean("   \n", "good morning").shouldBeNull()
            PillRewrite.clean("<text></text>", "good morning").shouldBeNull()
        }
    }

    context("replacing the last dictation in the field") {
        val d = PillDelivered(text = "ciao come stai", lead = " ", trail = " ")

        test("the span is looked for with its separators first, bare last") {
            d.deleteCandidates() shouldContainExactly listOf(" ciao come stai ", " ciao come stai", "ciao come stai")
            PillDelivered("ciao").deleteCandidates() shouldContainExactly listOf("ciao")
            PillDelivered("").deleteCandidates() shouldContainExactly emptyList()
        }

        test("the seam survives the rewrite, whichever span was found") {
            d.replacementFor(" ciao come stai ", "Ciao, come stai?") shouldBe " Ciao, come stai? "
            d.replacementFor(" ciao come stai", "Ciao, come stai?") shouldBe " Ciao, come stai?"
            d.replacementFor("ciao come stai", "Ciao, come stai?") shouldBe "Ciao, come stai?"
        }

        test("the tracked span follows the rewrite, so a second one finds the first one's result") {
            val first = d.afterRewrite("Ciao, come stai?", " ciao come stai ")
            first shouldBe PillDelivered("Ciao, come stai?", " ", " ")
            first.deleteCandidates().first() shouldBe " Ciao, come stai? "

            val second = first.afterRewrite("Buongiorno, come sta?", first.deleteCandidates().first())
            second.text shouldBe "Buongiorno, come sta?"
            second.inField shouldBe " Buongiorno, come sta? "
        }

        test("a span found without its trailing space is tracked without it") {
            d.afterRewrite("Ciao.", " ciao come stai") shouldBe PillDelivered("Ciao.", " ", "")
            d.afterRewrite("Ciao.", "ciao come stai") shouldBe PillDelivered("Ciao.", "", "")
        }

        test("a clipboard delivery stays a clipboard delivery through a rewrite") {
            val c = PillDelivered("hello", delivery = PillDelivery.CLIPBOARD)
            c.afterRewrite("Hello.", "hello").delivery shouldBe PillDelivery.CLIPBOARD
        }
    }

    context("the strip of buttons on the pill") {
        val t0 = 1_000L

        test("it opens right after a dictation and waits fifteen seconds") {
            PillBar.onDictationFinished(t0) shouldBe PillBarState.Open(t0 + 15_000L)
        }

        test("it collapses to the idle pill when nobody taps") {
            val open = PillBar.onDictationFinished(t0)
            PillBar.onTick(open, t0 + 14_999L) shouldBe open
            PillBar.onTick(open, t0 + 15_000L) shouldBe PillBarState.Hidden
        }

        test("a tap starts the rewrite and holds the buttons") {
            val busy = PillBar.onTap(PillBar.onDictationFinished(t0), PillRewriteAction.MAKE_FORMAL)
            busy shouldBe PillBarState.Busy(PillRewriteAction.MAKE_FORMAL)
            PillBar.accepts(busy) shouldBe false
            // a second tap while it runs changes nothing — no duplicate request
            PillBar.onTap(busy, PillRewriteAction.FIX_GRAMMAR) shouldBe busy
        }

        test("a running rewrite never times out, and the close button waits for it") {
            val busy = PillBarState.Busy(PillRewriteAction.FIX_GRAMMAR)
            PillBar.onTick(busy, t0 + 10 * 60_000L) shouldBe busy
            PillBar.onClose(busy) shouldBe busy
        }

        test("after a rewrite the strip stays up with a fresh countdown, so rewrites chain") {
            val busy = PillBar.onTap(PillBar.onDictationFinished(t0), PillRewriteAction.FIX_GRAMMAR)
            val after = PillBar.onRewriteEnded(busy, t0 + 5_000L)
            after shouldBe PillBarState.Open(t0 + 20_000L)
            PillBar.accepts(after) shouldBe true
            PillBar.onTap(after, PillRewriteAction.MAKE_FORMAL) shouldBe
                PillBarState.Busy(PillRewriteAction.MAKE_FORMAL)
        }

        test("a tap with the strip hidden does nothing") {
            PillBar.onTap(PillBarState.Hidden, PillRewriteAction.FIX_GRAMMAR) shouldBe PillBarState.Hidden
            PillBar.onRewriteEnded(PillBarState.Hidden, t0) shouldBe PillBarState.Hidden
        }

        test("the close button and a new recording both put it away") {
            PillBar.onClose(PillBar.onDictationFinished(t0)) shouldBe PillBarState.Hidden
            PillBar.onRecordingStarted() shouldBe PillBarState.Hidden
            PillBar.onDictationFinished(t0).shouldBeInstanceOf<PillBarState.Open>()
        }
    }
})
