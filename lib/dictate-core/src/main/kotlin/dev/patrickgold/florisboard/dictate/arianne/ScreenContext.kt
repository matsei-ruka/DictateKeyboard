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

import java.util.Locale

/**
 * Pure, platform-free representation of one visible UI node read on-demand from the active window.
 * Kept in lib/dictate-core so classification, privacy filtering, and prompt formatting are fully
 * unit-testable on the JVM without Android framework mocks.
 */
data class ScreenNode(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val isEditable: Boolean = false,
    val isFocused: Boolean = false,
    val isClickable: Boolean = false,
    val isPassword: Boolean = false,
    val isVisibleToUser: Boolean = true,
    val className: String? = null,
    val viewIdResourceName: String? = null,
)

/** Outcome of an on-demand screen context capture. */
sealed class ScreenCaptureResult {
    data class Captured(val context: ScreenContext) : ScreenCaptureResult()
    data class Blocked(val packageName: String) : ScreenCaptureResult()
    object Empty : ScreenCaptureResult()
}

/**
 * Structured, privacy-filtered snapshot of visible text in the active app underneath the floating
 * pill. Only ever created when the user explicitly triggers Draft Reply or Live Prompt.
 */
data class ScreenContext(
    val packageName: String,
    val appName: String,
    val header: String? = null,
    val lines: List<String> = emptyList(),
    val currentDraft: String? = null,
    val isChatApp: Boolean = false,
    val capturedAtMs: Long = 0L,
) {
    /**
     * Renders a compact, LLM-ready summary capped at [maxChars] characters, preferring the most
     * recent lines at the bottom of the screen if truncation is needed.
     */
    fun formatForPrompt(maxChars: Int = ScreenContextClassifier.MAX_CHARS): String {
        val headerBlock = buildString {
            val resolvedApp = appName.ifBlank { packageName }
            if (resolvedApp.isNotBlank()) append("App: ").append(resolvedApp).append('\n')
            if (!header.isNullOrBlank()) append("Header: ").append(header.trim()).append('\n')
        }
        val draftBlock = if (!currentDraft.isNullOrBlank()) {
            "\nCurrent unsent draft in input field: " + currentDraft.trim()
        } else {
            ""
        }
        val contentPrefix = if (isChatApp) "Recent messages (oldest to newest):\n" else "Visible screen content:\n"
        val budget = (maxChars - headerBlock.length - contentPrefix.length - draftBlock.length)
            .coerceAtLeast(120)

        val keptLines = ArrayDeque<String>()
        var used = 0
        for (i in lines.lastIndex downTo 0) {
            val line = lines[i].trim()
            if (line.isEmpty()) continue
            val cost = line.length + if (keptLines.isEmpty()) 0 else 1
            if (used + cost > budget) {
                if (keptLines.isEmpty()) {
                    keptLines.addFirst(line.takeLast(budget))
                }
                break
            }
            keptLines.addFirst(line)
            used += cost
        }

        return buildString {
            append(headerBlock)
            if (keptLines.isNotEmpty()) {
                append(contentPrefix)
                append(keptLines.joinToString("\n"))
            }
            append(draftBlock)
        }.trim()
    }
}

/**
 * Privacy guard, UI-noise filter, and chat-bubble classifier for on-demand screen reading.
 */
object ScreenContextClassifier {

    const val MAX_NODES = 450
    const val MAX_CHARS = 3500
    const val MAX_LINES = 20

    private val OWN_PACKAGES = setOf(
        "ai.arianne.voice",
        "com.android.systemui",
    )

    private val SENSITIVE_EXACT = setOf(
        "com.x8bit.bitwarden",
        "com.onepassword.android",
        "com.agilebits.onepassword",
        "com.dashlane",
        "com.lastpass.lpandroid",
        "proton.android.pass",
        "com.nordpass.android.app.password.manager",
        "com.authy.authy",
        "com.duosecurity.duomobile",
        "com.google.android.apps.authenticator2",
        "com.azure.authenticator",
        "com.paypal.android.p2pmobile",
        "com.revolut.revolut",
        "com.transferwise.android",
    )

    private val SENSITIVE_KEYWORDS = listOf(
        "bitwarden",
        "1password",
        "onepassword",
        "agilebits",
        "keepass",
        "dashlane",
        "lastpass",
        "protonpass",
        "nordpass",
        "enpass",
        "keepersecurity",
        "authenticator",
        "authy",
        "duosecurity",
        "duomobile",
        "bank",
        "wallet",
        "paypal",
        "revolut",
        "wise",
        "fineco",
        "intesa",
        "unicredit",
        "n26",
        "monzo",
        "postepay",
        "satispay",
        "illimity",
        "mediolanum",
        "venmo",
        "cashapp",
        "metamask",
        "coinbase",
        "binance",
    )

