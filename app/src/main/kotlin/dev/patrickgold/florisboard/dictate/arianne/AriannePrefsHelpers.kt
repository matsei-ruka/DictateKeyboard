package dev.patrickgold.florisboard.dictate.arianne

import android.content.Context
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceModel
import dev.patrickgold.florisboard.dictate.pill.PillRewriteAction

object AriannePrefs {
    fun currentTheme(prefs: FlorisPreferenceModel): AriannePillTheme =
        AriannePillTheme.byId(prefs.dictate.ariannePillTheme.get())

    fun loadHistory(prefs: FlorisPreferenceModel): List<ArianneHistoryItem> =
        ArianneHistoryLogic.decode(prefs.dictate.arianneHistoryEncoded.get())

    suspend fun saveHistory(prefs: FlorisPreferenceModel, items: List<ArianneHistoryItem>) {
        prefs.dictate.arianneHistoryEncoded.set(ArianneHistoryLogic.encode(items))
    }

    suspend fun appendHistory(prefs: FlorisPreferenceModel, item: ArianneHistoryItem) {
        val next = ArianneHistoryLogic.append(loadHistory(prefs), item)
        saveHistory(prefs, next)
    }

    fun loadAppToneRules(prefs: FlorisPreferenceModel): Map<String, AppTone> =
        AppToneRules.parseUserRules(prefs.dictate.arianneAppToneRules.get())

    suspend fun saveAppToneRules(prefs: FlorisPreferenceModel, rules: Map<String, AppTone>) {
        prefs.dictate.arianneAppToneRules.set(AppToneRules.serializeUserRules(rules))
    }

    fun loadPillActionsConfig(prefs: FlorisPreferenceModel): PillQuickActionsConfig =
        PillQuickActionsConfig(
            fixGrammarEnabled = prefs.dictate.ariannePillFixEnabled.get(),
            improveWritingEnabled = prefs.dictate.ariannePillImproveEnabled.get(),
            makeFormalEnabled = prefs.dictate.ariannePillFormalEnabled.get(),
            customActions = PillQuickActions.decodeCustomActions(prefs.dictate.ariannePillCustomActions.get()),
        )

    fun activePillActions(context: Context, prefs: FlorisPreferenceModel): List<PillQuickActionItem> {
        val labels = mapOf(
            PillRewriteAction.FIX_GRAMMAR to context.getString(R.string.dictate__pill_fix_grammar),
            PillRewriteAction.IMPROVE_WRITING to context.getString(R.string.dictate__pill_improve_writing),
            PillRewriteAction.MAKE_FORMAL to context.getString(R.string.dictate__pill_make_formal),
        )
        return PillQuickActions.activeActions(loadPillActionsConfig(prefs), labels)
    }

    fun loadVoiceSnippets(prefs: FlorisPreferenceModel): List<VoiceSnippet> =
        VoiceSnippets.parse(prefs.dictate.arianneVoiceSnippets.get())

    suspend fun saveVoiceSnippets(prefs: FlorisPreferenceModel, snippets: List<VoiceSnippet>) {
        prefs.dictate.arianneVoiceSnippets.set(VoiceSnippets.serialize(snippets))
    }
}
