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

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test

class ScreenContextTest {

    @Test
    fun sensitivePackagesAreBlockedAndNormalAppsAllowed() {
        assertTrue(ScreenContextClassifier.isSensitivePackage("com.x8bit.bitwarden"))
        assertTrue(ScreenContextClassifier.isSensitivePackage("com.onepassword.android"))
        assertTrue(ScreenContextClassifier.isSensitivePackage("com.agilebits.onepassword"))
        assertTrue(ScreenContextClassifier.isSensitivePackage("keepass2android.keepass2android"))
        assertTrue(ScreenContextClassifier.isSensitivePackage("com.google.android.apps.authenticator2"))
        assertTrue(ScreenContextClassifier.isSensitivePackage("com.revolut.revolut"))
        assertTrue(ScreenContextClassifier.isSensitivePackage("it.fineco.mobile"))
        assertTrue(ScreenContextClassifier.isSensitivePackage("com.intesa.sanpaolo.mobile"))
        assertTrue(ScreenContextClassifier.isSensitivePackage("com.unicredit.mobile"))
        assertTrue(ScreenContextClassifier.isSensitivePackage("de.number26.n26"))
        assertTrue(ScreenContextClassifier.isSensitivePackage("com.paypal.android.p2pmobile"))
        assertTrue(ScreenContextClassifier.isSensitivePackage("com.mybank.app"))

        assertFalse(ScreenContextClassifier.isSensitivePackage("com.whatsapp"))
        assertFalse(ScreenContextClassifier.isSensitivePackage("com.google.android.gm"))
        assertFalse(ScreenContextClassifier.isSensitivePackage("com.Slack"))
        assertFalse(ScreenContextClassifier.isSensitivePackage("org.telegram.messenger"))
    }

    @Test
    fun blockedPackageReturnsBlockedResultWithoutLeakingText() {
        val nodes = listOf(
            ScreenNode("MySecretPassword123", left = 40, top = 300, right = 700, bottom = 360),
        )
        val result = ScreenContextClassifier.extract(
            packageName = "com.x8bit.bitwarden",
            appName = "Bitwarden",
            screenWidth = 1080,
            screenHeight = 2400,
            nodes = nodes,
        )
        assertTrue(result is ScreenCaptureResult.Blocked)
        assertEquals("com.x8bit.bitwarden", (result as ScreenCaptureResult.Blocked).packageName)
    }

    @Test
    fun whatsappMessagesAreClassifiedIntoHeaderOtherMeAndDraftWithNoiseFiltered() {
        val w = 1080
        val h = 2400
        val nodes = listOf(
            ScreenNode("Back", left = 10, top = 80, right = 90, bottom = 140, className = "android.widget.ImageButton"),
            ScreenNode("Marco Rossi", left = 140, top = 90, right = 540, bottom = 150),
            ScreenNode("online", left = 140, top = 155, right = 300, bottom = 190),
            ScreenNode("Today", left = 460, top = 260, right = 620, bottom = 300),
            ScreenNode("Ciao! Ci vediamo giovedì alle 18?", left = 48, top = 400, right = 780, bottom = 480),
            ScreenNode("17:42", left = 690, top = 485, right = 770, bottom = 515),
            ScreenNode("Sì certo, ti confermo dopo cena", left = 320, top = 560, right = 1030, bottom = 640),
            ScreenNode("17:44", left = 930, top = 645, right = 1010, bottom = 675),
            ScreenNode("Perfetto, preferisci di persona o su Zoom?", left = 48, top = 720, right = 820, bottom = 800),
            ScreenNode("secret-pin", left = 48, top = 820, right = 500, bottom = 860, isPassword = true),
            ScreenNode("hidden-text", left = 48, top = 870, right = 500, bottom = 910, isVisibleToUser = false),
            ScreenNode("Scrivi un messaggio", left = 100, top = 2200, right = 800, bottom = 2300, isEditable = true, isFocused = true),
        )

        val result = ScreenContextClassifier.extract(
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            screenWidth = w,
            screenHeight = h,
            nodes = nodes,
        )
        assertTrue(result is ScreenCaptureResult.Captured)
        val ctx = (result as ScreenCaptureResult.Captured).context
        assertEquals("WhatsApp", ctx.appName)
        assertEquals("Marco Rossi", ctx.header)
        assertTrue(ctx.isChatApp)
        assertNull(ctx.currentDraft) // "Scrivi un messaggio" is filtered as hint noise
        assertEquals(
            listOf(
                "[Other] Ciao! Ci vediamo giovedì alle 18?",
                "[Me] Sì certo, ti confermo dopo cena",
                "[Other] Perfetto, preferisci di persona o su Zoom?",
            ),
            ctx.lines,
        )
        val formatted = ctx.formatForPrompt()
        assertTrue(formatted.contains("App: WhatsApp"))
        assertTrue(formatted.contains("Header: Marco Rossi"))
        assertTrue(formatted.contains("[Other] Perfetto, preferisci di persona o su Zoom?"))
        assertFalse(formatted.contains("secret-pin"))
        assertFalse(formatted.contains("hidden-text"))
    }

