/*
 * Copyright (C) 2026 Matsei Ruka (Arianne)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.dictate.importer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.lib.FlorisLocale
import dev.patrickgold.florisboard.app.apptheme.LocalAriannePillTheme
import dev.patrickgold.florisboard.app.apptheme.arianneBadgeFill
import dev.patrickgold.florisboard.app.apptheme.arianneIconAccent
import dev.patrickgold.florisboard.app.settings.dictate.ArianneMedallionIcon
import dev.patrickgold.florisboard.app.settings.dictate.AudioPlaybackRow
import dev.patrickgold.florisboard.app.settings.dictate.rememberAudioPlayer
import dev.patrickgold.florisboard.dictate.DictateLanguages
import dev.patrickgold.florisboard.dictate.arianne.KaraokeWordTiming
import dev.patrickgold.florisboard.dictate.arianne.ScreenPromptBuilder
import dev.patrickgold.florisboard.dictate.customWordList
import dev.patrickgold.florisboard.dictate.data.history.DictateHistorySource
import dev.patrickgold.florisboard.dictate.data.history.DictateHistoryStore
import dev.patrickgold.florisboard.dictate.data.prompts.PromptModel
import dev.patrickgold.florisboard.dictate.data.prompts.PromptsDatabaseHelper
import dev.patrickgold.florisboard.dictate.data.prompts.snippetBody
import dev.patrickgold.florisboard.dictate.dictateProxyConfig
import dev.patrickgold.florisboard.dictate.dictionary.CustomDictionary
import dev.patrickgold.florisboard.dictate.overlay.AriannePromptMenuUi
import dev.patrickgold.florisboard.dictate.provider.ChatRequest
import dev.patrickgold.florisboard.dictate.data.prompts.DictatePromptDefaults
import dev.patrickgold.florisboard.dictate.provider.OpenAiCompatibleClient
import dev.patrickgold.florisboard.dictate.provider.ProviderRegistry
import dev.patrickgold.florisboard.dictate.provider.RewordingBlocker
import dev.patrickgold.florisboard.dictate.provider.TranscriptionApi
import dev.patrickgold.florisboard.dictate.provider.chatModelFor
import dev.patrickgold.florisboard.dictate.provider.rewordingBlocker
import dev.patrickgold.florisboard.dictate.provider.rewordingKeyFor
import dev.patrickgold.florisboard.dictate.rewordingReasoningWire
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.florisboard.lib.compose.stringRes
import java.io.File
import java.util.Locale

/**
 * A voice message shared to Arianne, shown as a small chat: the received voice note as an incoming
 * bubble with its full transcript, and underneath the reply Arianne drafts for it — directly, or
 * steered by a saved prompt or a typed/dictated instruction.
 *
 * Transcription reuses the existing import pipeline ([ImportTranscriber]); replies go through the
 * configured rewording provider with [ScreenPromptBuilder.buildVoiceNoteReplyPrompt].
 */
