/*
 * Copyright (C) 2026 Matsei Ruka (Arianne)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.dictate.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.patrickgold.florisboard.FlorisImeService
import dev.patrickgold.florisboard.ime.window.findWindow
import dev.patrickgold.florisboard.BuildConfig
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisAppActivity
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.jetpref.datastore.model.collectAsState
import dev.patrickgold.florisboard.app.apptheme.arianneBadgeFill
import dev.patrickgold.florisboard.app.apptheme.arianneIconAccent
import dev.patrickgold.florisboard.dictate.DictateController
import dev.patrickgold.florisboard.dictate.DictateLanguages
import dev.patrickgold.florisboard.dictate.arianne.AriannePillTheme
import dev.patrickgold.florisboard.dictate.arianne.AriannePrefs
import dev.patrickgold.florisboard.dictate.data.prompts.PromptModel
import dev.patrickgold.florisboard.dictate.data.prompts.PromptsDatabaseHelper
import dev.patrickgold.florisboard.dictate.overlay.AriannePromptMenuUi
import dev.patrickgold.florisboard.dictate.overlay.DictateAccessibilityService
import dev.patrickgold.florisboard.dictate.pill.PillBar
import dev.patrickgold.florisboard.dictate.pill.PillBarState
import dev.patrickgold.florisboard.editorInstance
import dev.patrickgold.florisboard.ime.editor.ImeOptions
import dev.patrickgold.florisboard.ime.editor.OperationUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Arianne's voice keyboard: what the keyboard window shows instead of the typing keyboard and the
 * Smartbar. Dressed in the active pill theme, top to bottom:
 *  - the theme's medallion as the microphone, flanked by the actions of the pill's long-press menu:
 *    Live prompt and Draft reply on the left, saved prompts/snippets on the right (each side scrolls
 *    sideways when there are more). While recording or processing the sides show Cancel, the timer,
 *    the waveform and the progress instead;
 *  - a utility bar with a prominent "Keyboard" button that returns to the previous keyboard in one
 *    tap (hold it to pick any keyboard), the language chip, settings, backspace and Enter/Send.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun VoiceOnlyPanel() {
    val context = LocalContext.current
    val prefs by FlorisPreferenceStore
    val state by DictateController.state.collectAsState()
    val bar by DictateController.pillBar.collectAsState()
    val livePrompt by DictateController.livePromptActive.collectAsState()
    val shownTick by VoiceOnly.shownTick.collectAsState()
    val themeId by prefs.dictate.ariannePillTheme.collectAsState()
    val theme = remember(themeId) { AriannePillTheme.byId(themeId) }
    val colors = remember(theme) { VoiceKeyboardColors(theme) }

    // The navigation bar strip under the keyboard takes the theme's surface too.
    val view = LocalView.current
    SideEffect {
        val window = view.context.findWindow() ?: return@SideEffect
        @Suppress("DEPRECATION")
        window.navigationBarColor = colors.surface.toArgb()
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !theme.isDark
    }

    // The same saved prompts, in the same order, as the pill's long-press menu. Re-read every time the
    // keyboard comes up, so a prompt added or renamed in the settings shows up straight away.
    var prompts by remember { mutableStateOf<List<PromptModel>>(emptyList()) }
    LaunchedEffect(shownTick) {
        prompts = withContext(Dispatchers.IO) {
            runCatching { PromptsDatabaseHelper.getInstance(context).getAll() }.getOrDefault(emptyList())
        }.filter { !it.name.isNullOrBlank() }
    }

    val recording = state is DictateController.UiState.Recording
    val busy = state is DictateController.UiState.Transcribing || state is DictateController.UiState.Rewording
    val idle = state is DictateController.UiState.Idle || state is DictateController.UiState.Error ||
        state is DictateController.UiState.Promo

    fun snapshotScreen() {
        if (prefs.dictate.screenContextEnabled.get()) {
            DictateAccessibilityService.snapshotScreenContext()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .drawBehind {
                drawRect(colors.border, size = Size(size.width, 1.dp.toPx()))
            }
            .padding(top = 4.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (bar !is PillBarState.Hidden) {
            RewriteBar(colors = colors, bar = bar)
        }

        HeroZone(
            context = context,
            colors = colors,
            theme = theme,
            state = state,
            livePrompt = livePrompt,
            recording = recording,
            busy = busy,
            prompts = prompts,
            actionsEnabled = idle,
            onLivePrompt = {
                snapshotScreen()
                DictateController.startLivePrompt(context, DictateController.OutputTarget.IME)
            },
            onDraftReply = {
                snapshotScreen()
                DictateController.draftReply(context, DictateController.OutputTarget.IME)
            },
            onPrompt = { prompt ->
                DictateController.applyPrompt(context, prompt, target = DictateController.OutputTarget.IME)
            },
        )

        UtilityBar(context = context, colors = colors)
    }
}

/** Colours derived once from the active pill theme, matching the long-press menu's palette. */
private class VoiceKeyboardColors(val theme: AriannePillTheme) {
    val surface = Color(theme.pillBg.toInt() or OPAQUE)
    val ink = Color(theme.textPrimary.toInt() or OPAQUE)
    val inkSoft = Color(theme.textSecondary.toInt() or OPAQUE)
    val border = Color(theme.pillBorder.toInt() or OPAQUE)
    val accent = Color(theme.accent.toInt() or OPAQUE)
    val onAccent = Color(theme.formalChipText.toInt() or OPAQUE).let {
        // formalChipText is designed to sit on formalChipBg; the accent button uses the accent as fill,
        // so pick whichever of the theme's inks reads best only if the pair is the accent itself.
        if (theme.formalChipBg.toInt() == theme.accent.toInt()) it else contrastOn(theme.accent.toInt())
    }
    val chip = Color(theme.chipBg.toInt() or OPAQUE)
    val chipText = Color(theme.chipText.toInt() or OPAQUE)
    val badge = arianneBadgeFill(theme)
    val badgeStrong = arianneBadgeFill(theme, strong = true)
    val iconAccent = arianneIconAccent(theme)
    val hairline = ink.copy(alpha = if (theme.isDark) 0.18f else 0.12f)
    val keyFill = chip
    val recordingRed = Color(0xFFE5484D)

