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

/**
 * Suggestions for more than one language at once, for multilingual typing (issue #190).
 *
 * Multilingual typing used to stop at the validity check: an English word typed with the Italian subtype
 * active was no longer corrected into Italian, but everything the strip *offered* — completions, fixes,
 * next-word predictions — still came from the active language alone. Someone writing English with an
 * Italian subtype active saw Italian completions for every English word.
 *
 * The provider now asks every accepted language for its own list and this object folds them into one.
 * There is no language detection model behind it, deliberately: the evidence is the words the user has
 * just written. A word only one of the languages knows says something about which language the sentence
 * is in; a word both know (`come`, `a`, `me`) says nothing and is not counted. The language the recent
 * words point to leads the strip, and it is the only one allowed to replace a word silently — a fix into
 * the other language is still offered, but only as a tap.
 *
 * Kept free of Android and of the provider so the ranking can be tested on its own.
 */
object MultilingualSuggestions {

    /** How many of the words before the cursor are read to decide which language is being written. */
    const val RECENT_WORDS = 5

    /**
     * How much weight each older word keeps relative to the one after it. The word just written says the
     * most about the next one; a word five back is still evidence, but a language switch mid-sentence
     * should win within two or three words.
     */
    private const val RECENCY_DECAY = 0.7

    /**
     * How many strip positions a candidate from a language other than the leading one is pushed back.
     * 1.5 rather than a whole number so no tie is ever possible between the two lists: the leading
     * language's first two candidates come first, then the other language's best, and so on.
     */
    const val OTHER_LANGUAGE_OFFSET = 1.5

    /**
     * When the recent words say nothing (an empty field, or only words both languages share), the
     * active language still leads, but by less: its best candidate first, then the other language's
     * best, so an English word started in a fresh field shows English from its first letters.
     */
    const val UNDECIDED_OFFSET = 0.5

    /**
     * The language the recent words were written in, or null when they do not tell.
     *
     * @param recentWords for each of the last words, oldest first, the set of [languages] that know it.
     * @param languages the accepted languages, in preference order.
     */
    fun recentLanguage(recentWords: List<Set<String>>, languages: List<String>): String? {
        if (languages.size < 2) return languages.firstOrNull()
        val scores = HashMap<String, Double>()
        var weight = 1.0
        for (knownIn in recentWords.asReversed().take(RECENT_WORDS)) {
            // A word only one language knows is evidence; one known in several, or in none (a name, a
            // typo), is not.
            if (knownIn.size == 1) {
                val lang = knownIn.first()
                if (lang in languages) scores[lang] = (scores[lang] ?: 0.0) + weight
            }
            weight *= RECENCY_DECAY
        }
        val best = scores.maxByOrNull { it.value } ?: return null
        // A dead heat is no evidence either.
        if (scores.count { it.value == best.value } > 1) return null
        return best.key
    }

    /**
     * Merges the per-language candidate lists into one strip.
     *
     * Each list keeps its own internal order — every language already ranks its own candidates with
     * everything it knows (context, the user's own words, frequency) — and the lists are interleaved
     * by position, the [leading] language's candidates ahead by [offset] positions. Equal positions are
     * settled by confidence (dictionary frequency). Duplicates keep their best-placed occurrence.
     *
     * At most one candidate stays eligible for auto-commit, and only one from the [leading] language:
     * a silent swap into a language the user is not writing is exactly the failure multilingual typing
     * exists to stop. Every other eligible candidate is passed through [demote].
     */
    fun <T> merge(
        lists: List<Pair<String, List<T>>>,
        leading: String,
        offset: Double,
        maxCount: Int,
        keyOf: (T) -> String,
        confidenceOf: (T) -> Double,
        isEligible: (T) -> Boolean,
        demote: (T) -> T,
    ): List<T> {
        data class Ranked<T>(val lang: String, val position: Double, val confidence: Double, val item: T)
        val ranked = ArrayList<Ranked<T>>()
        for ((lang, items) in lists) {
            val shift = if (lang == leading) 0.0 else offset
            items.forEachIndexed { i, item -> ranked.add(Ranked(lang, i + shift, confidenceOf(item), item)) }
        }
        ranked.sortWith(compareBy<Ranked<T>> { it.position }.thenByDescending { it.confidence })
        val seen = HashSet<String>()
        val out = ArrayList<T>(maxCount)
        var autoCommitTaken = false
        for (r in ranked) {
            if (out.size >= maxCount) break
            if (!seen.add(keyOf(r.item))) continue
            val keepEligible = isEligible(r.item) && r.lang == leading && !autoCommitTaken
            if (keepEligible) autoCommitTaken = true
            out.add(if (isEligible(r.item) && !keepEligible) demote(r.item) else r.item)
        }
        return out
    }
}