@Composable
fun ArianneVoiceNoteScreen(uris: List<Uri>, onClose: () -> Unit) {
    val context = LocalContext.current
    val prefs by FlorisPreferenceStore
    val scope = rememberCoroutineScope()
    val theme = LocalAriannePillTheme.current

    var audio by remember { mutableStateOf<File?>(null) }
    var info by remember { mutableStateOf<SharedFileInfo?>(null) }
    var transcript by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var progress by remember { mutableStateOf(ImportProgress(ImportStage.COPY)) }
    var fromVideo by remember { mutableStateOf(false) }
    var providerLabel by remember { mutableStateOf("") }
    var onDeviceProvider by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var needsKey by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    val language = remember {
        DictateLanguages.forImport(prefs.dictate.importLanguage.get(), prefs.dictate.activeInputLanguage.get())
    }

    var prompts by remember { mutableStateOf<List<PromptModel>>(emptyList()) }
    var reply by remember { mutableStateOf("") }
    var replyBusy by remember { mutableStateOf(false) }
    var replyError by remember { mutableStateOf<String?>(null) }
    var replyJob by remember { mutableStateOf<Job?>(null) }
    var instruction by remember { mutableStateOf("") }
    var llmReady by remember { mutableStateOf(false) }
    var autoDraftTried by remember { mutableStateOf(false) }

    // Auto-translation of the transcript into the user's default language (only shown when different).
    var translation by remember { mutableStateOf<String?>(null) }
    var translating by remember { mutableStateOf(false) }
    var translationJob by remember { mutableStateOf<Job?>(null) }
    val defaultLanguage = remember {
        val tag = prefs.other.settingsLanguage.get().trim()
        val parsed = if (tag.isNotEmpty() && !tag.equals("auto", ignoreCase = true)) {
            runCatching { FlorisLocale.fromTag(tag).base }.getOrNull()
        } else {
            null
        }
        (parsed?.takeIf { it.language.isNotBlank() } ?: Locale.getDefault()).let {
            if (it.language.isBlank()) Locale.ENGLISH else it
        }
    }
    val targetLanguageEnglish = remember(defaultLanguage) {
        defaultLanguage.getDisplayLanguage(Locale.ENGLISH).replaceFirstChar { it.titlecase(Locale.ENGLISH) }
            .ifBlank { "English" }
    }
    val targetLanguageLocal = remember(defaultLanguage) {
        defaultLanguage.getDisplayLanguage(defaultLanguage).replaceFirstChar { it.titlecase(defaultLanguage) }
            .ifBlank { targetLanguageEnglish }
    }

    val skipped = (uris.size - 1).coerceAtLeast(0)

    fun report(update: ImportProgress) {
        scope.launch { progress = update }
    }

    fun refreshProvider() {
        val account = ImportTranscriber.accountFor(prefs)
        val preset = ImportTranscriber.presetFor(account)
        providerLabel = account.displayName.ifBlank { preset.displayName }
        onDeviceProvider = preset.transcriptionApi == TranscriptionApi.LOCAL_ONDEVICE
    }

    fun rewordingAvailable(): Boolean {
        val accounts = prefs.dictate.providerAccounts.get()
        val account = accounts.getOrEmpty(prefs.dictate.rewordingProviderId.get())
        val preset = when {
            account.isCustom -> ProviderRegistry.custom(account.customBaseUrl, realtime = account.customRealtime)
            else -> ProviderRegistry.byId(account.providerId) ?: ProviderRegistry.OPENAI
        }
        val key = rewordingKeyFor(account, accounts.getOrEmpty(prefs.dictate.transcriptionProviderId.get()))
        return rewordingBlocker(account, preset, key) == null
    }

    /** Runs [prompt] on the rewording provider and returns the cleaned reply text. */
    suspend fun askLlm(prompt: String): String = withContext(Dispatchers.IO) {
        val accounts = prefs.dictate.providerAccounts.get()
        val account = accounts.getOrEmpty(prefs.dictate.rewordingProviderId.get())
        val preset = when {
            account.isCustom -> ProviderRegistry.custom(account.customBaseUrl, realtime = account.customRealtime)
            else -> ProviderRegistry.byId(account.providerId) ?: ProviderRegistry.OPENAI
        }
        val apiKey = rewordingKeyFor(account, accounts.getOrEmpty(prefs.dictate.transcriptionProviderId.get()))
        when (rewordingBlocker(account, preset, apiKey)) {
            RewordingBlocker.NO_KEY -> throw IllegalStateException(context.getString(R.string.dictate__error_no_api_key))
            RewordingBlocker.NO_MODEL -> throw IllegalStateException(
                context.getString(R.string.dictate__error_no_rewording_model, account.displayName.ifBlank { preset.displayName }),
            )
            null -> Unit
        }
        val client = OpenAiCompatibleClient.from(
            preset,
            apiKey,
            baseUrlOverride = if (account.isCustom || preset.allowsCustomBaseUrl) {
                account.customBaseUrl.takeIf { it.isNotBlank() }
            } else null,
            proxy = prefs.dictate.dictateProxyConfig(),
            trustUserCerts = account.trustUserCerts,
            clientCertAlias = account.clientCertAlias,
            timeoutSeconds = prefs.dictate.requestTimeout.get().toLong(),
        )
        val model = chatModelFor(account, preset)
        val effort = rewordingReasoningWire(account, preset, model)
        val raw = client.complete(ChatRequest.ofUser(model, prompt, reasoningEffort = effort)).text
        val terms = customWordList(prefs)
        CustomDictionary.normalizeCasing(
            ScreenPromptBuilder.cleanReplyOutput(DictatePromptDefaults.stripTextTags(raw).trim()),
            terms,
        )
    }

    fun generate(build: () -> String) {
        replyJob?.cancel()
        replyError = null
        replyBusy = true
        replyJob = scope.launch {
            val self = coroutineContext[Job]
            try {
                val result = askLlm(build())
                if (result.isNotBlank()) reply = result
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                replyError = e.message ?: context.getString(R.string.dictate__notice_rewording_failed)
            } finally {
                if (replyJob === self) replyBusy = false
            }
        }
    }

    fun directReply(userInstruction: String? = null) {
        val t = transcript
        if (t.isBlank()) return
        val terms = customWordList(prefs)
        generate { ScreenPromptBuilder.buildVoiceNoteReplyPrompt(t, instruction = userInstruction, customTerms = terms) }
    }

    /**
     * Asks the rewording provider whether the transcript is already in the user's default language and,
     * if not, for its translation. Runs alongside the automatic reply draft; any failure is silent so
     * it never affects the transcript or the reply.
     */
    fun translateIfNeeded() {
        val t = transcript
        if (t.isBlank()) return
        translationJob?.cancel()
        translation = null
        translating = true
        translationJob = scope.launch {
            val self = coroutineContext[Job]
            try {
                val raw = askLlm(ScreenPromptBuilder.buildVoiceNoteTranslatePrompt(t, targetLanguageEnglish))
                val parsed = ScreenPromptBuilder.parseVoiceNoteTranslationOutput(raw)
                // A "translation" identical to the transcript adds nothing; treat it as the same language.
                translation = parsed?.takeUnless { it.trim().equals(t.trim(), ignoreCase = true) }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                translation = null
            } finally {
                if (translationJob === self) translating = false
            }
        }
    }

    fun applySavedPrompt(prompt: PromptModel) {
        val body = prompt.prompt?.takeIf { it.isNotBlank() } ?: return
        val t = transcript
        if (t.isBlank()) return
        val draft = reply
        if (draft.isNotBlank()) {
            generate { ScreenPromptBuilder.buildVoiceNoteReplyRewritePrompt(draft, body, t) }
        } else {
            // No reply yet: draft one that follows the chosen prompt.
            val terms = customWordList(prefs)
            generate { ScreenPromptBuilder.buildVoiceNoteReplyPrompt(t, instruction = body, customTerms = terms) }
        }
    }

    fun run() {
        val file = audio ?: return
        job?.cancel()
        replyJob?.cancel()
        error = null
        needsKey = false
        transcript = ""
        reply = ""
        replyError = null
        replyBusy = false
        autoDraftTried = false
        translationJob?.cancel()
        translation = null
        translating = false
        val lang = language
        val account = ImportTranscriber.accountFor(prefs)
        refreshProvider()
        if (account.apiKey.isBlank() && account.requiresCredential) {
            busy = false
            needsKey = true
            error = context.getString(R.string.dictate__error_no_api_key)
            return
        }
        busy = true
        progress = ImportProgress(
            if (ImportTranscriber.preparesFor(file, account.providerId, onDeviceProvider)) {
                ImportStage.PREPARE
            } else if (onDeviceProvider) {
                ImportStage.TRANSCRIBE
            } else {
                ImportStage.UPLOAD
            },
        )
        job = scope.launch {
            val self = coroutineContext[Job]
            try {
                val result = ImportTranscriber.transcribe(context, prefs, file, lang) { report(it) }
                progress = ImportProgress(ImportStage.FINISH)
                withContext(Dispatchers.IO) {
                    if (prefs.dictate.historyEnabled.get()) runCatching {
                        val acc = ImportTranscriber.accountFor(prefs)
                        val preset = ImportTranscriber.presetFor(acc)
                        DictateHistoryStore.record(
                            context = context,
                            prefs = prefs,
                            text = result,
                            providerId = acc.providerId,
                            providerName = acc.displayName.ifBlank { preset.displayName },
                            model = acc.transcriptionModel.ifBlank { preset.defaultTranscriptionModel ?: "" },
                            language = lang.takeIf { it != DictateLanguages.DETECT } ?: "",
                            durationSecs = info?.durationSecs ?: 0L,
                            source = DictateHistorySource.IMPORT,
                            reworded = false,
                            audioFile = file,
                        )
                    }
                }
                transcript = result
            } catch (c: CancellationException) {
                throw c
            } catch (e: ImportTranscriber.NoSpeechException) {
                error = context.getString(R.string.dictate__no_speech_detected)
            } catch (e: Exception) {
                error = e.message ?: context.getString(R.string.dictate__file_read_error)
            } finally {
                if (job === self) busy = false
            }
        }
    }

    LaunchedEffect(uris) {
        val uri = uris.firstOrNull()
        if (uri == null) {
            busy = false
            error = context.getString(R.string.dictate__import_no_file)
            return@LaunchedEffect
        }
        val header = withContext(Dispatchers.IO) { readSharedFileHeader(context, uri) }
        refreshProvider()
        fromVideo = ImportStages.looksLikeVideo(header.displayName)
        progress = ImportProgress(ImportStage.COPY, fraction = 0f)
        val copied = withContext(Dispatchers.IO) {
            copySharedFile(context, uri, header) { moved, total ->
                report(
                    ImportProgress(
                        stage = ImportStage.COPY,
                        fraction = if (total > 0L) (moved.toFloat() / total).coerceIn(0f, 1f) else null,
                    ),
                )
            }
        }
        if (copied == null) {
            busy = false
            error = context.getString(R.string.dictate__file_read_error)
            return@LaunchedEffect
        }
        if (!copied.second.hasAudio) {
            copied.first.delete()
            busy = false
            error = context.getString(R.string.dictate__import_not_audio)
            return@LaunchedEffect
        }
        audio = copied.first
        info = copied.second
        prompts = withContext(Dispatchers.IO) {
            PromptsDatabaseHelper.getInstance(context).getAll().filter { it.snippetBody() == null }
        }
        llmReady = rewordingAvailable()
        run()
    }

    // Direct auto-draft as soon as the transcript is there, when a rewording provider is configured.
    LaunchedEffect(transcript, busy) {
        if (!busy && transcript.isNotBlank() && !autoDraftTried) {
            autoDraftTried = true
            llmReady = rewordingAvailable()
            if (llmReady) {
                directReply()
                translateIfNeeded()
            }
        }
    }

    val player = rememberAudioPlayer(audio?.absolutePath, preload = true) {
        Toast.makeText(context, R.string.dictate__history_audio_missing, Toast.LENGTH_SHORT).show()
    }

    val surface = MaterialTheme.colorScheme.surfaceContainer
    val border = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding(),
    ) {
        // Top bar: medallion + Arianne + close.
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArianneMedallionIcon(size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Arianne",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = stringRes(R.string.dictate__pill_close), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            // ---- Incoming voice message bubble ----
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                val shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .clip(shape)
                        .background(surface)
                        .border(BorderStroke(1.dp, border), shape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlyphBadge(R.drawable.ic_arianne_menu_live, size = 26.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringRes(R.string.arianne__voice_note_label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = arianneIconAccent(theme),
                        )
                        val meta = buildList {
                            info?.durationSecs?.takeIf { it > 0 }?.let { add(formatSecs(it)) }
                            info?.displayName?.takeIf { it.isNotBlank() }?.let { add(it) }
                        }.joinToString(" · ")
                        if (meta.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    when {
                        transcript.isNotEmpty() -> {
                            // Karaoke: poll the playhead faster than the player's own 120 ms tick while playing.
                            LaunchedEffect(player.playing) {
                                while (player.playing) {
                                    player.poll()
                                    delay(55)
                                }
                            }
                            val karaokeDurationMs = if (player.durationMs > 0) {
                                player.durationMs.toLong()
                            } else {
                                (info?.durationSecs ?: 0L) * 1000L
                            }
                            val karaokeWords = remember(transcript, karaokeDurationMs) {
                                KaraokeWordTiming.mapWordTimings(transcript, karaokeDurationMs)
                            }
                            if (player.playing && karaokeWords.isNotEmpty()) {
                                KaraokeTranscript(
                                    transcript = transcript,
                                    words = karaokeWords,
                                    positionMs = player.positionMs.toLong(),
                                    onWordTap = { index ->
                                        val d = player.durationMs
                                        if (d > 0) player.seekTo(karaokeWords[index].startMs.toFloat() / d)
                                    },
                                )
                            } else {
                                SelectionContainer {
                                    Text(
                                        text = transcript,
                                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (translating) {
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 1.5.dp,
                                        color = arianneIconAccent(theme),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringRes(R.string.arianne__voice_note_translating),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            val translated = translation
                            if (!translated.isNullOrBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(border.copy(alpha = 0.8f)),
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        painterResource(R.drawable.ic_arianne_menu_translate),
                                        contentDescription = null,
                                        tint = arianneIconAccent(theme),
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringRes(R.string.arianne__voice_note_translated_to, "language" to targetLanguageLocal),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = arianneIconAccent(theme),
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                SelectionContainer {
                                    Text(
                                        text = translated,
                                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (audio != null) {
                                AudioPlaybackRow(player)
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                TextButton(onClick = {
                                    copyText(context, transcript)
                                    Toast.makeText(context, R.string.arianne__voice_note_transcript_copied, Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringRes(R.string.arianne__voice_note_copy_transcript))
                                }
                                if (!translated.isNullOrBlank()) {
                                    TextButton(onClick = {
                                        copyText(context, translated)
                                        Toast.makeText(context, R.string.arianne__voice_note_translation_copied, Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(painterResource(R.drawable.ic_arianne_menu_translate), contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringRes(R.string.arianne__voice_note_copy_translation))
                                    }
                                }
                            }
                        }
                        error != null -> {
                            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (audio != null) {
                                    OutlinedButton(onClick = { run() }) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringRes(R.string.dictate__import_retry))
                                    }
                                }
                                if (needsKey) {
                                    Button(onClick = { openProviders(context) }) {
                                        Text(stringRes(R.string.dictate__action_settings))
                                    }
                                }
                            }
                        }
                        else -> {
                            ShimmerLines()
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (busy) stringRes(R.string.arianne__voice_note_transcribing) else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val line = importStatusLine(progress, fromVideo, providerLabel, onDeviceProvider)
                            if (line.isNotBlank()) {
                                Text(line, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(8.dp))
                            val fraction = progress.fraction
                            if (fraction != null) {
                                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(), color = accent)
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = accent)
                            }
                        }
                    }
                }
            }
            if (skipped > 0) {
                Text(
                    text = stringRes(R.string.arianne__voice_note_skipped).replace("{n}", skipped.toString()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                )
            }

            if (transcript.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                // ---- Reply draft (outgoing) ----
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 6.dp, bottomStart = 20.dp)
                    val wash = accent.copy(alpha = if (theme.isDark) 0.16f else 0.10f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .clip(shape)
                            .background(wash)
                            .border(BorderStroke(1.dp, accent.copy(alpha = 0.45f)), shape)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlyphBadge(R.drawable.ic_arianne_menu_reply, size = 26.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringRes(R.string.arianne__voice_note_reply_label),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = arianneIconAccent(theme),
                                modifier = Modifier.weight(1f),
                            )
                            if (replyBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (replyBusy && reply.isEmpty()) {
                            Text(
                                text = stringRes(R.string.arianne__status_drafting_reply),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            ShimmerLines()
                        } else {
                            BasicTextField(
                                value = reply,
                                onValueChange = { reply = it },
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 16.sp,
                                    lineHeight = 24.sp,
                                ),
                                cursorBrush = SolidColor(accent),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                decorationBox = { inner ->
                                    Box {
                                        if (reply.isEmpty()) {
                                            Text(
                                                text = stringRes(
                                                    if (llmReady) R.string.arianne__voice_note_reply_placeholder
                                                    else R.string.arianne__voice_note_reply_no_llm,
                                                ),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )
                            if (replyBusy) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = stringRes(R.string.arianne__status_drafting_reply),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        replyError?.let {
                            Spacer(Modifier.height(6.dp))
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        if (reply.isEmpty() && !replyBusy) {
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { directReply() }, enabled = !replyBusy) {
                                Icon(painterResource(R.drawable.ic_arianne_menu_spark), contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringRes(R.string.arianne__voice_note_draft_reply))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                // ---- Prompt chips ----
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PromptChip(
                        label = stringRes(R.string.arianne__voice_note_direct_reply),
                        icon = R.drawable.ic_arianne_menu_reply,
                        strong = true,
                        enabled = !replyBusy,
                    ) { directReply() }
                    prompts.forEach { p ->
                        PromptChip(
                            label = p.name?.takeIf { it.isNotBlank() } ?: p.prompt.orEmpty().take(24),
                            icon = AriannePromptMenuUi.glyphFor(p).res,
                            enabled = !replyBusy,
                        ) { applySavedPrompt(p) }
                    }
                }

                Spacer(Modifier.height(10.dp))
                // ---- Custom instruction bar ----
                val barShape = RoundedCornerShape(22.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(barShape)
                        .background(surface)
                        .border(BorderStroke(1.dp, border), barShape)
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    fun sendInstruction() {
                        val text = instruction.trim()
                        if (text.isEmpty() || replyBusy) return
                        directReply(text)
                        instruction = ""
                    }
                    BasicTextField(
                        value = instruction,
                        onValueChange = { instruction = it },
                        singleLine = false,
                        maxLines = 3,
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendInstruction() }),
                        modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                        decorationBox = { inner ->
                            Box {
                                if (instruction.isEmpty()) {
                                    Text(
                                        text = stringRes(R.string.arianne__voice_note_instruction_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    IconButton(onClick = { sendInstruction() }, enabled = instruction.isNotBlank() && !replyBusy) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (instruction.isNotBlank()) accent else arianneBadgeFill(theme)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_arianne_menu_spark),
                                contentDescription = stringRes(R.string.arianne__voice_note_instruction_send),
                                tint = if (instruction.isNotBlank()) MaterialTheme.colorScheme.onPrimary else arianneIconAccent(theme),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                // ---- Reply actions ----
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { shareTextOut(context, reply) },
                        enabled = reply.isNotBlank(),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringRes(R.string.arianne__voice_note_share_reply))
                    }
                    Button(
                        onClick = {
                            copyText(context, reply)
                            Toast.makeText(context, R.string.arianne__voice_note_reply_copied, Toast.LENGTH_SHORT).show()
                        },
                        enabled = reply.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringRes(R.string.arianne__voice_note_copy_reply))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}


/**
 * The transcript while the voice message plays: the word being spoken is highlighted in the theme
 * accent, words already spoken stay in full colour and upcoming words are softened. Tapping a word
 * seeks playback to where that word starts.
 */
@Composable
private fun KaraokeTranscript(
    transcript: String,
    words: List<dev.patrickgold.florisboard.dictate.arianne.KaraokeWord>,
    positionMs: Long,
    onWordTap: (Int) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val active = KaraokeWordTiming.activeWordIndex(words, positionMs)
    val annotated = remember(transcript, words, active, accent, onSurface) {
        buildAnnotatedString {
            append(transcript)
            val upcoming = SpanStyle(color = onSurface.copy(alpha = 0.60f))
            val spoken = SpanStyle(color = onSurface)
            // Whitespace takes the colour of the word before it.
            var cursor = 0
            words.forEachIndexed { i, w ->
                if (w.start > cursor) addStyle(if (i <= active) spoken else upcoming, cursor, w.start)
                when {
                    i == active -> addStyle(
                        SpanStyle(
                            color = accent,
                            background = accent.copy(alpha = 0.22f),
                            fontWeight = FontWeight.SemiBold,
                        ),
                        w.start,
                        w.end,
                    )
                    i < active -> addStyle(spoken, w.start, w.end)
                    else -> addStyle(upcoming, w.start, w.end)
                }
                cursor = w.end
            }
            if (cursor < transcript.length) addStyle(if (words.lastIndex <= active) spoken else upcoming, cursor, transcript.length)
        }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val currentTap by androidx.compose.runtime.rememberUpdatedState(onWordTap)
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
        color = onSurface,
        onTextLayout = { layout = it },
        modifier = Modifier.pointerInput(words) {
            detectTapGestures { pos ->
                val result = layout ?: return@detectTapGestures
                val offset = result.getOffsetForPosition(pos)
                val index = KaraokeWordTiming.wordIndexAtOffset(words, offset)
                if (index >= 0) currentTap(index)
            }
        },
    )
}

@Composable
private fun GlyphBadge(icon: Int, size: androidx.compose.ui.unit.Dp) {
    val theme = LocalAriannePillTheme.current
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size / 3))
            .background(arianneBadgeFill(theme)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = arianneIconAccent(theme),
            modifier = Modifier.size(size * 0.58f),
        )
    }
}

@Composable
private fun PromptChip(label: String, icon: Int, strong: Boolean = false, enabled: Boolean, onClick: () -> Unit) {
    val theme = LocalAriannePillTheme.current
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(shape)
            .background(if (strong) accent.copy(alpha = if (theme.isDark) 0.22f else 0.14f) else MaterialTheme.colorScheme.surfaceContainer)
            .border(BorderStroke(1.dp, if (strong) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.55f)
            .padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphBadge(icon, size = 26.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun ShimmerLines() {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shift",
    )
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val glow = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(1f, 0.92f, 0.6f).forEach { w ->
            val start = shift * 2f - 1f
            Box(
                modifier = Modifier
                    .fillMaxWidth(w)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(base, glow, base),
                            startX = start * 600f,
                            endX = (start + 1f) * 600f,
                        ),
                    ),
            )
        }
    }
}

private fun formatSecs(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%d:%02d".format(m, s)
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Arianne", text))
}

private fun shareTextOut(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun openProviders(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("ui://florisboard/settings/dictate/providers"))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