    private companion object {
        const val OPAQUE = 0xFF000000.toInt()

        fun contrastOn(bgArgb: Int): Color {
            val bg = bgArgb or OPAQUE
            val white = androidx.core.graphics.ColorUtils.calculateContrast(0xFFFFFFFF.toInt(), bg)
            val dark = androidx.core.graphics.ColorUtils.calculateContrast(0xFF141312.toInt(), bg)
            return if (white >= dark) Color.White else Color(0xFF141312)
        }
    }
}

private class StripAction(
    val label: String,
    val glyph: AriannePromptMenuUi.Glyph,
    val signature: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun ActionChip(
    colors: VoiceKeyboardColors,
    action: StripAction,
    width: Dp,
    enabled: Boolean,
    iconOnly: Boolean = false,
) {
    val shape = RoundedCornerShape(15.dp)
    val fill = if (action.signature) colors.badgeStrong else colors.chip
    val stroke = if (action.signature) colors.accent.copy(alpha = 0.55f) else colors.hairline
    Row(
        modifier = Modifier
            .width(width)
            .height(SideChipHeight)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(fill)
            .border(1.dp, stroke, shape)
            .combinedClickable(enabled = enabled, role = Role.Button, onClickLabel = action.label, onClick = action.onClick)
            .padding(start = if (iconOnly) 0.dp else 4.dp, end = if (iconOnly) 0.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (iconOnly) Arrangement.Center else Arrangement.Start,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (action.signature) colors.accent.copy(alpha = 0.22f) else colors.badge),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(action.glyph.res),
                contentDescription = null,
                tint = colors.iconAccent,
                modifier = Modifier.size(14.dp),
            )
        }
        if (!iconOnly) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = action.label,
                color = if (action.signature) colors.ink else colors.chipText,
                fontSize = 12.sp,
                fontWeight = if (action.signature) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// --- Post-dictation rewrite bar (kept from the previous voice strip) -------------------------------

@Composable
private fun RewriteBar(colors: VoiceKeyboardColors, bar: PillBarState) {
    val context = LocalContext.current
    val prefs by FlorisPreferenceStore
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val activeId by DictateController.activePillActionId.collectAsState()
        val busyId = (bar as? PillBarState.Busy)?.let { activeId ?: it.action.name }
        val actions = AriannePrefs.activePillActions(context, prefs)
        for (item in actions) {
            val isThisWorking = busyId == item.id
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .alpha(if (busyId == null || isThisWorking) 1f else 0.4f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isThisWorking) colors.accent else colors.badge)
                    .combinedClickableSimple(enabled = PillBar.accepts(bar)) {
                        DictateController.rewriteLastDictation(context, item)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isThisWorking) "\u2026" else item.label,
                    color = if (isThisWorking) colors.onAccent else colors.ink,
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
                .size(30.dp)
                .clip(CircleShape)
                .combinedClickableSimple(enabled = bar !is PillBarState.Busy) { DictateController.dismissPillBar() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_dictate_overlay_close),
                contentDescription = stringResource(R.string.dictate__pill_close),
                tint = colors.inkSoft,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun Modifier.combinedClickableSimple(enabled: Boolean, onClick: () -> Unit): Modifier =
    this.then(
        Modifier.combinedClickable(enabled = enabled, role = Role.Button, onClick = onClick),
    )


// --- Centre stage: medallion flanked by the actions ------------------------------------------------

private val SideChipHeight = 30.dp
private val SideRowGap = 4.dp

@Composable
private fun HeroZone(
    context: Context,
    colors: VoiceKeyboardColors,
    theme: AriannePillTheme,
    state: DictateController.UiState,
    livePrompt: Boolean,
    recording: Boolean,
    busy: Boolean,
    prompts: List<PromptModel>,
    actionsEnabled: Boolean,
    onLivePrompt: () -> Unit,
    onDraftReply: () -> Unit,
    onPrompt: (PromptModel) -> Unit,
) {
    val inf = rememberInfiniteTransition(label = "arianneKeyboardPulse")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "arianneKeyboardPulsePhase",
    )
    val level by DictateController.audioLevel.collectAsState()

    // Recording timer.
    var nowMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(recording) {
        while (recording) {
            nowMs = SystemClock.elapsedRealtime()
            delay(250)
        }
    }

    // Scrolling waveform fed by the raw microphone peaks.
    val peaks = remember { mutableStateListOf<Float>() }
    LaunchedEffect(recording) {
        peaks.clear()
        if (recording) {
            DictateController.audioPeak.collect { p ->
                peaks.add(p.coerceIn(0f, 1f))
                if (peaks.size > WAVE_BARS) peaks.removeAt(0)
            }
        }
    }

    val timer = if (state is DictateController.UiState.Recording) {
        val elapsed = state.accumulatedMs + if (state.paused) 0L else (nowMs - state.startedAtMs).coerceAtLeast(0L)
        val secs = elapsed / 1000
        "%d:%02d".format(secs / 60, secs % 60)
    } else {
        ""
    }
    val statusText = when (state) {
        is DictateController.UiState.Recording -> {
            val label = if (livePrompt) {
                stringResource(R.string.arianne__voice_kb_listening_live)
            } else {
                stringResource(R.string.arianne__voice_kb_listening)
            }
            "$label  $timer"
        }
        is DictateController.UiState.Transcribing -> stringResource(R.string.dictate__status_transcribing)
        is DictateController.UiState.Rewording -> state.label.ifBlank { stringResource(R.string.dictate__status_rewording) }
        is DictateController.UiState.Error -> state.message
        else -> stringResource(R.string.dictate__voice_panel_record)
    }
    val error = state as? DictateController.UiState.Error

    // Actions live beside the medallion: Live prompt and Draft reply on the left, saved prompts on the
    // right. Each side uses two rows once it holds more than one action, and scrolls sideways for more.
    val liveLabel = stringResource(R.string.quick_action__dictate_live_prompt)
    val replyLabel = stringResource(R.string.arianne__menu_draft_reply)
    val leftActions = buildList {
        add(StripAction(liveLabel, AriannePromptMenuUi.Glyph.LIVE, true, onLivePrompt))
        // Draft reply reads the chat on screen through the accessibility service, which Lite does not ship.
        if (!BuildConfig.ARIANNE_LITE) {
            add(StripAction(replyLabel, AriannePromptMenuUi.Glyph.REPLY, true, onDraftReply))
        }
    }
    val rightActions = prompts.map { prompt ->
        StripAction(prompt.name.orEmpty(), AriannePromptMenuUi.glyphFor(prompt), false) { onPrompt(prompt) }
    }
    val twoRows = leftActions.size > 1 || rightActions.size > 1
    val rows = if (twoRows) 2 else 1
    val medallion = 46.dp
    val ringBox = medallion + 8.dp
    val sidesHeight = if (twoRows) SideChipHeight * 2 + SideRowGap else SideChipHeight
    val stageHeight = maxOf(ringBox, sidesHeight)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .height(stageHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Left side: Live prompt / Draft reply while idle, Cancel while recording.
        Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            if (recording) {
                RoundControl(
                    colors = colors,
                    icon = Icons.Default.Close,
                    description = stringResource(R.string.arianne__voice_kb_cancel),
                    onClick = { DictateController.cancelRecording() },
                )
            } else if (!busy) {
                SideActions(
                    colors = colors,
                    actions = leftActions,
                    rows = rows,
                    enabled = actionsEnabled,
                    alignToMic = Alignment.End,
                )
            }
        }

        val ringColor = if (recording) colors.recordingRed else colors.accent
        Box(
            modifier = Modifier
                .size(ringBox)
                .semantics {
                    role = Role.Button
                    contentDescription = statusText
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(ringBox)) {
                val base = (medallion.toPx()) / 2f
                if (recording) {
                    // Reactive halo that breathes with the voice, plus a pulsing ring.
                    val halo = base + 1.5.dp.toPx() + level.coerceIn(0f, 1f) * 2.dp.toPx()
                    drawCircle(ringColor.copy(alpha = 0.18f), radius = halo)
                    val r = base + 1.dp.toPx() + pulse * 2.dp.toPx()
                    drawCircle(
                        ringColor.copy(alpha = (1f - pulse) * 0.55f),
                        radius = r,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                    )
                } else if (busy) {
                    val r = base + 1.dp.toPx() + pulse * 2.dp.toPx()
                    drawCircle(
                        colors.accent.copy(alpha = (1f - pulse) * 0.6f),
                        radius = r,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                    )
                }
                drawCircle(
                    ringColor.copy(alpha = if (recording || busy) 0.95f else 0.6f),
                    radius = base + 1.dp.toPx(),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                )
            }
            Image(
                painter = painterResource(AriannePromptMenuUi.medallionFor(theme)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(medallion)
                    .clip(CircleShape)
                    .combinedClickable(role = Role.Button) {
                        if (state is DictateController.UiState.Error) DictateController.clearError()
                        DictateController.onMicClick(context, DictateController.OutputTarget.IME)
                    },
            )
        }

        // Right side: saved prompts while idle, waveform + timer while recording, progress while working.
        Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            when {
                recording -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(colors.recordingRed))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = timer,
                            color = colors.ink,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                    Waveform(peaks = peaks, color = colors.accent)
                }
                busy -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    WorkingDots(color = colors.accent, phase = pulse)
                    Text(
                        text = statusText,
                        color = colors.ink,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
                error != null -> Text(
                    text = error.message,
                    color = if (error.neutral) colors.inkSoft else colors.recordingRed,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                else -> SideActions(
                    colors = colors,
                    actions = rightActions,
                    rows = rows,
                    enabled = actionsEnabled,
                    alignToMic = Alignment.Start,
                )
            }
        }
    }
}