    @Test
    fun focusedEditableDraftIsSeparatedFromMessages() {
        val nodes = listOf(
            ScreenNode("Hey, are you free tomorrow?", left = 40, top = 400, right = 700, bottom = 480),
            ScreenNode("Yeah I can do 3pm", left = 120, top = 2100, right = 820, bottom = 2200, isEditable = true, isFocused = true),
        )
        val result = ScreenContextClassifier.extract(
            packageName = "org.telegram.messenger",
            appName = "Telegram",
            screenWidth = 1080,
            screenHeight = 2400,
            nodes = nodes,
        ) as ScreenCaptureResult.Captured

        assertEquals("Yeah I can do 3pm", result.context.currentDraft)
        assertEquals(listOf("[Other] Hey, are you free tomorrow?"), result.context.lines)
        assertTrue(result.context.formatForPrompt().contains("Current unsent draft in input field: Yeah I can do 3pm"))
    }

    @Test
    fun truncationKeepsMostRecentLinesWithinCap() {
        val nodes = (1..35).map { idx ->
            ScreenNode(
                text = "Message number $idx with enough text to test line and character capping properly.",
                left = 40,
                top = 300 + idx * 50,
                right = 760,
                bottom = 340 + idx * 50,
            )
        }
        val result = ScreenContextClassifier.extract(
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            screenWidth = 1080,
            screenHeight = 2400,
            nodes = nodes,
        ) as ScreenCaptureResult.Captured

        assertEquals(ScreenContextClassifier.MAX_LINES, result.context.lines.size)
        assertTrue(result.context.lines.first().contains("Message number 16"))
        assertTrue(result.context.lines.last().contains("Message number 35"))

        val capped = result.context.formatForPrompt(maxChars = 400)
        assertTrue(capped.length <= 420)
        assertTrue(capped.contains("Message number 35"))
    }

    @Test
    fun draftReplyAndLivePromptBuildersIncludeContextToneAndTerms() {
        val ctx = ScreenContext(
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            header = "Elena",
            lines = listOf("[Other] Can we move the call to Thursday at 6?"),
            currentDraft = "Works for me",
            isChatApp = true,
        )

        val draftPrompt = ScreenPromptBuilder.buildDraftReplyPrompt(
            screenContext = ctx,
            customTerms = listOf("BNESIM", "Arianne"),
            toneHint = "Keep it warm and casual.",
        )
        assertTrue(draftPrompt.contains("<screen_context>"))
        assertTrue(draftPrompt.contains("Header: Elena"))
        assertTrue(draftPrompt.contains("BNESIM, Arianne"))
        assertTrue(draftPrompt.contains("Keep it warm and casual."))
        assertTrue(draftPrompt.contains("refine or complete it"))

        val livePrompt = ScreenPromptBuilder.buildScreenAwareLivePrompt(
            spokenInstruction = "tell her Thursday at 6pm works but I prefer Zoom",
            screenContext = ctx,
            selection = null,
            customTerms = listOf("Zoom"),
            toneHint = "Friendly",
        )
        assertTrue(livePrompt.contains("tell her Thursday at 6pm works but I prefer Zoom"))
        assertTrue(livePrompt.contains("<screen_context>"))
        assertTrue(livePrompt.contains("[Other] Can we move the call to Thursday at 6?"))
        assertTrue(livePrompt.contains("Zoom"))

        assertEquals("Thursday at 6 works, let's do Zoom!", ScreenPromptBuilder.cleanReplyOutput("\"[Me] Thursday at 6 works, let's do Zoom!\""))
        assertEquals("Sure, see you then!", ScreenPromptBuilder.cleanReplyOutput("[Me]: Sure, see you then!"))
    }

    @Test
    fun voiceNoteDirectReplyPromptMatchesLanguageAndAsksForCleanOutput() {
        val transcript = "Ciao Luca, ti va di vederci giovedì sera per una pizza? Fammi sapere."
        val prompt = ScreenPromptBuilder.buildVoiceNoteReplyPrompt(transcript)
        assertTrue(prompt.contains("<voice_message>\n" + transcript + "\n</voice_message>"))
        assertTrue(prompt.contains("same language as the voice message"))
        assertTrue(prompt.contains("ready to send"))
        assertTrue(prompt.contains("no preamble"))
        assertTrue(prompt.contains("no surrounding quotation marks"))
        assertFalse(prompt.contains("User's instruction:"))
        assertFalse(prompt.contains("<current_reply_draft>"))
    }

