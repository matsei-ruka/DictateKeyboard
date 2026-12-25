package dev.patrickgold.florisboard.dictate.arianne

import dev.patrickgold.florisboard.dictate.dictionary.CustomDictionary
import dev.patrickgold.florisboard.dictate.pill.PillRewriteAction

data class CustomPillAction(
    val id: String,
    val label: String,
    val prompt: String,
    val enabled: Boolean = true,
)

data class PillQuickActionItem(
    val id: String,
    val label: String,
    val builtIn: PillRewriteAction? = null,
    val customPrompt: String? = null,
)

data class PillQuickActionsConfig(
    val fixGrammarEnabled: Boolean = true,
    val improveWritingEnabled: Boolean = true,
    val makeFormalEnabled: Boolean = true,
    val customActions: List<CustomPillAction> = emptyList(),
)

object PillQuickActions {
    const val MAX_CUSTOM_ACTIONS = 2
    private const val FIELD_SEP = ""
    private const val RECORD_SEP = ""

    val PRESETS: List<CustomPillAction> = listOf(
        CustomPillAction(
            id = "preset_translate_en",
            label = "Translate EN",
            prompt = "Translate the following text into natural, idiomatic English. Return only the translated text.",
            enabled = true,
        ),
        CustomPillAction(
            id = "preset_bullets",
            label = "Bullets",
            prompt = "Rewrite the following text as a concise bulleted list keeping the original language and key facts. Return only the bullet list.",
            enabled = true,
        ),
    )

    fun activeActions(
        config: PillQuickActionsConfig,
        builtInLabels: Map<PillRewriteAction, String> = mapOf(
            PillRewriteAction.FIX_GRAMMAR to "Fix",
            PillRewriteAction.IMPROVE_WRITING to "Improve",
            PillRewriteAction.MAKE_FORMAL to "Formal",
        ),
    ): List<PillQuickActionItem> {
        val list = mutableListOf<PillQuickActionItem>()
        if (config.fixGrammarEnabled) {
            list += PillQuickActionItem(
                id = PillRewriteAction.FIX_GRAMMAR.name,
                label = builtInLabels[PillRewriteAction.FIX_GRAMMAR] ?: "Fix",
                builtIn = PillRewriteAction.FIX_GRAMMAR,
            )
        }
        if (config.improveWritingEnabled) {
            list += PillQuickActionItem(
                id = PillRewriteAction.IMPROVE_WRITING.name,
                label = builtInLabels[PillRewriteAction.IMPROVE_WRITING] ?: "Improve",
                builtIn = PillRewriteAction.IMPROVE_WRITING,
            )
        }
        if (config.makeFormalEnabled) {
            list += PillQuickActionItem(
                id = PillRewriteAction.MAKE_FORMAL.name,
                label = builtInLabels[PillRewriteAction.MAKE_FORMAL] ?: "Formal",
                builtIn = PillRewriteAction.MAKE_FORMAL,
            )
        }
        config.customActions
            .filter { it.enabled && it.label.isNotBlank() && it.prompt.isNotBlank() }
            .take(MAX_CUSTOM_ACTIONS)
            .forEach { custom ->
                list += PillQuickActionItem(
                    id = custom.id,
                    label = custom.label.trim(),
                    builtIn = null,
                    customPrompt = custom.prompt.trim(),
                )
            }
        return list
    }

    fun instructionFor(item: PillQuickActionItem, dictionaryTerms: List<String>): String {
        val base = item.builtIn?.instruction
            ?: item.customPrompt?.trim().orEmpty()
        return CustomDictionary.withHint(base, dictionaryTerms)
    }

    fun encodeCustomActions(actions: List<CustomPillAction>): String =
        actions.take(MAX_CUSTOM_ACTIONS).joinToString(RECORD_SEP) { a ->
            listOf(
                clean(a.id),
                clean(a.label),
                clean(a.prompt),
                if (a.enabled) "1" else "0",
            ).joinToString(FIELD_SEP)
        }

    fun decodeCustomActions(raw: String): List<CustomPillAction> {
        if (raw.isBlank()) return emptyList()
        return raw.split(RECORD_SEP).mapNotNull { rec ->
            val parts = rec.split(FIELD_SEP)
            if (parts.size < 4) return@mapNotNull null
            val id = parts[0].trim()
            val label = parts[1].trim()
            val prompt = parts[2].trim()
            val enabled = parts[3].trim() != "0"
            if (id.isEmpty() || label.isEmpty() || prompt.isEmpty()) return@mapNotNull null
            CustomPillAction(id, label, prompt, enabled)
        }.take(MAX_CUSTOM_ACTIONS)
    }

    private fun clean(s: String): String =
        s.replace(FIELD_SEP, " ").replace(RECORD_SEP, " ").trim()
}
