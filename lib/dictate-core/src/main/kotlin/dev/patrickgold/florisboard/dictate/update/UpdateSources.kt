package dev.patrickgold.florisboard.dictate.update

/**
 * Where Arianne looks for its own updates: arianne-update.json on the main branch of the public
 * matsei-ruka/dictate-personal repo, read from raw.githubusercontent.com first and, when that fails,
 * from the jsDelivr mirror and the github.com raw redirect. Same dual-URL fallback as Righetta.
 *
 * Arianne Lite is a separate app with its own channel, arianne-lite-update.json, on the same branch;
 * the app passes its manifest file name ([manifestFile]) so each build only ever sees its own updates.
 */
object UpdateSources {
    const val REPO = "matsei-ruka/dictate-personal"
    const val MANIFEST_FILE = "arianne-update.json"
    const val LITE_MANIFEST_FILE = "arianne-lite-update.json"
    const val PRIMARY = "https://raw.githubusercontent.com/$REPO/main/$MANIFEST_FILE"
    val FALLBACKS = listOf(
        "https://cdn.jsdelivr.net/gh/$REPO@main/$MANIFEST_FILE",
        "https://github.com/$REPO/raw/main/$MANIFEST_FILE",
    )

    /** The three sources for [manifestFile], in the order they are tried. */
    fun sourcesFor(manifestFile: String = MANIFEST_FILE): List<String> {
        val file = manifestFile.trim().ifEmpty { MANIFEST_FILE }
        return listOf(
            "https://raw.githubusercontent.com/$REPO/main/$file",
            "https://cdn.jsdelivr.net/gh/$REPO@main/$file",
            "https://github.com/$REPO/raw/main/$file",
        )
    }

    fun manifestUrls(
        manual: Boolean,
        stamp: Long,
        override: String? = null,
        manifestFile: String = MANIFEST_FILE,
    ): List<String> {
        if (!override.isNullOrBlank()) {
            return listOf(if (manual) UpdateUrls.withCacheBust(override.trim(), stamp) else override.trim())
        }
        val sources = sourcesFor(manifestFile)
        return if (manual) sources.map { UpdateUrls.withCacheBust(it, stamp) } else sources
    }

    const val MAX_MANIFEST_BYTES = 64L * 1024L
    const val MAX_APK_BYTES = 160L * 1024L * 1024L
}
