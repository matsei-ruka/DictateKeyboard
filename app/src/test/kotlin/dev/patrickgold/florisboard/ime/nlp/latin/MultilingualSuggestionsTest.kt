/*
 * Copyright (C) 2026 DevEmperor (Dictate)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.ime.nlp.latin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The merge behind multilingual suggestions (issue #190): which language leads, how the lists
 * interleave, and that a silent swap only ever goes into the language being written.
 */
class MultilingualSuggestionsTest {

    private data class C(val text: String, val confidence: Double = 0.5, val eligible: Boolean = false)

    private val it = "it"
    private val en = "en"
    private val langs = listOf(it, en)

    private fun merge(
        lists: List<Pair<String, List<C>>>,
        leading: String,
        offset: Double = MultilingualSuggestions.OTHER_LANGUAGE_OFFSET,
        max: Int = 8,
    ) = MultilingualSuggestions.merge(
        lists = lists,
        leading = leading,
        offset = offset,
        maxCount = max,
        keyOf = { c -> c.text.lowercase() },
        confidenceOf = { c -> c.confidence },
        isEligible = { c -> c.eligible },
        demote = { c -> c.copy(eligible = false) },
    )

    @Test
    fun `English words before the cursor make English lead`() {
        // "I think" — both words English only.
        assertEquals(en, MultilingualSuggestions.recentLanguage(listOf(setOf(en), setOf(en)), langs))
    }

    @Test
    fun `words both languages know are no evidence`() {
        assertNull(MultilingualSuggestions.recentLanguage(listOf(setOf(it, en), setOf(it, en)), langs))
        assertNull(MultilingualSuggestions.recentLanguage(emptyList(), langs))
        // A name or a typo, known nowhere, is no evidence either.
        assertNull(MultilingualSuggestions.recentLanguage(listOf(emptySet()), langs))
    }

    @Test
    fun `the most recent words outweigh older ones`() {
        // "ciao amico, see you" — two Italian words, then two English ones: the switch wins.
        val words = listOf(setOf(it), setOf(it), setOf(en), setOf(en))
        assertEquals(en, MultilingualSuggestions.recentLanguage(words, langs))
        // …and one English word after three Italian ones is not yet enough.
        val one = listOf(setOf(it), setOf(it), setOf(it), setOf(en))
        assertEquals(it, MultilingualSuggestions.recentLanguage(one, langs))
    }

    @Test
    fun `only the last few words are read`() {
        val words = List(10) { _ -> setOf(it) } + List(MultilingualSuggestions.RECENT_WORDS) { _ -> setOf(en) }
        assertEquals(en, MultilingualSuggestions.recentLanguage(words, langs))
    }

    @Test
    fun `one language alone is always the answer`() {
        assertEquals(it, MultilingualSuggestions.recentLanguage(listOf(setOf(en)), listOf(it)))
    }

    @Test
    fun `the leading language comes first and the other interleaves behind it`() {
        val merged = merge(
            listOf(
                it to listOf(C("tento"), C("tenda"), C("tenore")),
                en to listOf(C("tent"), C("tenth"), C("tennis")),
            ),
            leading = en,
        )
        assertEquals(listOf("tent", "tenth", "tento", "tennis", "tenda", "tenore"), merged.map { c -> c.text })
    }

    @Test
    fun `undecided, the active language keeps the first slot only`() {
        val merged = merge(
            listOf(
                it to listOf(C("tento"), C("tenda")),
                en to listOf(C("tent"), C("tenth")),
            ),
            leading = it,
            offset = MultilingualSuggestions.UNDECIDED_OFFSET,
        )
        assertEquals(listOf("tento", "tent", "tenda", "tenth"), merged.map { c -> c.text })
    }

    @Test
    fun `only the leading language may correct silently`() {
        // "thw" typed in an English sentence: Italian would swap it for "tre", English for "the".
        val merged = merge(
            listOf(
                it to listOf(C("tre", eligible = true)),
                en to listOf(C("the", eligible = true)),
            ),
            leading = en,
        )
        assertEquals(listOf(C("the", eligible = true), C("tre", eligible = false)), merged)
    }

    @Test
    fun `a fix into the other language stays a tap away`() {
        val merged = merge(
            listOf(
                it to listOf(C("tre", eligible = true)),
                en to listOf(C("thw")),
            ),
            leading = en,
        )
        assertEquals(0, merged.count { c -> c.eligible })
        assertEquals(setOf("tre", "thw"), merged.map { c -> c.text }.toSet())
    }

    @Test
    fun `at most one candidate is eligible`() {
        val merged = merge(listOf(en to listOf(C("the", eligible = true), C("tho", eligible = true))), leading = en)
        assertEquals(1, merged.count { c -> c.eligible })
    }

    @Test
    fun `a word both languages offer appears once, where it ranks best`() {
        val merged = merge(
            listOf(
                it to listOf(C("Hotel"), C("hostess")),
                en to listOf(C("hotel"), C("host")),
            ),
            leading = en,
        )
        assertEquals(listOf("hotel", "host", "hostess"), merged.map { c -> c.text })
    }

    @Test
    fun `equal positions are settled by frequency`() {
        val merged = merge(
            listOf(
                it to listOf(C("aa", confidence = 0.6)),
                en to listOf(C("bb", confidence = 0.9)),
            ),
            leading = en,
            offset = 0.0,
        )
        assertEquals(listOf("bb", "aa"), merged.map { c -> c.text })
    }

    @Test
    fun `the strip is capped`() {
        val merged = merge(
            listOf(
                it to List(5) { i -> C("i$i") },
                en to List(5) { i -> C("e$i") },
            ),
            leading = en,
            max = 4,
        )
        assertEquals(4, merged.size)
    }
}
