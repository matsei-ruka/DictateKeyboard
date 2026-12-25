package dev.patrickgold.florisboard.dictate.arianne

data class VoiceSnippet(
    val trigger: String,
    val expansion: String,
)

object VoiceSnippets {
    const val DEFAULT_RAW = "il mio sito -> https://www.matseiruka.com/"

    fun parse(raw: String): List<VoiceSnippet> {
        if (raw.isBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<VoiceSnippet>()
        for (line in raw.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val sep = trimmed.indexOf("->")
            if (sep <= 0) continue
            val trigger = trimmed.substring(0, sep).trim()
            val expansion = trimmed.substring(sep + 2).trim()
            if (trigger.isEmpty() || expansion.isEmpty()) continue
            val key = trigger.lowercase()
            if (seen.add(key)) {
                result += VoiceSnippet(trigger, expansion)
            }
        }
        return result
    }

    fun serialize(snippets: List<VoiceSnippet>): String =
        snippets
            .filter { it.trigger.isNotBlank() && it.expansion.isNotBlank() }
            .joinToString("\n") { "${it.trigger.trim()} -> ${it.expansion.trim()}" }

    fun apply(text: String, snippets: List<VoiceSnippet>): String {
        if (text.isBlank() || snippets.isEmpty()) return text
        var out = text
        val sorted = snippets
            .filter { it.trigger.isNotBlank() && it.expansion.isNotBlank() }
            .sortedByDescending { it.trigger.length }
        for (snippet in sorted) {
            val escaped = Regex.escape(snippet.trigger.trim())
            val regex = Regex("(?i)(?<![\\p{L}\\p{N}_])$escaped(?![\\p{L}\\p{N}_])")
            out = regex.replace(out) { snippet.expansion }
        }
        return out
    }
}
