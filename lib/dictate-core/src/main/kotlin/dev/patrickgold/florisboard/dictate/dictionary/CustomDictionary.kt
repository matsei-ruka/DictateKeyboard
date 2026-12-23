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

/**
 * The custom dictionary of Dictate Voice: the names and jargon a speech model keeps getting wrong
 * ("BNESIM", "Omnisage") and, optionally, what a wrong hearing should become ("bnesin -> BNESIM").
 *
 * It is one list from the user's point of view and three mechanisms underneath, all of which already
 * exist in Dictate and are only fed from here: the words ride on every transcription request (prompt or
 * term list, per provider), the `wrong -> right` pairs are the deterministic find-and-replace dictionary,
 * and [normalizeCasing] puts the spelling of a listed word back after the model has cased it its own way.
 * This file holds the parts that are pure text: reading an entry, the casing pass and the hint that goes
 * into the three pill rewrites.
 */
object CustomDictionary {
    /** One line the user typed: a plain term, or a spoken form that should become a term. */
    sealed interface Entry {
        data class Term(val word: String) : Entry
        data class Replacement(val from: String, val to: String) : Entry
    }

    private val ARROWS = listOf("->", "=>", "\u2192", "\u2794", "=")

    /**
     * Reads one entry. `bnesin -> BNESIM` (or `=>`, an arrow glyph, or `=`) is a [Entry.Replacement];
     * anything else is a [Entry.Term]. Null for a blank line, or a pair with either side empty.
     */
    fun parseEntry(line: String): Entry? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        val arrow = ARROWS.map { it to trimmed.indexOf(it) }.filter { it.second >= 0 }.minByOrNull { it.second }
        if (arrow == null) return Entry.Term(trimmed.replace(Regex("\\s+"), " "))
        val from = trimmed.substring(0, arrow.second).trim().replace(Regex("\\s+"), " ")
        val to = trimmed.substring(arrow.second + arrow.first.length).trim().replace(Regex("\\s+"), " ")
        if (from.isEmpty() || to.isEmpty()) return null
        return Entry.Replacement(from, to)
    }

    /** Every non-blank line of [text] as an entry, in order. */
    fun parseEntries(text: String): List<Entry> = text.lines().mapNotNull { parseEntry(it) }

    /** [terms] with duplicates (ignoring case) and blanks dropped; the first spelling wins. */
    fun distinctTerms(terms: List<String>): List<String> {
        val seen = HashSet<String>()
        return terms.map { it.trim() }.filter { it.isNotEmpty() && seen.add(it.lowercase()) }
    }

    /**
     * Whether [term] has a spelling to enforce: a lowercase-only word has none (changing "Kubectl" at the
     * start of a sentence to "kubectl" would be the model being right and us being wrong).
     */
    private fun hasCasing(term: String): Boolean = term.any { it.isUpperCase() } || term.any { it.isDigit() }

    private fun boundaryRegex(term: String): Regex {
        // Spaces inside a phrase match any run of whitespace; the edges must not touch another letter/digit.
        val body = term.trim().split(' ').filter { it.isNotEmpty() }.joinToString("\\s+") { Regex.escape(it) }
        return Regex("(?<![\\p{L}\\p{N}])$body(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
    }

    /**
     * Puts every listed term back in its listed spelling: "bnesim" and "Bnesim" become "BNESIM" when the
     * list says "BNESIM". Whole words only, case-insensitive, and only for terms that have a casing to
     * enforce. Costs nothing and cannot invent text: it only changes the letters' case.
     */
    fun normalizeCasing(text: String, terms: List<String>): String {
        if (text.isEmpty() || terms.isEmpty()) return text
        var result = text
        // Longest first, so "Matsei Ruka" wins over a shorter listed "Matsei".
        for (term in distinctTerms(terms).filter(::hasCasing).sortedByDescending { it.length }) {
            val regex = runCatching { boundaryRegex(term) }.getOrNull() ?: continue
            result = regex.replace(result) { term }
        }
        return result
    }

    /** At most this many terms, and this many characters, go into a rewrite prompt. */
    const val MAX_HINT_TERMS = 150
    const val MAX_HINT_CHARS = 2000

    /**
     * The sentence appended to a rewrite instruction so the model keeps the listed spellings and repairs
     * near-misses of them ("b ne sim", "bnesin" -> "BNESIM"). Empty when there is nothing listed.
     */
    fun rewriteHint(terms: List<String>): String {
        val usable = distinctTerms(terms)
        if (usable.isEmpty()) return ""
        val list = StringBuilder()
        var count = 0
        for (term in usable) {
            if (count >= MAX_HINT_TERMS || list.length + term.length + 2 > MAX_HINT_CHARS) break
            if (count > 0) list.append(", ")
            list.append(term)
            count++
        }
        return "The user's custom dictionary (names and terms, exact spelling and casing): $list. " +
            "Always write these exactly as listed, and when a word or phrase in the text is a mis-hearing, " +
            "misspelling or spaced-out version of one of them, replace it with the listed form."
    }

    /** [instruction] followed by the dictionary hint, when there is one. */
    fun withHint(instruction: String, terms: List<String>): String {
        val hint = rewriteHint(terms)
        return if (hint.isEmpty()) instruction else "$instruction $hint"
    }
}