/** One side of the medallion: one or two rows of chips, scrolling sideways when there are more. */
@Composable
private fun SideActions(
    colors: VoiceKeyboardColors,
    actions: List<StripAction>,
    rows: Int,
    enabled: Boolean,
    alignToMic: Alignment.Horizontal,
) {
    if (actions.isEmpty()) return
    BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val gap = 4.dp
        val columns = (actions.size + rows - 1) / rows
        // Very narrow sides (small phones, large display size) fall back to icon-only chips.
        val iconOnly = maxWidth < 72.dp
        // Leave a sliver of the next column visible when there is more to scroll to.
        val chipWidth = if (columns > 1) (maxWidth - 12.dp).coerceAtLeast(36.dp) else maxWidth
        // Keep the chips next to the medallion: the scrolling row wraps its content and is pushed
        // towards the mic when it is narrower than the side.
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = if (alignToMic == Alignment.End) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (c in 0 until columns) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(SideRowGap),
                    horizontalAlignment = alignToMic,
                ) {
                    ActionChip(colors, actions[c + 0 * columns], chipWidth, enabled, iconOnly)
                    if (rows == 2) {
                        val below = c + columns
                        if (below < actions.size) {
                            ActionChip(colors, actions[below], chipWidth, enabled, iconOnly)
                        } else {
                            Spacer(Modifier.height(SideChipHeight))
                        }
                    }
                }
            }
        }
        }
    }
}

