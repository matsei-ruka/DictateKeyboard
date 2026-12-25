package dev.patrickgold.florisboard.dictate.arianne

data class ArianneHistoryItem(
    val id: String,
    val timestampMs: Long,
    val packageName: String?,
    val rawTranscript: String,
    val finalText: String,
)

object ArianneHistoryLogic {
    const val MAX_ENTRIES = 30
    private const val FIELD_SEP = ""
    private const val RECORD_SEP = ""

    fun append(
        existing: List<ArianneHistoryItem>,
        item: ArianneHistoryItem,
        maxEntries: Int = MAX_ENTRIES,
    ): List<ArianneHistoryItem> {
        if (item.finalText.isBlank() && item.rawTranscript.isBlank()) return existing
        val deduped = existing.filterNot { it.id == item.id }
        return (listOf(item) + deduped).take(maxEntries.coerceAtLeast(1))
    }

    fun updateFinalText(
        existing: List<ArianneHistoryItem>,
        id: String,
        newFinalText: String,
    ): List<ArianneHistoryItem> {
        if (newFinalText.isBlank()) return existing
        return existing.map { if (it.id == id) it.copy(finalText = newFinalText) else it }
    }

    fun remove(existing: List<ArianneHistoryItem>, id: String): List<ArianneHistoryItem> =
        existing.filterNot { it.id == id }

    fun encode(items: List<ArianneHistoryItem>): String =
        items.take(MAX_ENTRIES).joinToString(RECORD_SEP) { item ->
            listOf(
                sanitize(item.id),
                item.timestampMs.toString(),
                sanitize(item.packageName.orEmpty()),
                sanitize(item.rawTranscript),
                sanitize(item.finalText),
            ).joinToString(FIELD_SEP)
        }

    fun decode(raw: String): List<ArianneHistoryItem> {
        if (raw.isBlank()) return emptyList()
        return raw.split(RECORD_SEP).mapNotNull { rec ->
            val parts = rec.split(FIELD_SEP)
            if (parts.size < 5) return@mapNotNull null
            val id = parts[0].trim()
            val ts = parts[1].toLongOrNull() ?: return@mapNotNull null
            val pkg = parts[2].trim().ifEmpty { null }
            val rawText = parts[3]
            val finalText = parts[4]
            if (id.isEmpty() || (rawText.isBlank() && finalText.isBlank())) return@mapNotNull null
            ArianneHistoryItem(id, ts, pkg, rawText, finalText)
        }.take(MAX_ENTRIES)
    }

    private fun sanitize(s: String): String =
        s.replace(FIELD_SEP, " ").replace(RECORD_SEP, " ")
}