    @Test
    fun voiceNoteInstructionGuidedReplyPromptCarriesInstructionToneAndTerms() {
        val prompt = ScreenPromptBuilder.buildVoiceNoteReplyPrompt(
            transcript = "Hey, are you free Thursday? We should talk about the launch.",
            instruction = "tell him Thursday at 6pm works",
            toneHint = "Friendly",
            customTerms = listOf("Arianne", "BNESIM"),
        )
        assertTrue(prompt.contains("User's instruction:\ntell him Thursday at 6pm works"))
        assertTrue(prompt.contains("Hey, are you free Thursday?"))
        assertTrue(prompt.contains("Tone preference: Friendly"))
        assertTrue(prompt.contains("Arianne, BNESIM"))
        assertTrue(prompt.contains("Follow the user's instruction"))
    }

    @Test
    fun voiceNoteReplyRewritePromptKeepsDraftAndInstruction() {
        val prompt = ScreenPromptBuilder.buildVoiceNoteReplyRewritePrompt(
            replyDraft = "Sure, Thursday works!",
            promptInstruction = "Make it more formal",
            transcript = "Are you free Thursday?",
        )
        assertTrue(prompt.contains("<reply_draft>\nSure, Thursday works!\n</reply_draft>"))
        assertTrue(prompt.contains("Make it more formal"))
        assertTrue(prompt.contains("<voice_message>\nAre you free Thursday?\n</voice_message>"))
        assertTrue(prompt.contains("Keep it a reply"))
    }

    @Test
    fun voiceNoteReplyOutputIsCleaned() {
        assertEquals("Giovedì sera va benissimo!", ScreenPromptBuilder.cleanReplyOutput("\"Giovedì sera va benissimo!\""))
        assertEquals("Thursday at 6 works.", ScreenPromptBuilder.cleanReplyOutput("[Me]: Thursday at 6 works."))
        assertEquals("Perfetto, a giovedì!", ScreenPromptBuilder.cleanReplyOutput("“Perfetto, a giovedì!”"))
    }

    @Test
    fun voiceNoteTranslatePromptAsksForSentinelOrCleanTranslation() {
        val transcript = "Hey Luca, can we move the call to Thursday at 6?"
        val prompt = ScreenPromptBuilder.buildVoiceNoteTranslatePrompt(transcript, "Italian")
        assertTrue(prompt.contains("<voice_message>\n" + transcript + "\n</voice_message>"))
        assertTrue(prompt.contains("Determine the primary language"))
        assertTrue(prompt.contains("already in Italian"))
        assertTrue(prompt.contains("borrowed words or proper nouns"))
        assertTrue(prompt.contains(VOICE_NOTE_SAME_LANGUAGE_SENTINEL))
        assertTrue(prompt.contains("translate <voice_message> naturally and faithfully into Italian"))
        assertTrue(prompt.contains("no preamble, no labels, and no surrounding quotes"))
    }

    @Test
    fun voiceNoteTranslationOutputTreatsSameLanguageAsNoTranslation() {
        assertNull(ScreenPromptBuilder.parseVoiceNoteTranslationOutput("SAME_LANGUAGE"))
        assertNull(ScreenPromptBuilder.parseVoiceNoteTranslationOutput("SAME_LANGUAGE."))
        assertNull(ScreenPromptBuilder.parseVoiceNoteTranslationOutput("  same_language!\n"))
        assertNull(ScreenPromptBuilder.parseVoiceNoteTranslationOutput("\"SAME_LANGUAGE\""))
        assertNull(ScreenPromptBuilder.parseVoiceNoteTranslationOutput("`SAME_LANGUAGE`"))
        assertNull(ScreenPromptBuilder.parseVoiceNoteTranslationOutput(""))
        assertNull(ScreenPromptBuilder.parseVoiceNoteTranslationOutput("   \n "))
    }

    @Test
    fun voiceNoteTranslationOutputReturnsCleanTranslation() {
        assertEquals(
            "Ciao Luca, possiamo spostare la chiamata a giovedì alle 18?",
            ScreenPromptBuilder.parseVoiceNoteTranslationOutput("\"Ciao Luca, possiamo spostare la chiamata a giovedì alle 18?\""),
        )
        assertEquals(
            "Ciao Luca, possiamo spostare la chiamata a giovedì alle 18?",
            ScreenPromptBuilder.parseVoiceNoteTranslationOutput("“Ciao Luca, possiamo spostare la chiamata a giovedì alle 18?”"),
        )
        assertEquals("See you tomorrow.", ScreenPromptBuilder.parseVoiceNoteTranslationOutput("  See you tomorrow.  "))
    }
}