private const val WAVE_BARS = 14

@Composable
private fun Waveform(peaks: List<Float>, color: Color) {
    Canvas(modifier = Modifier.width(64.dp).height(32.dp)) {
        val n = WAVE_BARS
        val gap = 2.dp.toPx()
        val barW = (size.width - gap * (n - 1)) / n
        val pad = n - peaks.size
        for (i in 0 until n) {
            val v = if (i < pad) 0f else peaks[i - pad]
            val h = (4.dp.toPx() + v * (size.height - 4.dp.toPx())).coerceAtMost(size.height)
            val x = i * (barW + gap)
            drawRoundRect(
                color = color.copy(alpha = 0.45f + 0.55f * v),
                topLeft = Offset(x, (size.height - h) / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

@Composable
private fun WorkingDots(color: Color, phase: Float) {
    Canvas(modifier = Modifier.width(48.dp).height(24.dp)) {
        val r = 4.dp.toPx()
        for (i in 0 until 3) {
            val local = ((phase + i * 0.18f) % 1f)
            val a = 0.3f + 0.7f * (1f - kotlin.math.abs(local - 0.5f) * 2f)
            drawCircle(color.copy(alpha = a), radius = r, center = Offset(r + i * (r * 2f + 6.dp.toPx()) + 4.dp.toPx(), size.height / 2f))
        }
    }
}

@Composable
private fun RoundControl(
    colors: VoiceKeyboardColors,
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(colors.keyFill)
            .border(1.dp, colors.hairline, CircleShape)
            .combinedClickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = description, tint = colors.ink, modifier = Modifier.size(20.dp))
    }
}

// --- Bottom utility bar ---------------------------------------------------------------------------

@Composable
private fun UtilityBar(context: Context, colors: VoiceKeyboardColors) {
    val prefs by FlorisPreferenceStore
    val editorInstance by context.editorInstance()
    val editor by editorInstance.activeInfoFlow.collectAsState()
    val languagesRaw by prefs.dictate.inputLanguages.collectAsState()
    val activeLang by prefs.dictate.activeInputLanguage.collectAsState()
    val languages = remember(languagesRaw) { DictateLanguages.parseSelection(languagesRaw) }

    val action = editor.imeOptions.action
    val isSendAction = !editor.imeOptions.flagNoEnterAction && when (action) {
        ImeOptions.Action.SEND, ImeOptions.Action.GO, ImeOptions.Action.SEARCH,
        ImeOptions.Action.DONE, ImeOptions.Action.NEXT,
        -> true
        else -> false
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Keyboard: one tap back to the previous keyboard, hold to choose any keyboard.
        val kbLabel = stringResource(R.string.arianne__voice_kb_keyboard)
        Row(
            modifier = Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.badge)
                .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = kbLabel,
                    onLongClickLabel = stringResource(R.string.arianne__voice_kb_keyboard_pick),
                    onLongClick = { FlorisImeService.showImePicker() },
                ) {
                    if (!FlorisImeService.switchToPrevInputMethod()) {
                        FlorisImeService.showImePicker()
                    }
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Keyboard,
                contentDescription = null,
                tint = colors.iconAccent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = kbLabel,
                color = colors.ink,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }

        Spacer(Modifier.weight(1f))

        // Language chip: shows the dictation language, tap cycles through the configured ones.
        if (languages.isNotEmpty()) {
            val code = when {
                activeLang == DictateLanguages.DETECT -> stringResource(R.string.arianne__voice_kb_lang_auto)
                else -> activeLang.substringBefore('-').uppercase()
            }
            val langDesc = stringResource(R.string.arianne__voice_kb_language)
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .widthIn(min = 42.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(colors.keyFill)
                    .border(1.dp, colors.hairline, RoundedCornerShape(19.dp))
                    .combinedClickable(
                        enabled = languages.size > 1,
                        role = Role.Button,
                        onClickLabel = langDesc,
                    ) { DictateController.cycleLanguage() }
                    .padding(horizontal = 10.dp)
                    .semantics { contentDescription = langDesc },
                contentAlignment = Alignment.Center,
            ) {
                Text(text = code, color = colors.ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Settings.
        UtilityKey(
            colors = colors,
            description = stringResource(R.string.arianne__voice_kb_settings),
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("ui://florisboard/settings/dictate"),
                            context,
                            FlorisAppActivity::class.java,
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            .addCategory(Intent.CATEGORY_BROWSABLE),
                    )
                }
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arianne_menu_settings),
                contentDescription = null,
                tint = colors.ink,
                modifier = Modifier.size(20.dp),
            )
        }

        // Backspace: tap deletes one character, hold repeats.
        val backspaceDesc = stringResource(R.string.arianne__voice_kb_backspace)
        Box(
            modifier = Modifier
                .size(width = 46.dp, height = 32.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(colors.keyFill)
                .border(1.dp, colors.hairline, RoundedCornerShape(19.dp))
                .pointerInput(editorInstance) {
                    awaitEachGesture {
                        awaitFirstDown()
                        editorInstance.deleteBackwards(OperationUnit.CHARACTERS)
                        val released = withTimeoutOrNull(380) { waitForUpOrCancellation() }
                        if (released == null) {
                            while (true) {
                                editorInstance.deleteBackwards(OperationUnit.CHARACTERS)
                                val up = withTimeoutOrNull(55) { waitForUpOrCancellation() }
                                if (up != null) break
                            }
                        }
                    }
                }
                .semantics {
                    role = Role.Button
                    contentDescription = backspaceDesc
                    onClick {
                        editorInstance.deleteBackwards(OperationUnit.CHARACTERS)
                        true
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = null,
                tint = colors.ink,
                modifier = Modifier.size(20.dp),
            )
        }

        // Enter / Send.
        val enterDesc = stringResource(
            if (action == ImeOptions.Action.SEND && isSendAction) R.string.arianne__voice_kb_send
            else R.string.arianne__voice_kb_enter,
        )
        Box(
            modifier = Modifier
                .size(width = 54.dp, height = 32.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(colors.accent)
                .combinedClickable(role = Role.Button, onClickLabel = enterDesc) {
                    val info = editorInstance.activeInfo
                    val a = info.imeOptions.action
                    if (!info.imeOptions.flagNoEnterAction && (
                            a == ImeOptions.Action.DONE || a == ImeOptions.Action.GO ||
                                a == ImeOptions.Action.NEXT || a == ImeOptions.Action.PREVIOUS ||
                                a == ImeOptions.Action.SEARCH || a == ImeOptions.Action.SEND
                            )
                    ) {
                        editorInstance.performEnterAction(a)
                    } else {
                        editorInstance.performEnter()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isSendAction && action == ImeOptions.Action.SEND) {
                    Icons.AutoMirrored.Filled.Send
                } else {
                    Icons.AutoMirrored.Filled.KeyboardReturn
                },
                contentDescription = enterDesc,
                tint = colors.onAccent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun UtilityKey(
    colors: VoiceKeyboardColors,
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 42.dp, height = 32.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(colors.keyFill)
            .border(1.dp, colors.hairline, RoundedCornerShape(19.dp))
            .combinedClickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
