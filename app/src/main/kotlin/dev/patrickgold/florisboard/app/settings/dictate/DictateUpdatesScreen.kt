/*
 * Copyright (C) 2026 Matsei Ruka (Dictate Voice spinoff)
 *
 * The self-update system is Righetta's (matsei-ruka/righetta), carried over with the package renamed.
 * Licensed under the Apache License, Version 2.0.
 */

package dev.patrickgold.florisboard.app.settings.dictate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.dictate.update.InstalledBuild
import dev.patrickgold.florisboard.dictate.update.UpdateActions
import dev.patrickgold.florisboard.dictate.update.UpdateBus
import dev.patrickgold.florisboard.dictate.update.UpdateLog
import dev.patrickgold.florisboard.dictate.update.UpdateStatus
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.jetpref.datastore.ui.Preference
import dev.patrickgold.jetpref.datastore.ui.PreferenceGroup
import dev.patrickgold.jetpref.datastore.ui.SwitchPreference
import org.florisboard.lib.compose.stringRes

/**
 * Dictate Voice: app updates, as in Righetta — what is installed, the automatic-check switch, "Check now",
 * the offered build with Update / Later / Skip this version, and the trace of the last check.
 */
@Composable
fun DictateUpdatesScreen() = FlorisScreen {
    title = stringRes(R.string.dictate__updates_title)
    previewFieldVisible = false
    iconSpaceReserved = true

    val prefs by FlorisPreferenceStore

    content {
        val context = LocalContext.current
        val offer by UpdateBus.offer.collectAsState()
        val status by UpdateBus.status.collectAsState()
        val lines by UpdateLog.lines.collectAsState()
        LaunchedEffect(Unit) {
            UpdateLog.load(context)
            UpdateActions.restore(context)
        }

        PreferenceGroup(title = stringRes(R.string.dictate__updates_group)) {
            Preference(
                icon = Icons.Default.Refresh,
                title = stringRes(
                    R.string.dictate__updates_installed,
                    "version" to InstalledBuild.versionName(context),
                    "code" to InstalledBuild.versionCode(context).toString(),
                ),
                summary = statusText(status),
                onClick = {},
            )
            SwitchPreference(
                prefs.dictate.updateAutoCheck,
                icon = Icons.Default.Refresh,
                title = stringRes(R.string.dictate__updates_auto),
                summary = stringRes(R.string.dictate__updates_auto_summary),
            )
            Preference(
                icon = Icons.Default.Refresh,
                title = stringRes(R.string.dictate__updates_check_now),
                onClick = { UpdateActions.check(context) },
            )
        }

        offer?.let { manifest ->
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringRes(R.string.dictate__updates_available, "version" to manifest.versionName),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (manifest.releaseNotes.isNotBlank()) {
                    Text(text = manifest.releaseNotes, style = MaterialTheme.typography.bodyMedium)
                }
                val busy = status == UpdateStatus.Checking || status == UpdateStatus.Downloading
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { UpdateActions.accept(context) }, enabled = !busy) {
                        Text(stringRes(R.string.dictate__updates_install))
                    }
                    OutlinedButton(onClick = { UpdateActions.later(context) }, enabled = !busy) {
                        Text(stringRes(R.string.dictate__updates_later))
                    }
                    if (!manifest.mandatory) {
                        TextButton(onClick = { UpdateActions.skip(context) }, enabled = !busy) {
                            Text(stringRes(R.string.dictate__updates_skip))
                        }
                    }
                }
            }
        }

        if (lines.isNotEmpty()) {
            PreferenceGroup(title = stringRes(R.string.dictate__updates_log)) {
                SelectionContainer {
                    Text(
                        text = lines.takeLast(60).joinToString("\n"),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun statusText(status: UpdateStatus): String = when (status) {
    UpdateStatus.Checking -> stringRes(R.string.dictate__updates_checking)
    UpdateStatus.Downloading -> stringRes(R.string.dictate__updates_downloading)
    UpdateStatus.NeedPermission -> stringRes(R.string.dictate__updates_permission)
    UpdateStatus.ChecksumMismatch -> stringRes(R.string.dictate__updates_checksum)
    UpdateStatus.NotKeyline -> stringRes(R.string.dictate__updates_signature)
    UpdateStatus.Failed -> stringRes(R.string.dictate__updates_failed)
    UpdateStatus.UpToDate -> stringRes(R.string.dictate__updates_up_to_date)
    UpdateStatus.Idle -> ""
}
