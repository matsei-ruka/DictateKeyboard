/*
 * Copyright (C) 2026 Matsei Ruka (Dictate Voice spinoff)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.app.settings.dictate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import dev.patrickgold.florisboard.dictate.arianne.DictionaryBackup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.app.LocalNavController
import dev.patrickgold.florisboard.app.Routes
import dev.patrickgold.florisboard.dictate.data.mappings.DictateMappings
import dev.patrickgold.florisboard.dictate.data.prompts.CustomWordList
import dev.patrickgold.florisboard.dictate.data.prompts.DictatePromptDefaults
import dev.patrickgold.florisboard.dictate.dictionary.CustomDictionary
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.jetpref.datastore.model.collectAsState
import dev.patrickgold.jetpref.datastore.ui.Preference
import dev.patrickgold.jetpref.datastore.ui.PreferenceGroup
import kotlinx.coroutines.launch
import org.florisboard.lib.compose.stringRes

/**
 * Dictate Voice: the custom dictionary in one place. Names and jargon the speech model gets wrong
 * (BNESIM, Omnisage) go in as plain words; "bnesin -> BNESIM" adds a replacement for a wrong hearing.
 *
 * It edits the two lists Dictate already has — the custom words (sent with every transcription) and the
 * find-and-replace rules (applied to the finished text) — so nothing is stored twice. The longer editors
 * (file import and export, per-rule options) stay one tap away.
 */
@Composable
fun DictateDictionaryScreen() = FlorisScreen {
    title = stringRes(R.string.dictate__dictionary_title)
    previewFieldVisible = false
    iconSpaceReserved = true

    val prefs by FlorisPreferenceStore
    val scope = rememberCoroutineScope()
    val rawWords by prefs.dictate.customWords.collectAsState()
    val mappings by prefs.dictate.customMappings.collectAsState()
    val words = remember(rawWords) { CustomWordList.parse(rawWords) }
    var draft by rememberSaveable { mutableStateOf("") }

    fun saveWords(updated: List<String>) {
        scope.launch { prefs.dictate.customWords.set(updated.joinToString("\n")) }
    }

    fun addDraft() {
        val entry = CustomDictionary.parseEntry(draft) ?: return
        when (entry) {
            is CustomDictionary.Entry.Term ->
                saveWords(CustomDictionary.distinctTerms(words + entry.word))
            is CustomDictionary.Entry.Replacement -> {
                val rule = DictateMappings.Mapping(from = entry.from, to = entry.to)
                scope.launch {
                    val rules = mappings.items.filterNot { it.from.equals(entry.from, ignoreCase = true) } + rule
                    prefs.dictate.customMappings.set(DictateMappings(rules))
                }
                // The right form is a word the speech model should hear about too.
                saveWords(CustomDictionary.distinctTerms(words + entry.to))
            }
        }
        draft = ""
    }

    content {
        val navController = LocalNavController.current
        val context = LocalContext.current

        val exportLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("text/plain"),
        ) { uri ->
            if (uri != null) {
                runCatching {
                    val payload = DictionaryBackup.exportText(
                        words = words,
                        rules = mappings.items.map { it.from to it.to },
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(context, context.getString(R.string.arianne__dict_exported), Toast.LENGTH_SHORT).show()
                }
            }
        }
        val importLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        .orEmpty()
                    val parsed = DictionaryBackup.importContent(raw)
                    val mergedWords = DictionaryBackup.mergeWords(words, parsed.words)
                    val mergedRules = DictionaryBackup.mergeRules(
                        mappings.items.map { it.from to it.to },
                        parsed.rules,
                    )
                    scope.launch {
                        prefs.dictate.customWords.set(mergedWords.joinToString("\n"))
                        prefs.dictate.customMappings.set(
                            DictateMappings(mergedRules.map { DictateMappings.Mapping(from = it.first, to = it.second) }),
                        )
                    }
                    val msg = context.getString(R.string.arianne__dict_imported)
                        .replace("{words}", parsed.words.size.toString())
                        .replace("{rules}", parsed.rules.size.toString())
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { exportLauncher.launch("arianne-dictionary.txt") },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.FileUpload, contentDescription = null)
                Text(" " + stringRes(R.string.arianne__dict_export))
            }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("text/*", "application/json", "*/*")) },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = null)
                Text(" " + stringRes(R.string.arianne__dict_import))
            }
        }

        Text(
            text = stringRes(R.string.dictate__dictionary_intro),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text(stringRes(R.string.dictate__dictionary_add_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addDraft() }),
            )
            Button(onClick = { addDraft() }, enabled = draft.isNotBlank()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(stringRes(R.string.dictate__dictionary_add))
            }
        }

        PreferenceGroup(title = stringRes(R.string.dictate__dictionary_words_group)) {
            if (words.isEmpty()) {
                Preference(
                    icon = Icons.Default.Edit,
                    title = stringRes(R.string.dictate__dictionary_words_empty),
                    onClick = {},
                )
            }
            words.forEachIndexed { index, word ->
                Preference(
                    icon = Icons.Default.Edit,
                    title = word,
                    onClick = {},
                    trailing = {
                        IconButton(onClick = { saveWords(words.filterIndexed { i, _ -> i != index }) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringRes(R.string.dictate__dictionary_delete),
                            )
                        }
                    },
                )
            }
        }

        PreferenceGroup(title = stringRes(R.string.dictate__dictionary_rules_group)) {
            if (mappings.items.isEmpty()) {
                Preference(
                    icon = Icons.Default.SwapHoriz,
                    title = stringRes(R.string.dictate__dictionary_rules_empty),
                    onClick = {},
                )
            }
            mappings.items.forEachIndexed { index, rule ->
                Preference(
                    icon = Icons.Default.SwapHoriz,
                    title = "${rule.from}  \u2192  ${rule.to.ifBlank { "\u2205" }}",
                    onClick = {},
                    trailing = {
                        IconButton(onClick = {
                            scope.launch { prefs.dictate.customMappings.set(mappings.removeAt(index)) }
                        }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringRes(R.string.dictate__dictionary_delete),
                            )
                        }
                    },
                )
            }
        }

        PreferenceGroup(title = stringRes(R.string.dictate__dictionary_advanced_group)) {
            val activeLang by prefs.dictate.activeInputLanguage.collectAsState()
            PromptSelectionPreference(
                pref = prefs.dictate.stylePromptSelection,
                icon = Icons.Default.Spellcheck,
                title = stringRes(R.string.dictate__style_prompt_title),
                entries = promptSelectionEntries(),
                infoTitle = stringRes(R.string.dictate__style_prompt_info_title),
                infoDescription = stringRes(R.string.dictate__style_prompt_info_description),
                infoPromptText = DictatePromptDefaults.punctuationPromptFor(activeLang)
                    ?: stringRes(R.string.dictate__style_prompt_info_none),
                customPref = prefs.dictate.stylePromptCustom,
                customPlaceholder = stringRes(R.string.dictate__style_prompt_custom_placeholder),
            )
            CustomWordsSection(prefs.dictate.customWords)
            Preference(
                icon = Icons.Default.SwapHoriz,
                title = stringRes(R.string.dictate__mappings_title),
                summary = stringRes(R.string.dictate__mappings_entry_summary),
                onClick = { navController.navigate(Routes.Settings.DictateMappings) },
            )
        }
    }
}
