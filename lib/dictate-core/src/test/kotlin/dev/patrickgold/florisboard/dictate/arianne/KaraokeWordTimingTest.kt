/*
 * Copyright (C) 2026 Matsei Ruka (Arianne)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.dictate.arianne

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KaraokeWordTimingTest {

    @Test
    fun estimatedTimingsCoverTheWholeDurationInOrder() {
        val transcript = "Ciao Luca, ci vediamo giovedì? Perfetto!"
        val words = KaraokeWordTiming.mapWordTimings(transcript, 6000)
        assertEquals(listOf("Ciao", "Luca,", "ci", "vediamo", "giovedì?", "Perfetto!"), words.map { it.text })
        assertEquals(0L, words.first().startMs)
        assertEquals(6000L, words.last().endMs)
        for (i in words.indices) {
            assertEquals(transcript.substring(words[i].start, words[i].end), words[i].text)
            assertTrue(words[i].endMs >= words[i].startMs)
            if (i > 0) assertEquals(words[i - 1].endMs, words[i].startMs)
        }
    }

    @Test
    fun longerWordsAndPunctuationPausesGetMoreTime() {
        val words = KaraokeWordTiming.mapWordTimings("a straordinariamente b. c", 10000)
        val a = words[0].endMs - words[0].startMs
        val long = words[1].endMs - words[1].startMs
        val b = words[2].endMs - words[2].startMs
        val c = words[3].endMs - words[3].startMs
        assertTrue(long > a * 3, "long word should last much longer than 'a'")
        assertTrue(b > c, "a sentence-ending period adds a pause")
        assertTrue(b > a, "pause after 'b.' makes it longer than 'a'")
    }

    @Test
    fun blankTranscriptOrZeroDurationHasNoTimings() {
        assertTrue(KaraokeWordTiming.mapWordTimings("", 5000).isEmpty())
        assertTrue(KaraokeWordTiming.mapWordTimings("   ", 5000).isEmpty())
        assertTrue(KaraokeWordTiming.mapWordTimings("hello world", 0).isEmpty())
    }

    @Test
    fun realWordTimestampsAreUsedWhenTheyMatch() {
        val known = listOf(
            KnownWordTiming("Hello", 200, 700),
            KnownWordTiming("there", 900, 1400),
            KnownWordTiming("friend", 1500, 2300),
        )
        val words = KaraokeWordTiming.mapWordTimings("Hello there friend", 3000, known)
        assertEquals(200L, words[0].startMs)
        assertEquals(900L, words[1].startMs)
        assertEquals(1500L, words[2].startMs)
        assertEquals(3000L, words[2].endMs)
    }

    @Test
    fun mismatchedRealTimestampsFallBackToEstimation() {
        val known = listOf(KnownWordTiming("Goodbye", 0, 500), KnownWordTiming("moon", 500, 900))
        val words = KaraokeWordTiming.mapWordTimings("Hello there friend", 3000, known)
        assertEquals(3, words.size)
        assertEquals(0L, words.first().startMs)
        assertEquals(3000L, words.last().endMs)
    }

    @Test
    fun activeWordLookupFollowsPosition() {
        val words = KaraokeWordTiming.mapWordTimings("one two three four", 4000)
        assertEquals(-1, KaraokeWordTiming.activeWordIndex(emptyList(), 100))
        assertEquals(0, KaraokeWordTiming.activeWordIndex(words, 0))
        assertEquals(1, KaraokeWordTiming.activeWordIndex(words, words[1].startMs))
        assertEquals(1, KaraokeWordTiming.activeWordIndex(words, words[1].endMs - 1))
        assertEquals(2, KaraokeWordTiming.activeWordIndex(words, words[2].startMs + 5))
        assertEquals(3, KaraokeWordTiming.activeWordIndex(words, 4000))
        assertEquals(3, KaraokeWordTiming.activeWordIndex(words, 99999))
    }

    @Test
    fun tappingACharacterFindsItsWord() {
        val transcript = "one two three"
        val words = KaraokeWordTiming.mapWordTimings(transcript, 3000)
        assertEquals(0, KaraokeWordTiming.wordIndexAtOffset(words, 1))
        assertEquals(1, KaraokeWordTiming.wordIndexAtOffset(words, 5))
        assertEquals(2, KaraokeWordTiming.wordIndexAtOffset(words, 12))
        assertEquals(0, KaraokeWordTiming.wordIndexAtOffset(words, 3)) // just past "one": still that word
    }
}