    private val CHAT_PACKAGES = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.thunderdog.challegram",
        "org.thoughtcrime.securesms",
        "com.slack",
        "com.microsoft.teams",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.facebook.orca",
        "com.instagram.android",
        "com.discord",
        "com.twitter.android",
        "com.viber.voip",
        "jp.naver.line.android",
    )

    private val FRIENDLY_NAMES = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Business",
        "org.telegram.messenger" to "Telegram",
        "org.telegram.messenger.web" to "Telegram",
        "org.thoughtcrime.securesms" to "Signal",
        "com.slack" to "Slack",
        "com.microsoft.teams" to "Microsoft Teams",
        "com.google.android.gm" to "Gmail",
        "com.microsoft.office.outlook" to "Outlook",
        "com.google.android.apps.messaging" to "Messages",
        "com.samsung.android.messaging" to "Messages",
        "com.facebook.orca" to "Messenger",
        "com.instagram.android" to "Instagram",
        "com.discord" to "Discord",
        "com.twitter.android" to "X",
        "com.linkedin.android" to "LinkedIn",
    )

    private val NOISE_EXACT = setOf(
        "type a message",
        "message",
        "messages",
        "scrivi un messaggio",
        "messaggio",
        "messaggi",
        "search",
        "cerca",
        "ask meta ai or search",
        "chiedi a meta ai o cerca",
        "write a reply",
        "write a message",
        "reply",
        "rispondi",
        "send",
        "invia",
        "attach",
        "allega",
        "emoji",
        "camera",
        "fotocamera",
        "voice message",
        "messaggio vocale",
        "online",
        "typing...",
        "typing…",
        "sta scrivendo...",
        "sta scrivendo…",
        "today",
        "oggi",
        "yesterday",
        "ieri",
        "unread",
        "non letti",
        "delivered",
        "consegnato",
        "read",
        "letto",
        "back",
        "indietro",
        "more options",
        "altre opzioni",
        "video call",
        "voice call",
        "videochiamata",
        "chiamata vocale",
        "call",
        "chiama",
    )

    private val TIMESTAMP_REGEX = Regex("""^\d{1,2}:\d{2}(\s?[ap]m)?$""", RegexOption.IGNORE_CASE)
    private val BADGE_NUMBER_REGEX = Regex("""^\d{1,3}\+?$""")
    private val PERCENT_REGEX = Regex("""^\d{1,3}%$""")
    private val HAS_WORD_CHAR_REGEX = Regex("""[\p{L}\p{N}]""")

    fun isOwnOrSystemPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return true
        return packageName.lowercase(Locale.ROOT) in OWN_PACKAGES
    }

    fun isSensitivePackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        val lower = packageName.lowercase(Locale.ROOT)
        if (lower in SENSITIVE_EXACT) return true
        return SENSITIVE_KEYWORDS.any { keyword -> lower.contains(keyword) }
    }

    fun isChatPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        return packageName.lowercase(Locale.ROOT) in CHAT_PACKAGES
    }

    fun friendlyAppName(packageName: String, resolvedLabel: String? = null): String {
        if (!resolvedLabel.isNullOrBlank()) return resolvedLabel.trim()
        val lower = packageName.lowercase(Locale.ROOT)
        FRIENDLY_NAMES[lower]?.let { return it }
        val tail = packageName.substringAfterLast('.').trim()
        return tail.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            .ifBlank { packageName }
    }

    fun isUiChromeNoise(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return true
        if (!HAS_WORD_CHAR_REGEX.containsMatchIn(trimmed)) return true
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower in NOISE_EXACT) return true
        if (lower.startsWith("last seen ") || lower.startsWith("ultimo accesso ")) return true
        if (TIMESTAMP_REGEX.matches(trimmed)) return true
        if (BADGE_NUMBER_REGEX.matches(trimmed)) return true
        if (PERCENT_REGEX.matches(trimmed)) return true
        return false
    }

    fun extract(
        packageName: String,
        appName: String,
        screenWidth: Int,
        screenHeight: Int,
        nodes: List<ScreenNode>,
        capturedAtMs: Long = 0L,
    ): ScreenCaptureResult {
        if (isSensitivePackage(packageName)) {
            return ScreenCaptureResult.Blocked(packageName)
        }

        val visible = nodes
            .asSequence()
            .take(MAX_NODES)
            .filter { !it.isPassword && it.isVisibleToUser && it.text.isNotBlank() }
            .toList()

        if (visible.isEmpty()) return ScreenCaptureResult.Empty

        val focusedDraft = visible
            .firstOrNull { it.isEditable && it.isFocused }
            ?.text
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !isUiChromeNoise(it) }

        val nonEditable = visible
            .filterNot { it.isEditable }
            .sortedWith(compareBy<ScreenNode>({ it.top }, { it.left }))

        val headerBandBottom = if (screenHeight > 0) (screenHeight * 0.14f).toInt() else 0
        var headerNode: ScreenNode? = null
        if (headerBandBottom > 0) {
            headerNode = nonEditable.firstOrNull { node ->
                val clean = normalizeWhitespace(node.text)
                node.top in 0 until headerBandBottom &&
                    !isButtonClass(node.className) &&
                    clean.length in 2..80 &&
                    !isUiChromeNoise(clean)
            }
        }
        val headerText = headerNode?.let { normalizeWhitespace(it.text) }

        val isChat = isChatPackage(packageName)
        val rawLines = mutableListOf<String>()
        val seenClean = LinkedHashSet<String>()

        for (node in nonEditable) {
            if (node === headerNode) continue
            val clean = normalizeWhitespace(node.text)
            if (clean.isEmpty() || isUiChromeNoise(clean)) continue
            if (headerText != null && clean.equals(headerText, ignoreCase = true) && node.top < headerBandBottom) {
                continue
            }
            if (rawLines.lastOrNull()?.endsWith(clean) == true) continue
            if (clean.length <= 24 && !seenClean.add(clean.lowercase(Locale.ROOT))) continue

            val labeled = if (isChat && screenWidth > 0) {
                classifyChatBubble(clean, node.left, node.right, screenWidth)
            } else {
                clean
            }
            rawLines += labeled
        }

        val recentLines = if (rawLines.size > MAX_LINES) {
            rawLines.takeLast(MAX_LINES)
        } else {
            rawLines
        }

        if (recentLines.isEmpty() && focusedDraft.isNullOrBlank()) {
            return ScreenCaptureResult.Empty
        }

        return ScreenCaptureResult.Captured(
            ScreenContext(
                packageName = packageName,
                appName = friendlyAppName(packageName, appName),
                header = headerText,
                lines = recentLines,
                currentDraft = focusedDraft,
                isChatApp = isChat,
                capturedAtMs = capturedAtMs,
            ),
        )
    }

    internal fun classifyChatBubble(text: String, left: Int, right: Int, screenWidth: Int): String {
        val rightAligned = left > screenWidth * 0.24f && right > screenWidth * 0.78f
        val leftAligned = left < screenWidth * 0.22f && right < screenWidth * 0.88f
        return when {
            rightAligned && !leftAligned -> "[Me] $text"
            leftAligned && !rightAligned -> "[Other] $text"
            else -> text
        }
    }

    private fun isButtonClass(className: String?): Boolean {
        if (className.isNullOrBlank()) return false
        val lower = className.lowercase(Locale.ROOT)
        return lower.endsWith("button") || lower.endsWith("imagebutton")
    }

    private fun normalizeWhitespace(text: String): String =
        text.replace(Regex("""\s+"""), " ").trim()
}

