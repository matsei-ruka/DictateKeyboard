/*
 * Copyright (C) 2021-2026 The FlorisBoard Contributors & Matsei Ruka (Arianne)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.patrickgold.florisboard.app.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.patrickgold.florisboard.BuildConfig
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.LocalNavController
import dev.patrickgold.florisboard.app.PreferenceRecovery
import dev.patrickgold.florisboard.app.Routes
import dev.patrickgold.florisboard.app.apptheme.LocalAriannePillTheme
import dev.patrickgold.florisboard.app.apptheme.arianneBadgeFill
import dev.patrickgold.florisboard.app.settings.dictate.ArianneIconBadge
import dev.patrickgold.florisboard.app.settings.dictate.ArianneMedallionIcon
import dev.patrickgold.florisboard.app.settings.dictate.AriannePreferenceRow
import dev.patrickgold.florisboard.app.settings.dictate.ArianneSectionHeader
import dev.patrickgold.florisboard.app.settings.dictate.ArianneSwitchRow
import dev.patrickgold.florisboard.app.settings.dictate.isOverlayServiceEnabled
import dev.patrickgold.florisboard.dictate.importer.TranscribeShareActivity
import dev.patrickgold.florisboard.dictate.data.stats.DictateStats
import dev.patrickgold.florisboard.dictate.update.UpdateBus
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.florisboard.lib.util.InputMethodUtils
import dev.patrickgold.jetpref.datastore.model.collectAsState
import dev.patrickgold.jetpref.material.ui.JetPrefAlertDialog
import kotlinx.coroutines.launch
import org.florisboard.lib.android.showLongToast
import org.florisboard.lib.compose.FlorisErrorCard
import org.florisboard.lib.compose.FlorisIconButton
import org.florisboard.lib.compose.FlorisWarningCard
import org.florisboard.lib.compose.stringRes
import java.text.NumberFormat

@Composable
fun HomeScreen() = FlorisScreen {
    title = stringRes(R.string.app_name)
    navigationIconVisible = false
    previewFieldVisible = false
    iconSpaceReserved = false

    val navController = LocalNavController.current
    val context = LocalContext.current

    titleContent = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ArianneMedallionIcon(size = 32.dp)
            Text(
                text = stringRes(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    actions {
        FlorisIconButton(
            onClick = { navController.navigate(Routes.Settings.Search) },
            icon = Icons.Default.Search,
        )
    }

    content {
        val activeTheme = LocalAriannePillTheme.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val lite = BuildConfig.ARIANNE_LITE
        // Full: the floating pill needs its accessibility service. Lite has no pill; it asks instead
        // whether the Arianne voice keyboard is enabled in Android's keyboard settings.
        var pillPermissionGranted by remember {
            mutableStateOf(if (lite) InputMethodUtils.isFlorisboardEnabled(context) else isOverlayServiceEnabled(context))
        }
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    pillPermissionGranted = if (lite) InputMethodUtils.isFlorisboardEnabled(context) else isOverlayServiceEnabled(context)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val onboardingDone by prefs.dictate.arianneOnboardingDone.collectAsState()
        LaunchedEffect(onboardingDone) {
            if (!onboardingDone) {
                navController.navigate(Routes.Settings.ArianneOnboarding)
            }
        }

        if (!pillPermissionGranted) {
            if (lite) {
                FlorisWarningCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    text = stringRes(R.string.arianne__lite_home_keyboard_notice),
                    onClick = { InputMethodUtils.showImeEnablerActivity(context) },
                )
            } else {
                FlorisWarningCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    text = stringRes(R.string.arianne__home_pill_permission_notice),
                    onClick = { navController.navigate(Routes.Settings.DictateFloatingButton) },
                )
            }
        }

        // Settings that could not be read at start were kept instead of written over (#383).
        val settingsUnreadable by PreferenceRecovery.pending.collectAsState()
        var showRecoveryDialog by remember { mutableStateOf(false) }
        val recoveryScope = rememberCoroutineScope()
        if (settingsUnreadable) {
            FlorisErrorCard(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                showIcon = false,
                text = stringRes(R.string.dictate__settings_unreadable_card),
                onClick = { showRecoveryDialog = true },
            )
        }
        if (showRecoveryDialog) {
            JetPrefAlertDialog(
                title = stringRes(R.string.dictate__settings_unreadable_title),
                confirmLabel = stringRes(R.string.action__restore),
                onConfirm = {
                    showRecoveryDialog = false
                    recoveryScope.launch {
                        PreferenceRecovery.restore(context).onFailure {
                            context.showLongToast(R.string.dictate__settings_restore_failed)
                        }
                    }
                },
                neutralLabel = stringRes(R.string.action__delete),
                onNeutral = {
                    showRecoveryDialog = false
                    PreferenceRecovery.discard(context)
                },
                dismissLabel = stringRes(R.string.action__cancel),
                onDismiss = { showRecoveryDialog = false },
            ) {
                Text(stringRes(R.string.dictate__settings_unreadable_message))
            }
        }

        // Update available banner. The Google Play build has no self-updater; Play updates it.
        val updateOffer by UpdateBus.offer.collectAsState()
        if (!BuildConfig.ARIANNE_PLAY) updateOffer?.let { offer ->
            Card(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .fillMaxWidth()
                    .clickable { navController.navigate(Routes.Settings.DictateUpdates) },
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                colors = CardDefaults.cardColors(
                    containerColor = arianneBadgeFill(activeTheme, strong = true),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ArianneIconBadge(icon = Icons.Default.SystemUpdate, strong = true)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringRes(R.string.dictate__updates_available, "version" to offer.versionName),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringRes(R.string.dictate__updates_tap_to_install),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Passive dictation-stats summary ("Time saved") styled in the active Arianne theme.
        val statDictations by prefs.dictate.statsDictations.collectAsState()
        val statWords by prefs.dictate.statsWords.collectAsState()
        val statSpoken by prefs.dictate.statsSpokenSeconds.collectAsState()
        if (statDictations > 0L) {
            val saved = DictateStats.savedSeconds(statWords, statSpoken)
            Card(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .fillMaxWidth()
                    .clickable { navController.navigate(Routes.Settings.DictateStats) },
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(
                    containerColor = arianneBadgeFill(activeTheme, strong = false),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ArianneIconBadge(icon = Icons.Default.Schedule, strong = true)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringRes(R.string.dictate__stats_time_saved),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = homeDuration(saved.toLong()),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "· ${NumberFormat.getIntegerInstance().format(statDictations)} ${stringRes(R.string.dictate__stats_dictations)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 2.dp),
                            )
                        }
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Section 1: Voice & transcription
        val dictateContext = LocalContext.current
        val transcribePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                dictateContext.startActivity(TranscribeShareActivity.intentFor(dictateContext, uri))
            }
        }
        ArianneSectionHeader(stringRes(R.string.arianne__home_section_voice))
        AriannePreferenceRow(
            icon = Icons.Default.Mic,
            title = stringRes(R.string.dictate__title),
            summary = stringRes(R.string.arianne__home_voice_summary),
            strongBadge = true,
            onClick = { navController.navigate(Routes.Settings.Dictate) },
            trailing = {
                IconButton(onClick = { transcribePicker.launch(TranscribeShareActivity.MIME_TYPES) }) {
                    Icon(
                        imageVector = Icons.Default.AudioFile,
                        contentDescription = stringRes(R.string.dictate__import_menu),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            },
        )
        ArianneSwitchRow(
            pref = prefs.dictate.autoCorrectEnabled,
            icon = Icons.Default.AutoFixHigh,
            title = stringRes(R.string.dictate__autocorrect_title),
            summaryOn = stringRes(R.string.dictate__autocorrect_summary),
            summaryOff = stringRes(R.string.dictate__autocorrect_summary),
        )

        // Section 2: Pill & themes (Lite has no pill: just "Themes")
        ArianneSectionHeader(
            stringRes(if (lite) R.string.arianne__lite_home_section_themes else R.string.arianne__home_section_pill),
        )
        AriannePreferenceRow(
            icon = Icons.Default.Palette,
            title = stringRes(if (lite) R.string.arianne__lite_themes_title else R.string.arianne__pill_themes_title),
            summary = activeTheme.displayName,
            onClick = { navController.navigate(Routes.Settings.AriannePillThemes) },
        )
        if (!lite) {
            AriannePreferenceRow(
                icon = Icons.Default.Adjust,
                title = stringRes(R.string.dictate__floating_button_enable_title),
                summary = stringRes(R.string.dictate__floating_button_enable_summary),
                onClick = { navController.navigate(Routes.Settings.DictateFloatingButton) },
            )
        }

        // Section 3: Rewrite & actions
        ArianneSectionHeader(stringRes(R.string.arianne__home_section_actions))
        if (!lite) {
            ArianneSwitchRow(
                pref = prefs.dictate.screenContextEnabled,
                icon = Icons.Default.Visibility,
                title = stringRes(R.string.arianne__screen_context_title),
                summaryOn = stringRes(R.string.arianne__screen_context_summary),
                summaryOff = stringRes(R.string.arianne__screen_context_summary),
            )
        }
        AriannePreferenceRow(
            icon = Icons.Default.AutoAwesome,
            title = stringRes(R.string.dictate__rewording_title),
            summary = stringRes(R.string.arianne__home_rewording_summary),
            onClick = { navController.navigate(Routes.Settings.DictateRewording) },
        )
        AriannePreferenceRow(
            icon = Icons.Default.Bolt,
            title = stringRes(if (lite) R.string.arianne__lite_actions_title else R.string.arianne__pill_actions_title),
            summary = stringRes(if (lite) R.string.arianne__lite_actions_summary else R.string.arianne__pill_actions_summary),
            onClick = { navController.navigate(Routes.Settings.AriannePillActions) },
        )
        AriannePreferenceRow(
            icon = Icons.Default.Tune,
            title = stringRes(R.string.arianne__app_tone_title),
            summary = stringRes(R.string.arianne__app_tone_summary),
            onClick = { navController.navigate(Routes.Settings.ArianneAppTone) },
        )
        AriannePreferenceRow(
            icon = Icons.Default.RecordVoiceOver,
            title = stringRes(R.string.arianne__snippets_title),
            summary = stringRes(R.string.arianne__snippets_summary),
            onClick = { navController.navigate(Routes.Settings.ArianneSnippets) },
        )
        AriannePreferenceRow(
            icon = Icons.Default.Spellcheck,
            title = stringRes(R.string.dictate__dictionary_title),
            summary = stringRes(R.string.dictate__dictionary_summary),
            onClick = { navController.navigate(Routes.Settings.DictateDictionary) },
        )

        // Section 4: History & app
        ArianneSectionHeader(stringRes(R.string.arianne__home_section_app))
        AriannePreferenceRow(
            icon = Icons.Default.History,
            title = stringRes(R.string.arianne__history_title),
            summary = stringRes(R.string.arianne__history_summary),
            onClick = { navController.navigate(Routes.Settings.ArianneHistory) },
        )
        AriannePreferenceRow(
            icon = Icons.Default.AutoAwesome,
            title = stringRes(R.string.arianne__onboarding_title),
            summary = stringRes(R.string.arianne__onboarding_summary),
            onClick = { navController.navigate(Routes.Settings.ArianneOnboarding) },
        )
        if (!BuildConfig.ARIANNE_PLAY) {
            AriannePreferenceRow(
                icon = Icons.Default.SystemUpdate,
                title = stringRes(R.string.dictate__updates_title),
                onClick = { navController.navigate(Routes.Settings.DictateUpdates) },
            )
        }
        AriannePreferenceRow(
            icon = Icons.Outlined.Build,
            title = stringRes(R.string.settings__other__title),
            onClick = { navController.navigate(Routes.Settings.Other) },
        )
        AriannePreferenceRow(
            icon = Icons.Outlined.Info,
            title = stringRes(R.string.about__title),
            onClick = { navController.navigate(Routes.Settings.About) },
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

/** Compact duration for the home stats card / milestone text: `3h`, `3h 12m`, `12m`, `45s`. */
private fun homeDuration(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0L)
    val h = s / 3600
    val m = (s % 3600) / 60
    return when {
        h > 0 -> if (m > 0) "${h}h ${m}m" else "${h}h"
        m > 0 -> "${m}m"
        else -> "${s}s"
    }
}
