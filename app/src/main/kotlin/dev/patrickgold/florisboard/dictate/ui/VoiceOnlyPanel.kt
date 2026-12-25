/*
 * Copyright (C) 2026 Matsei Ruka (Dictate Voice spinoff)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.dictate.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.patrickgold.florisboard.FlorisImeService
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.dictate.DictateController
import dev.patrickgold.florisboard.dictate.pill.PillBar
import dev.patrickgold.florisboard.dictate.pill.PillBarState
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import dev.patrickgold.florisboard.dictate.arianne.ArianneEmblemCanvas
import dev.patrickgold.florisboard.dictate.arianne.AriannePrefs
import dev.patrickgold.florisboard.dictate.pill.PillRewriteAction

/**
 * Dictate Voice: what the keyboard window shows instead of the typing keyboard and the Smartbar. One
 * compact strip: the microphone, what it is doing, the way to the next keyboard, and — right after a
 * dictation — the same three rewrite buttons the floating pill offers.
 */
@Composable
fun VoiceOnlyPanel() {
    val context = LocalContext.current
    val state by DictateController.state.collectAsState()
    val prefs by FlorisPreferenceStore
    val bar by DictateController.pillBar.collectAsState()

    val busy = state is DictateController.UiState.Transcribing || state is DictateController.UiState.Rewording
    val recording = state is DictateController.UiState.Recording
    val surface = Color(0xFF1E1E22)
    val accent = Color(0xFF30B7E6)
    val recordingRed = Color(0xFFEC6A5E)
    val rewordingPurple = Color(0xFF7C4DFF)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (bar !is PillBarState.Hidden) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val activeId by DictateController.activePillActionId.collectAsState()
                val busyId = (bar as? PillBarState.Busy)?.let { activeId ?: it.action.name }
                val actions = AriannePrefs.activePillActions(context, prefs)
                for (item in actions) {
                    val label = item.label
                    val isThisWorking = busyId == item.id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .alpha(if (busyId == null || isThisWorking) 1f else 0.4f)
                            .clip(RoundedCornerShape(19.dp))
                            .background(if (isThisWorking) rewordingPurple else Color(0x33FFFFFF))
                            .clickable(enabled = PillBar.accepts(bar)) {
                                DictateController.rewriteLastDictation(context, item)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isThisWorking) "\u2026" else label,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(enabled = bar !is PillBarState.Busy) { DictateController.dismissPillBar() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_dictate_overlay_close),
                        contentDescription = stringResource(R.string.dictate__pill_close),
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        onClickLabel = stringResource(R.string.dictate__voice_panel_switch_keyboard),
                    ) { FlorisImeService.switchToNextInputMethod() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = stringResource(R.string.dictate__voice_panel_switch_keyboard),
                    tint = Color.White.copy(alpha = 0.85f),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = when (val s = state) {
                    is DictateController.UiState.Recording -> stringResource(R.string.dictate__voice_panel_stop)
                    is DictateController.UiState.Transcribing -> stringResource(R.string.dictate__status_transcribing)
                    is DictateController.UiState.Rewording -> s.label
                    is DictateController.UiState.Error -> s.message
                    else -> stringResource(R.string.dictate__voice_panel_record)
                },
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            val theme = AriannePrefs.currentTheme(prefs)
            val inf = rememberInfiniteTransition(label = "ariannePanelPulse")
            val animPhase by inf.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1350, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "ariannePanelPhase",
            )
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(theme.pillBg))
                    .clickable {
                        if (state is DictateController.UiState.Error) DictateController.clearError()
                        DictateController.onMicClick(context)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(52.dp)) {
                    drawIntoCanvas { c ->
                        ArianneEmblemCanvas.draw(
                            canvas = c.nativeCanvas,
                            context = context,
                            theme = theme,
                            width = size.width,
                            height = size.height,
                            recording = recording || busy,
                            pulse = if (recording) 0.72f else if (busy) 0.38f else 0f,
                            phase = if (recording || busy) animPhase else 0f,
                        )
                    }
                }
            }
        }
    }
}
