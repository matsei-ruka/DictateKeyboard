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

/**
 * The three one-tap rewrites offered on the floating pill right after a dictation (Dictate Voice).
 *
 * Every instruction names the language rule and the "only the text" rule itself, so it holds with any
 * provider and without the user's own system prompt.
 */
enum class PillRewriteAction(val instruction: String) {
    FIX_GRAMMAR(
        "Fix grammar, spelling, and punctuation in the following text. Keep the original language, " +
            "meaning, and tone. Return only the corrected text.",
    ),
    IMPROVE_WRITING(
        "Improve the clarity, flow, and wording of the following text while keeping the original " +
            "language and meaning. Return only the improved text.",
    ),
    MAKE_FORMAL(
        "Rewrite the following text in a clear, polite, professional, formal tone while keeping the " +
            "original language and meaning. Return only the rewritten text.",
    ),
}

/** Where a dictation ended up, which decides how a rewrite of it is delivered. */
enum class PillDelivery {
    /** Written into a text field: the keyboard's own connection or the accessibility node. */
    FIELD,

    /** Only on the system clipboard — no field took it. */
    CLIPBOARD,
}

/**
 * The last dictation as delivered: the [text] itself, the [lead] space put in front of it and the [trail]
 * space behind it (what the field really holds is [inField]), and where it went.
 *
 * A rewrite replaces exactly this span and then becomes the new tracked span, so rewrites chain
 * (Fix grammar, then Make formal) without ever touching the user's other text.
 */
data class PillDelivered(
    val text: String,
    val lead: String = "",
    val trail: String = "",
    val delivery: PillDelivery = PillDelivery.FIELD,
) {
    /** What the field holds for this dictation, separators included. */
    val inField: String get() = lead + text + trail

    /**
     * The spans to look for in the field, most exact first: with both separators, with the leading one,
     * the bare text. The first one the field still ends in is the one deleted.
     */
    fun deleteCandidates(): List<String> =
        listOf(inField, lead + text, text).filter { it.isNotEmpty() }.distinct()

    /** What to write in place of the span [deleted] (one of [deleteCandidates]) so the seam is kept. */
    fun replacementFor(deleted: String, newText: String): String = when (deleted) {
        inField -> lead + newText + trail
        lead + text -> lead + newText
        else -> newText
    }

    /** The span after a rewrite landed, ready for the next one. */
    fun afterRewrite(newText: String, deleted: String): PillDelivered = when (deleted) {
        inField -> copy(text = newText)
        lead + text -> copy(text = newText, trail = "")
        else -> copy(text = newText, lead = "", trail = "")
    }
}

object PillRewrite {
    /** The instruction for [action], with the user's custom dictionary ([terms]) added when there is one. */
    fun instructionFor(action: PillRewriteAction, terms: List<String>): String =
        dev.patrickgold.florisboard.dictate.dictionary.CustomDictionary.withHint(action.instruction, terms)

    /**
     * The model's answer as text for the field: tags the request framing may have come back with are
     * gone, so are quotes wrapped around the whole answer when the original had none, and the ends are
     * trimmed. Null for a blank answer — a rewrite must never replace a dictation with nothing.
     */
    fun clean(raw: String, original: String): String? {
        var out = raw.trim()
        if (out.startsWith("<text>") && out.endsWith("</text>")) {
            out = out.removePrefix("<text>").removeSuffix("</text>").trim()
        }
        val quotes = listOf('"' to '"', '\u201C' to '\u201D', '\u00AB' to '\u00BB', '\'' to '\'')
        val originalQuoted = quotes.any { (o, c) ->
            original.trim().let { it.length > 1 && it.first() == o && it.last() == c }
        }
        if (!originalQuoted) {
            for ((open, close) in quotes) {
                if (out.length > 1 && out.first() == open && out.last() == close &&
                    out.drop(1).dropLast(1).none { it == open || it == close }
                ) {
                    out = out.substring(1, out.length - 1).trim()
                    break
                }
            }
        }
        return out.takeIf { it.isNotBlank() }
    }
}

/** What the strip of three rewrite buttons on the pill is doing. */
sealed interface PillBarState {
    /** Not on screen. */
    data object Hidden : PillBarState

    /** On screen, waiting for a tap, until [expiresAtMs]. */
    data class Open(val expiresAtMs: Long) : PillBarState

    /** A rewrite is running: the buttons are held, so a second tap cannot start a second request. */
    data class Busy(val action: PillRewriteAction) : PillBarState
}

/** The transitions of [PillBarState], kept free of Android so they can be tested. */
object PillBar {
    /** How long the strip waits for a tap before it collapses back to the idle pill. */
    const val AUTO_COLLAPSE_MS = 15_000L

    fun onDictationFinished(nowMs: Long): PillBarState = PillBarState.Open(nowMs + AUTO_COLLAPSE_MS)

    /** A tap on [action]: starts it when the strip is waiting, ignored while busy or hidden. */
    fun onTap(state: PillBarState, action: PillRewriteAction): PillBarState =
        if (state is PillBarState.Open) PillBarState.Busy(action) else state

    /** The rewrite ended, well or not: the strip stays up, with a fresh countdown, for the next one. */
    fun onRewriteEnded(state: PillBarState, nowMs: Long): PillBarState =
        if (state is PillBarState.Busy) PillBarState.Open(nowMs + AUTO_COLLAPSE_MS) else state

    /** The clock moved on: an open strip that waited long enough collapses; a busy one never does. */
    fun onTick(state: PillBarState, nowMs: Long): PillBarState =
        if (state is PillBarState.Open && nowMs >= state.expiresAtMs) PillBarState.Hidden else state

    /** The × button. Not while busy: the result still has somewhere to go. */
    fun onClose(state: PillBarState): PillBarState =
        if (state is PillBarState.Busy) state else PillBarState.Hidden

    /** A new recording starts: whatever the strip was offering is stale. */
    fun onRecordingStarted(): PillBarState = PillBarState.Hidden

    /** Whether a tap on a rewrite button would start one now. */
    fun accepts(state: PillBarState): Boolean = state is PillBarState.Open
}
