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
import dev.patrickgold.florisboard.dictate.pill.PillRewriteAction
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith

class CustomDictionaryTest : FunSpec({

    context("reading an entry") {
        test("a bare word or phrase is a term") {
            CustomDictionary.parseEntry("BNESIM") shouldBe CustomDictionary.Entry.Term("BNESIM")
            CustomDictionary.parseEntry("  Matsei   Ruka ") shouldBe CustomDictionary.Entry.Term("Matsei Ruka")
        }

        test("wrong -> right, in any of the arrow spellings, is a replacement") {
            val expected = CustomDictionary.Entry.Replacement("bnesin", "BNESIM")
            CustomDictionary.parseEntry("bnesin -> BNESIM") shouldBe expected
            CustomDictionary.parseEntry("bnesin=>BNESIM") shouldBe expected
            CustomDictionary.parseEntry("bnesin \u2192 BNESIM") shouldBe expected
            CustomDictionary.parseEntry("bnesin = BNESIM") shouldBe expected
        }

        test("a phrase on the left side is kept whole") {
            CustomDictionary.parseEntry("b ne sim -> BNESIM") shouldBe
                CustomDictionary.Entry.Replacement("b ne sim", "BNESIM")
        }

        test("blank lines and half pairs are nothing") {
            CustomDictionary.parseEntry("   ").shouldBeNull()
            CustomDictionary.parseEntry("-> BNESIM").shouldBeNull()
            CustomDictionary.parseEntry("bnesin ->").shouldBeNull()
        }

        test("a block of lines reads line by line") {
            CustomDictionary.parseEntries("BNESIM\n\nScovai\nbnesin -> BNESIM") shouldContainExactly listOf(
                CustomDictionary.Entry.Term("BNESIM"),
                CustomDictionary.Entry.Term("Scovai"),
                CustomDictionary.Entry.Replacement("bnesin", "BNESIM"),
            )
        }
    }

    context("terms") {
        test("duplicates ignoring case go, the first spelling stays") {
            CustomDictionary.distinctTerms(listOf("BNESIM", "bnesim", " ", "Scovai")) shouldContainExactly
                listOf("BNESIM", "Scovai")
        }
    }

    context("putting the spelling back") {
        val terms = listOf("BNESIM", "Omnisage", "Matsei Ruka", "iPhone", "kubectl")

        test("a lowercase hearing becomes the listed spelling") {
            CustomDictionary.normalizeCasing("lavoro in bnesim da anni", terms) shouldBe "lavoro in BNESIM da anni"
            CustomDictionary.normalizeCasing("Bnesim e omnisage", terms) shouldBe "BNESIM e Omnisage"
        }

        test("a phrase matches over any spacing and keeps its capitals") {
            CustomDictionary.normalizeCasing("sono matsei ruka", terms) shouldBe "sono Matsei Ruka"
            CustomDictionary.normalizeCasing("matsei   ruka", terms) shouldBe "Matsei Ruka"
        }

        test("only whole words: a longer word containing the term is left alone") {
            CustomDictionary.normalizeCasing("bnesims and xbnesim", terms) shouldBe "bnesims and xbnesim"
            CustomDictionary.normalizeCasing("bnesim.", terms) shouldBe "BNESIM."
            CustomDictionary.normalizeCasing("(bnesim)", terms) shouldBe "(BNESIM)"
        }

        test("a lowercase-only term has no spelling to enforce") {
            CustomDictionary.normalizeCasing("Kubectl apply", terms) shouldBe "Kubectl apply"
        }

        test("mixed case terms are enforced") {
            CustomDictionary.normalizeCasing("my IPHONE broke", terms) shouldBe "my iPhone broke"
        }

        test("a term with regex characters is matched literally") {
            CustomDictionary.normalizeCasing("c++ and C++", listOf("C++")) shouldBe "C++ and C++"
            CustomDictionary.normalizeCasing("use a.b here", listOf("A.B")) shouldBe "use A.B here"
            CustomDictionary.normalizeCasing("use axb here", listOf("A.B")) shouldBe "use axb here"
        }

        test("nothing listed, nothing changed") {
            CustomDictionary.normalizeCasing("bnesim", emptyList()) shouldBe "bnesim"
            CustomDictionary.normalizeCasing("", terms) shouldBe ""
        }
    }

    context("the hint for the rewrites") {
        test("it lists the terms and asks for exact spelling and for near-misses to be repaired") {
            val hint = CustomDictionary.rewriteHint(listOf("BNESIM", "Omnisage"))
            hint shouldContain "BNESIM, Omnisage"
            hint shouldContain "exact spelling and casing"
            hint shouldContain "mis-hearing"
        }

        test("no terms, no hint") {
            CustomDictionary.rewriteHint(emptyList()) shouldBe ""
            CustomDictionary.withHint("Fix it.", emptyList()) shouldBe "Fix it."
        }

        test("a very long list is cut at the limits") {
            val many = (1..1000).map { "Term$it" }
            val hint = CustomDictionary.rewriteHint(many)
            hint shouldContain "Term1,"
            hint shouldNotContain "Term1000"
            (hint.length < CustomDictionary.MAX_HINT_CHARS + 400) shouldBe true
        }

        test("all three pill prompts carry it and keep their own wording first") {
            for (action in PillRewriteAction.entries) {
                val instruction = PillRewrite.instructionFor(action, listOf("BNESIM"))
                instruction shouldStartWith action.instruction
                instruction shouldContain "BNESIM"
            }
            PillRewrite.instructionFor(PillRewriteAction.FIX_GRAMMAR, emptyList()) shouldBe
                PillRewriteAction.FIX_GRAMMAR.instruction
        }
    }
})
