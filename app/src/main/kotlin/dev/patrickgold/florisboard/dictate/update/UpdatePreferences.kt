/*
 * Copyright (C) 2026 Matsei Ruka (Dictate Voice spinoff)
 *
 * The self-update system is Righetta's (matsei-ruka/righetta), carried over with the package renamed.
 * Licensed under the Apache License, Version 2.0.
 */

package dev.patrickgold.florisboard.dictate.update

import android.content.Context
import dev.patrickgold.florisboard.app.FlorisPreferenceStore

/** What the updater remembers between runs, kept in Dictate's own preference store. */
internal class UpdatePreferences {
    data class Snapshot(
        val autoUpdateCheck: Boolean,
        val skippedUpdateCode: Int,
        val updateOfferJson: String?,
    )

    private val prefs by FlorisPreferenceStore

    fun current(): Snapshot = Snapshot(
        autoUpdateCheck = prefs.dictate.updateAutoCheck.get(),
        skippedUpdateCode = prefs.dictate.updateSkippedCode.get(),
        updateOfferJson = prefs.dictate.updateOfferJson.get().takeIf { it.isNotBlank() },
    )

    suspend fun setUpdateOffer(json: String?) {
        prefs.dictate.updateOfferJson.set(json.orEmpty())
    }

    suspend fun setSkippedUpdate(versionCode: Int) {
        prefs.dictate.updateSkippedCode.set(versionCode)
    }
}

/** The version the running build was installed as. */
internal object InstalledBuild {
    @Suppress("DEPRECATION")
    fun versionCode(context: Context): Int = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt() else info.versionCode
    }.getOrDefault(0)

    fun versionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }.getOrDefault("")
}
