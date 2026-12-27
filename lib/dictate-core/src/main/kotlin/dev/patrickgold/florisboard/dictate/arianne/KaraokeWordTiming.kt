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

/**
 * One word of a transcript with its character range in the transcript and its time range in the audio.
 * [start] is inclusive, [end] exclusive; [startMs] inclusive, [endMs] exclusive (the last word ends at
 * the audio duration).
 */
data class KaraokeWord(
    val text: String,
    val start: Int,
    val end: Int,
    val startMs: Long,
    val endMs: Long,
)

/** A word timestamp reported by a transcription provider, in milliseconds from the start of the audio. */
data class KnownWordTiming(
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

/**
 * Pure, JVM-testable word timing for karaoke-style highlighting while a shared voice message plays.
 *
 * When the provider supplies real word timestamps that line up with the transcript they are used as
 * they are; otherwise (every provider today returns plain text) the words are spread across the audio
 * duration, each word weighted by its length plus a short pause after commas and a longer one after
 * sentence-ending punctuation, so the highlight follows natural speech closely enough for every
 * transcription provider.
 */
object KaraokeWordTiming {

    private const val COMMA_PAUSE = 2.0
    private const val SENTENCE_PAUSE = 4.0
    private const val MIN_WORD_WEIGHT = 1.0

    /** Splits [transcript] into whitespace-separated words, keeping their character offsets. */
    fun splitWords(transcript: String): List<Triple<String, Int, Int>> {
        val out = ArrayList<Triple<String, Int, Int>>()
        var i = 0
        while (i < transcript.length) {
            while (i < transcript.length && transcript[i].isWhitespace()) i++
            if (i >= transcript.length) break
            val start = i
            while (i < transcript.length && !transcript[i].isWhitespace()) i++
            out.add(Triple(transcript.substring(start, i), start, i))
        }
        return out
    }

    /**
     * Word timings for [transcript] over an audio of [durationMs]. [known] real timestamps are used
     * when they are usable (same number of words, or mappable in order); otherwise timings are
     * estimated. Returns an empty list for a blank transcript or a non-positive duration.
     */
    fun mapWordTimings(
        transcript: String,
        durationMs: Long,
        known: List<KnownWordTiming>? = null,
    ): List<KaraokeWord> {
        val words = splitWords(transcript)
        if (words.isEmpty() || durationMs <= 0L) return emptyList()

        if (!known.isNullOrEmpty()) {
            val real = fromKnown(words, known, durationMs)
            if (real != null) return real
        }
        return estimate(words, durationMs)
    }

    /**
     * Index of the word being spoken at [positionMs], or -1 when there are no words. Before the first
     * word starts the first word is active; at or past the end the last word stays active.
     */
    fun activeWordIndex(words: List<KaraokeWord>, positionMs: Long): Int {
        if (words.isEmpty()) return -1
        if (positionMs < words.first().startMs) return 0
        var lo = 0
        var hi = words.lastIndex
        var found = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (words[mid].startMs <= positionMs) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }

    /** Index of the word whose character range contains [offset], or -1 (e.g. on whitespace). */
    fun wordIndexAtOffset(words: List<KaraokeWord>, offset: Int): Int {
        for (i in words.indices) {
            val w = words[i]
            if (offset >= w.start && offset < w.end) return i
            // A tap just after the last character of a word lands on its end offset.
            if (offset == w.end && (i == words.lastIndex || words[i + 1].start > offset)) return i
        }
        return -1
    }

    private fun estimate(words: List<Triple<String, Int, Int>>, durationMs: Long): List<KaraokeWord> {
        val weights = words.map { weightOf(it.first) }
        val total = weights.sum()
        val out = ArrayList<KaraokeWord>(words.size)
        var acc = 0.0
        for (i in words.indices) {
            val startMs = Math.round(durationMs * acc / total)
            acc += weights[i]
            val endMs = if (i == words.lastIndex) durationMs else Math.round(durationMs * acc / total)
            val (text, start, end) = words[i]
            out.add(KaraokeWord(text, start, end, startMs.coerceIn(0L, durationMs), endMs.coerceIn(0L, durationMs)))
        }
        // Guard against rounding making a word end before it starts.
        for (i in 1 until out.size) {
            if (out[i].startMs < out[i - 1].startMs) {
                out[i] = out[i].copy(startMs = out[i - 1].startMs)
            }
        }
        return out
    }

    private fun weightOf(word: String): Double {
        val letters = word.count { it.isLetterOrDigit() }.coerceAtLeast(1)
        var w = letters.toDouble().coerceAtLeast(MIN_WORD_WEIGHT)
        val tail = word.trimEnd { !it.isLetterOrDigit() && it != '.' && it != ',' && it != '?' && it != '!' && it != ';' && it != ':' && it != '…' }
        when (tail.lastOrNull()) {
            ',', ';', ':' -> w += COMMA_PAUSE
            '.', '!', '?', '…' -> w += SENTENCE_PAUSE
        }
        return w
    }

    private fun normalize(s: String): String = s.filter { it.isLetterOrDigit() }.lowercase()

    /**
     * Uses provider timestamps when they can be matched to the transcript words in order. Returns null
     * when they cannot, so the caller falls back to estimation.
     */
    private fun fromKnown(
        words: List<Triple<String, Int, Int>>,
        known: List<KnownWordTiming>,
        durationMs: Long,
    ): List<KaraokeWord>? {
        val usable = known.filter { it.endMs >= it.startMs && it.startMs >= 0L }
        if (usable.isEmpty()) return null

        val starts = LongArray(words.size) { -1L }
        val ends = LongArray(words.size) { -1L }
        if (usable.size == words.size) {
            for (i in words.indices) {
                starts[i] = usable[i].startMs
                ends[i] = usable[i].endMs
            }
        } else {
            // Different tokenization (e.g. punctuation split off): walk both lists in order and match
            // by normalized text, letting one transcript word absorb several provider tokens.
            var k = 0
            for (i in words.indices) {
                val target = normalize(words[i].first)
                if (target.isEmpty()) continue
                while (k < usable.size && normalize(usable[k].text).isEmpty()) k++
                if (k >= usable.size) return null
                var acc = ""
                val s = usable[k].startMs
                var e = usable[k].endMs
                while (k < usable.size && acc.length < target.length) {
                    acc += normalize(usable[k].text)
                    e = usable[k].endMs
                    k++
                }
                if (acc != target) return null
                starts[i] = s
                ends[i] = e
            }
            if (starts.none { it >= 0L }) return null
        }

        // Fill words without a timestamp (pure punctuation) from their neighbours, keep monotonic.
        var last = 0L
        for (i in words.indices) {
            if (starts[i] < 0L) {
                starts[i] = last
                ends[i] = last
            }
            starts[i] = starts[i].coerceIn(last, durationMs)
            ends[i] = ends[i].coerceIn(starts[i], durationMs)
            last = starts[i]
        }
        for (i in words.indices) {
            val nextStart = if (i < words.lastIndex) starts[i + 1] else durationMs
            ends[i] = maxOf(ends[i], nextStart).coerceAtMost(durationMs)
            if (i < words.lastIndex) ends[i] = minOf(ends[i], maxOf(starts[i + 1], starts[i]))
        }
        ends[words.lastIndex] = durationMs
        return words.mapIndexed { i, (text, start, end) -> KaraokeWord(text, start, end, starts[i], ends[i]) }
    }
}
