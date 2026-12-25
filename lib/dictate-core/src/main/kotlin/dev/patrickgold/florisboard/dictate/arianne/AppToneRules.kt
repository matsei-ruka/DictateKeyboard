package dev.patrickgold.florisboard.dictate.arianne

enum class AppTone {
    FORMAL,
    CASUAL,
    NEUTRAL,
}

object AppToneRules {
    val DEFAULT_RULES: Map<String, AppTone> = linkedMapOf(
        "com.google.android.gm" to AppTone.FORMAL,
        "com.microsoft.office.outlook" to AppTone.FORMAL,
        "com.Slack" to AppTone.FORMAL,
        "com.linkedin.android" to AppTone.FORMAL,
        "com.microsoft.teams" to AppTone.FORMAL,
        "com.whatsapp" to AppTone.CASUAL,
        "org.telegram.messenger" to AppTone.CASUAL,
        "com.google.android.apps.messaging" to AppTone.CASUAL,
        "org.thoughtcrime.securesms" to AppTone.CASUAL,
        "com.instagram.android" to AppTone.CASUAL,
    )

    fun parseUserRules(raw: String): Map<String, AppTone> {
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, AppTone>()
        for (line in raw.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val idx = trimmed.indexOf('=')
            if (idx <= 0) continue
            val pkg = trimmed.substring(0, idx).trim()
            val toneStr = trimmed.substring(idx + 1).trim().uppercase()
            val tone = AppTone.entries.firstOrNull { it.name == toneStr } ?: continue
            if (pkg.isNotEmpty()) out[pkg] = tone
        }
        return out
    }

    fun serializeUserRules(rules: Map<String, AppTone>): String =
        rules.entries
            .filter { it.key.isNotBlank() }
            .joinToString("\n") { "${it.key.trim()}=${it.value.name}" }

    fun effectiveRules(userRules: Map<String, AppTone>): Map<String, AppTone> {
        val merged = LinkedHashMap<String, AppTone>(DEFAULT_RULES)
        merged.putAll(userRules)
        return merged
    }

    fun resolveTone(
        packageName: String?,
        enabled: Boolean,
        userRules: Map<String, AppTone> = emptyMap(),
    ): AppTone {
        if (!enabled || packageName.isNullOrBlank()) return AppTone.NEUTRAL
        val pkg = packageName.trim()
        userRules[pkg]?.let { return it }
        DEFAULT_RULES[pkg]?.let { return it }
        return AppTone.NEUTRAL
    }

    fun promptHint(tone: AppTone): String = when (tone) {
        AppTone.FORMAL ->
            "Use a polite, clear, professional tone appropriate for work email or business messaging."
        AppTone.CASUAL ->
            "Keep a natural, direct, conversational tone appropriate for chat messaging."
        AppTone.NEUTRAL -> ""
    }
}
