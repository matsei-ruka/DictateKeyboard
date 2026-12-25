package dev.patrickgold.florisboard.dictate.arianne

data class DictionaryBackupPayload(
    val words: List<String>,
    val rules: List<Pair<String, String>>,
)

object DictionaryBackup {
    fun exportText(words: List<String>, rules: List<Pair<String, String>>): String {
        val lines = mutableListOf<String>()
        lines += "# Arianne Custom Dictionary"
        for (w in words.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }) {
            lines += w
        }
        for ((from, to) in rules) {
            val f = from.trim()
            val t = to.trim()
            if (f.isNotEmpty() && t.isNotEmpty()) {
                lines += "$f -> $t"
            }
        }
        return lines.joinToString("\n") + "\n"
    }

    fun importContent(raw: String): DictionaryBackupPayload {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return DictionaryBackupPayload(emptyList(), emptyList())
        if (trimmed.startsWith("{")) {
            val words = extractJsonStringArray(trimmed, "words")
            val ruleStrings = extractJsonStringArray(trimmed, "rules")
            val rules = ruleStrings.mapNotNull { parseRule(it) }
            if (words.isNotEmpty() || rules.isNotEmpty()) {
                return DictionaryBackupPayload(
                    words = words.distinctBy { it.lowercase() },
                    rules = dedupeRules(rules),
                )
            }
        }
        val words = mutableListOf<String>()
        val rules = mutableListOf<Pair<String, String>>()
        for (line in trimmed.lineSequence()) {
            val l = line.trim()
            if (l.isEmpty() || l.startsWith("#")) continue
            val rule = parseRule(l)
            if (rule != null) {
                rules += rule
            } else {
                words += l
            }
        }
        return DictionaryBackupPayload(
            words = words.distinctBy { it.lowercase() },
            rules = dedupeRules(rules),
        )
    }

    fun mergeWords(existing: List<String>, imported: List<String>): List<String> =
        (existing + imported).map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

    fun mergeRules(
        existing: List<Pair<String, String>>,
        imported: List<Pair<String, String>>,
    ): List<Pair<String, String>> = dedupeRules(existing + imported)

    private fun parseRule(line: String): Pair<String, String>? {
        val sep = line.indexOf("->")
        if (sep <= 0) return null
        val from = line.substring(0, sep).trim()
        val to = line.substring(sep + 2).trim()
        if (from.isEmpty() || to.isEmpty()) return null
        return from to to
    }

    private fun dedupeRules(rules: List<Pair<String, String>>): List<Pair<String, String>> {
        val seen = LinkedHashSet<String>()
        val out = mutableListOf<Pair<String, String>>()
        for ((f, t) in rules) {
            val key = "${f.lowercase()}->${t.lowercase()}"
            if (seen.add(key)) out += f to t
        }
        return out
    }

    private fun extractJsonStringArray(json: String, key: String): List<String> {
        val token = "\"$key\""
        val keyIdx = json.indexOf(token)
        if (keyIdx < 0) return emptyList()
        val openIdx = json.indexOf('[', keyIdx + token.length)
        if (openIdx < 0) return emptyList()
        val out = mutableListOf<String>()
        var i = openIdx + 1
        while (i < json.length) {
            val c = json[i]
            if (c == ']') break
            if (c == '"') {
                val sb = StringBuilder()
                i++
                while (i < json.length) {
                    val ch = json[i]
                    if (ch == '\\' && i + 1 < json.length) {
                        sb.append(json[i + 1])
                        i += 2
                    } else if (ch == '"') {
                        i++
                        break
                    } else {
                        sb.append(ch)
                        i++
                    }
                }
                val item = sb.toString().trim()
                if (item.isNotEmpty()) out += item
            } else {
                i++
            }
        }
        return out
    }
}