/**
 * Answer the model gives to [ScreenPromptBuilder.buildVoiceNoteTranslatePrompt] when a shared voice
 * message is already in the user's default language, so no translation needs to be shown.
 */
const val VOICE_NOTE_SAME_LANGUAGE_SENTINEL = "SAME_LANGUAGE"

/**
 * Builds the LLM prompts for Draft Reply and screen-aware Live Prompt, and cleans model output.
 */
object ScreenPromptBuilder {

    fun buildDraftReplyPrompt(
        screenContext: ScreenContext,
        customTerms: List<String> = emptyList(),
        toneHint: String? = null,
        extraSystemPrompt: String? = null,
    ): String = buildString {
        append(
            "You are Arianne, an intelligent writing assistant. " +
                "Draft a natural, ready-to-send reply as [Me] responding to the latest message(s) from [Other] " +
                "(or to the visible email, post, or screen content below).\n" +
                "Rules:\n" +
                "- Match the exact language and conversational tone of the visible conversation.\n" +
                "- Keep the reply concise, helpful, and natural.\n" +
                "- Output ONLY the reply text to insert: no preamble (such as \"Here's a reply:\"), " +
                "no surrounding quotation marks, no [Me] prefix, and no meta-commentary.",
        )
        if (!screenContext.currentDraft.isNullOrBlank()) {
            append(
                "\n- The user already started typing an unsent draft in the input field; " +
                    "refine or complete it naturally into a clean, ready-to-send reply.",
            )
        }
        if (!toneHint.isNullOrBlank()) {
            append("\n- Tone preference: ").append(toneHint.trim())
        }
        val cleanTerms = customTerms.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanTerms.isNotEmpty()) {
            append("\n- Use these exact spellings when relevant: ").append(cleanTerms.joinToString(", "))
        }
        if (!extraSystemPrompt.isNullOrBlank()) {
            append("\n\n").append(extraSystemPrompt.trim())
        }
        append("\n\n<screen_context>\n")
        append(screenContext.formatForPrompt())
        append("\n</screen_context>")
    }

    fun buildScreenAwareLivePrompt(
        spokenInstruction: String,
        screenContext: ScreenContext,
        selection: String? = null,
        systemPrompt: String? = null,
        customTerms: List<String> = emptyList(),
        toneHint: String? = null,
    ): String = buildString {
        append(
            "You are Arianne, a voice assistant. The user just spoke the instruction below while looking " +
                "at the screen content in <screen_context>. Fulfill the user's instruction using the screen " +
                "context (and <selected_text> if provided).\n" +
                "Rules:\n" +
                "- Output ONLY the final text to insert into the app.\n" +
                "- Use the language appropriate for the conversation/content (unless the user asked for another language).\n" +
                "- Do not add any preamble, explanation, surrounding quotation marks, or [Me] labels.",
        )
        if (!toneHint.isNullOrBlank()) {
            append("\n- Tone preference: ").append(toneHint.trim())
        }
        val cleanTerms = customTerms.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanTerms.isNotEmpty()) {
            append("\n- Use these exact spellings when relevant: ").append(cleanTerms.joinToString(", "))
        }
        if (!systemPrompt.isNullOrBlank()) {
            append("\n\n").append(systemPrompt.trim())
        }
        append("\n\nUser's spoken instruction:\n").append(spokenInstruction.trim())
        if (!selection.isNullOrBlank()) {
            append("\n\n<selected_text>\n").append(selection.trim()).append("\n</selected_text>")
        }
        append("\n\n<screen_context>\n")
        append(screenContext.formatForPrompt())
        append("\n</screen_context>")
    }

    /**
     * Builds the prompt that drafts a reply to a voice message the user shared to Arianne.
     *
     * [transcript] is the full transcription of the received voice note. With no [instruction] the
     * model writes a direct, natural reply; with one (typed or dictated by the user, e.g. "tell him
     * Thursday at 6pm works") the reply follows that instruction while staying grounded in the voice
     * message. [currentDraft] lets a rewrite keep what is already in the reply box when useful.
     */
    fun buildVoiceNoteReplyPrompt(
        transcript: String,
        instruction: String? = null,
        toneHint: String? = null,
        customTerms: List<String> = emptyList(),
        currentDraft: String? = null,
    ): String = buildString {
        append("You are Arianne, an intelligent writing assistant. Someone sent the user a voice message, ")
        append("transcribed in <voice_message> below. Write the reply the user should send back to the ")
        append("person who recorded that voice message.\n")
        append("Rules:\n")
        append("- Reply in the same language as the voice message (unless the user's instruction asks for another language).\n")
        append("- Match the conversational tone of the voice message and keep the reply concise, natural and ready to send.\n")
        append("- Answer what the voice message actually says: its questions, requests or proposals.\n")
        append("- Output ONLY the reply text: no preamble (such as "); append(0x22.toChar()); append("Here's a reply:"); append(0x22.toChar())
        append("), no surrounding quotation marks, no [Me] prefix, and no meta-commentary.")
        if (!instruction.isNullOrBlank()) {
            append("\n- Follow the user's instruction below about what to say or how to say it; ")
            append("it takes priority over a generic reply.")
        }
        if (!toneHint.isNullOrBlank()) {
            append("\n- Tone preference: ").append(toneHint.trim())
        }
        val cleanTerms = customTerms.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanTerms.isNotEmpty()) {
            append("\n- Use these exact spellings when relevant: ").append(cleanTerms.joinToString(", "))
        }
        append("\n\n<voice_message>\n").append(transcript.trim()).append("\n</voice_message>")
        if (!currentDraft.isNullOrBlank()) {
            append("\n\n<current_reply_draft>\n").append(currentDraft.trim()).append("\n</current_reply_draft>")
        }
        if (!instruction.isNullOrBlank()) {
            append("\n\nUser's instruction:\n").append(instruction.trim())
        }
    }

    /**
     * Builds the prompt that applies a saved rewrite prompt (Make Formal, Make Shorter, Translate…)
     * to the reply draft the user is about to send, keeping it a reply rather than answering it.
     */
    fun buildVoiceNoteReplyRewritePrompt(
        replyDraft: String,
        promptInstruction: String,
        transcript: String? = null,
    ): String = buildString {
        append("You are Arianne, an intelligent writing assistant. The text in <reply_draft> is a reply the ")
        append("user is about to send")
        if (!transcript.isNullOrBlank()) append(" in response to the voice message in <voice_message>")
        append(". Apply this instruction to the reply draft: "); append(0x22.toChar())
        append(promptInstruction.trim()); append(0x22.toChar()); append("\n")
        append("Rules:\n")
        append("- Keep it a reply written by the user; do not answer the draft or add new facts.\n")
        append("- Unless the instruction asks for another language, keep the draft's language.\n")
        append("- Output ONLY the rewritten reply: no preamble, no surrounding quotation marks, no meta-commentary.")
        if (!transcript.isNullOrBlank()) {
            append("\n\n<voice_message>\n").append(transcript.trim()).append("\n</voice_message>")
        }
        append("\n\n<reply_draft>\n").append(replyDraft.trim()).append("\n</reply_draft>")
    }

    /**
     * Builds the prompt that translates a shared voice message into the user's default language,
     * but only when the voice message is in another language. When it is already in
     * [targetLanguageName] the model answers with [VOICE_NOTE_SAME_LANGUAGE_SENTINEL], which
     * [parseVoiceNoteTranslationOutput] turns into null so no translation is shown.
     *
     * [targetLanguageName] is the English name of the target language (e.g. "Italian").
     */
    fun buildVoiceNoteTranslatePrompt(transcript: String, targetLanguageName: String): String = buildString {
        val target = targetLanguageName.trim().ifBlank { "English" }
        append("You are Arianne, a precise translator. Determine the primary language of the voice message in ")
        append("<voice_message> below.\n")
        append("Rules:\n")
        append("- If the voice message is already in ").append(target)
        append(" (even if it contains occasional borrowed words or proper nouns), output literally ")
        append(VOICE_NOTE_SAME_LANGUAGE_SENTINEL).append(" and nothing else.\n")
        append("- Otherwise, translate <voice_message> naturally and faithfully into ").append(target)
        append(", keeping its meaning, tone and names.\n")
        append("- Output ONLY the translated text: no preamble, no labels, and no surrounding quotes.")
        append("\n\n<voice_message>\n").append(transcript.trim()).append("\n</voice_message>")
    }

    /**
     * Cleans the model's answer to [buildVoiceNoteTranslatePrompt]. Returns null when the answer is
     * blank or the same-language sentinel (case-insensitive, ignoring surrounding punctuation such as
     * in "SAME_LANGUAGE."), otherwise the clean translated text.
     */
    fun parseVoiceNoteTranslationOutput(raw: String): String? {
        val clean = cleanReplyOutput(raw).trim()
        if (clean.isBlank()) return null
        val core = clean.trim { !it.isLetterOrDigit() && it != '_' }
        if (core.equals(VOICE_NOTE_SAME_LANGUAGE_SENTINEL, ignoreCase = true)) return null
        return clean
    }

    /** Strips accidental surrounding quotes or a leading [Me] tag from a generated reply. */
    fun cleanReplyOutput(raw: String): String {
        fun stripQuotes(s: String): String {
            if (s.length >= 2) {
                val first = s.first()
                val last = s.last()
                if ((first == '"' && last == '"') || (first == '“' && last == '”')) {
                    return s.substring(1, s.length - 1).trim()
                }
            }
            return s
        }
        var text = stripQuotes(raw.trim())
        if (text.startsWith("[Me]", ignoreCase = true)) {
            text = text.substring(4).trimStart(':', ' ', '-')
        }
        return stripQuotes(text)
    }
}
