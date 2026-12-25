package dev.patrickgold.florisboard.dictate.update

/**
 * Where Arianne looks for its own updates: arianne-update.json on the main branch of the public
 * matsei-ruka/dictate-personal repo, read from raw.githubusercontent.com first and, when that fails,
 * from the jsDelivr mirror and the github.com raw redirect. Same dual-URL fallback as Righetta.
 */
object UpdateSources {
    const val REPO = "matsei-ruka/dictate-personal"
    const val MANIFEST_FILE = "arianne-update.json"
    const val PRIMARY = "https://raw.githubusercontent.com/$REPO/main/$MANIFEST_FILE"
    val FALLBACKS = listOf(
        "https://cdn.jsdelivr.net/gh/$REPO@main/$MANIFEST_FILE",
        "https://github.com/$REPO/raw/main/$MANIFEST_FILE",
    )

    fun manifestUrls(manual: Boolean, stamp: Long, override: String? = null): List<String> {
        if (!override.isNullOrBlank()) {
            return listOf(if (manual) UpdateUrls.withCacheBust(override.trim(), stamp) else override.trim())
        }
        val sources = listOf(PRIMARY) + FALLBACKS
        return if (manual) sources.map { UpdateUrls.withCacheBust(it, stamp) } else sources
    }

    const val MAX_MANIFEST_BYTES = 64L * 1024L
    const val MAX_APK_BYTES = 160L * 1024L * 1024L
}
