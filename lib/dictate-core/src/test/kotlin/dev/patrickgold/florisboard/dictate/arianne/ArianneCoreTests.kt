package dev.patrickgold.florisboard.dictate.arianne

import dev.patrickgold.florisboard.dictate.dictionary.AutoCorrect
import dev.patrickgold.florisboard.dictate.pill.PillRewriteAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AriannePillThemeTest {
    @Test
    fun registryContainsAllElevenThemesWithValentinoCrimsonDefault() {
        assertEquals(11, AriannePillTheme.entries.size)
        assertEquals(AriannePillTheme.VALENTINO_CRIMSON, AriannePillTheme.DEFAULT)
        assertEquals(AriannePillTheme.VALENTINO_CRIMSON, AriannePillTheme.byId(null))
        assertEquals(AriannePillTheme.VALENTINO_CRIMSON, AriannePillTheme.byId("unknown"))
        assertEquals(AriannePillTheme.OLIVETTI_72, AriannePillTheme.byId("olivetti_72"))
        assertTrue(AriannePillTheme.OLIVETTI_72.isRetroKeycap)
        assertEquals(11, AriannePillTheme.entries.map { it.id }.toSet().size)
    }
}

class DictationHistoryTest {
    @Test
    fun appendCapsAtThirtyAndRoundTripsCleanly() {
        var list = emptyList<ArianneHistoryItem>()
        for (i in 1..35) {
            list = ArianneHistoryLogic.append(
                list,
                ArianneHistoryItem("id-$i", i * 1000L, "com.whatsapp", "raw $i", "final $i"),
            )
        }
        assertEquals(30, list.size)
        assertEquals("id-35", list.first().id)
        assertEquals("id-6", list.last().id)

        val updated = ArianneHistoryLogic.updateFinalText(list, "id-35", "rewritten 35")
        assertEquals("rewritten 35", updated.first().finalText)

        val decoded = ArianneHistoryLogic.decode(ArianneHistoryLogic.encode(updated))
        assertEquals(updated, decoded)

        val removed = ArianneHistoryLogic.remove(decoded, "id-35")
        assertEquals(29, removed.size)
        assertEquals("id-34", removed.first().id)
    }
}

class AppToneRulesTest {
    @Test
    fun resolvesBuiltInAndUserOverridesAndFeedsAutoCorrect() {
        assertEquals(AppTone.FORMAL, AppToneRules.resolveTone("com.google.android.gm", enabled = true))
        assertEquals(AppTone.FORMAL, AppToneRules.resolveTone("com.Slack", enabled = true))
        assertEquals(AppTone.CASUAL, AppToneRules.resolveTone("com.whatsapp", enabled = true))
        assertEquals(AppTone.NEUTRAL, AppToneRules.resolveTone("com.example.notes", enabled = true))
        assertEquals(AppTone.NEUTRAL, AppToneRules.resolveTone("com.google.android.gm", enabled = false))

        val userRules = AppToneRules.parseUserRules("com.whatsapp=FORMAL\ncom.example.notes=CASUAL")
        assertEquals(AppTone.FORMAL, AppToneRules.resolveTone("com.whatsapp", enabled = true, userRules = userRules))
        assertEquals(AppTone.CASUAL, AppToneRules.resolveTone("com.example.notes", enabled = true, userRules = userRules))
        assertEquals(userRules, AppToneRules.parseUserRules(AppToneRules.serializeUserRules(userRules)))

        val hint = AppToneRules.promptHint(AppTone.FORMAL)
        assertTrue(hint.contains("professional"))
        assertTrue(AutoCorrect.instruction(listOf("BNESIM"), hint).contains("professional"))
        assertEquals("", AppToneRules.promptHint(AppTone.NEUTRAL))
    }
}

class PillQuickActionsTest {
    @Test
    fun builtInTogglesAndUpToTwoCustomActions() {
        val defaultItems = PillQuickActions.activeActions(PillQuickActionsConfig())
        assertEquals(3, defaultItems.size)
        assertEquals(PillRewriteAction.FIX_GRAMMAR, defaultItems[0].builtIn)
        assertEquals(PillRewriteAction.IMPROVE_WRITING, defaultItems[1].builtIn)
        assertEquals(PillRewriteAction.MAKE_FORMAL, defaultItems[2].builtIn)

        val custom = listOf(
            PillQuickActions.PRESETS[0],
            PillQuickActions.PRESETS[1],
            CustomPillAction("extra", "Extra", "Do extra", enabled = true),
        )
        val encoded = PillQuickActions.encodeCustomActions(custom)
        val decoded = PillQuickActions.decodeCustomActions(encoded)
        assertEquals(2, decoded.size)

        val cfg = PillQuickActionsConfig(
            fixGrammarEnabled = true,
            improveWritingEnabled = false,
            makeFormalEnabled = true,
            customActions = decoded,
        )
        val active = PillQuickActions.activeActions(cfg)
        assertEquals(4, active.size)
        assertFalse(active.any { it.builtIn == PillRewriteAction.IMPROVE_WRITING })
        assertTrue(PillQuickActions.instructionFor(active.last(), listOf("BNESIM")).contains("BNESIM"))
    }
}

class VoiceSnippetsTest {
    @Test
    fun caseInsensitiveWholePhraseExpansion() {
        val snippets = VoiceSnippets.parse(VoiceSnippets.DEFAULT_RAW + "\nmy signature -> Best, Luca")
        assertEquals(2, snippets.size)
        assertEquals(
            "Guarda https://www.matseiruka.com/ per la musica.",
            VoiceSnippets.apply("Guarda Il Mio Sito per la musica.", snippets),
        )
        assertEquals(
            "Visita https://www.matseiruka.com/.",
            VoiceSnippets.apply("Visita il mio sito.", snippets),
        )
        // Must not match inside a larger word
        val shortSnip = listOf(VoiceSnippet("sito", "URL"))
        assertEquals("deposito", VoiceSnippets.apply("deposito", shortSnip))
        assertEquals(snippets, VoiceSnippets.parse(VoiceSnippets.serialize(snippets)))
    }
}

class DictionaryBackupTest {
    @Test
    fun exportsAndImportsPlainTextAndJson() {
        val exported = DictionaryBackup.exportText(
            words = listOf("BNESIM", "Omnisage", "bnesim"),
            rules = listOf("bnesin" to "BNESIM"),
        )
        val imported = DictionaryBackup.importContent(exported)
        assertEquals(listOf("BNESIM", "Omnisage"), imported.words)
        assertEquals(listOf("bnesin" to "BNESIM"), imported.rules)

        val json = """{"words": ["Scovai", "Matsei Ruka"], "rules": ["scova -> Scovai"]}"""
        val fromJson = DictionaryBackup.importContent(json)
        assertEquals(listOf("Scovai", "Matsei Ruka"), fromJson.words)
        assertEquals(listOf("scova" to "Scovai"), fromJson.rules)

        val mergedWords = DictionaryBackup.mergeWords(imported.words, fromJson.words)
        assertEquals(listOf("BNESIM", "Omnisage", "Scovai", "Matsei Ruka"), mergedWords)
    }
}
