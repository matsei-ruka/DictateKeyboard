package dev.patrickgold.florisboard.app.settings.dictate

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.dictate.DictateController
import dev.patrickgold.florisboard.dictate.arianne.ArianneHistoryItem
import dev.patrickgold.florisboard.dictate.arianne.ArianneHistoryLogic
import dev.patrickgold.florisboard.dictate.arianne.AriannePrefs
import dev.patrickgold.florisboard.dictate.data.mappings.DictateMappings
import dev.patrickgold.florisboard.dictate.data.prompts.CustomWordList
import dev.patrickgold.florisboard.dictate.dictionary.CustomDictionary
import dev.patrickgold.florisboard.dictate.pill.PillRewriteAction
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.jetpref.datastore.model.collectAsState
import kotlinx.coroutines.launch
import org.florisboard.lib.compose.stringRes

@Composable
fun ArianneHistoryScreen() = FlorisScreen {
    title = stringRes(R.string.arianne__history_title)
    previewFieldVisible = false
    iconSpaceReserved = false

    val prefs by FlorisPreferenceStore
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val encoded by prefs.dictate.arianneHistoryEncoded.collectAsState()
    val items = remember(encoded) { ArianneHistoryLogic.decode(encoded) }
    var busyEntryId by remember { mutableStateOf<String?>(null) }
    var dictDialogDraft by remember { mutableStateOf<String?>(null) }

    actions {
        if (items.isNotEmpty()) {
            IconButton(onClick = { scope.launch { AriannePrefs.saveHistory(prefs, emptyList()) } }) {
                Icon(Icons.Default.DeleteSweep, contentDescription = stringRes(R.string.arianne__history_clear))
            }
        }
    }

    content {
        if (dictDialogDraft != null) {
            AlertDialog(
                onDismissRequest = { dictDialogDraft = null },
                title = { Text(stringRes(R.string.arianne__history_add_dict_title)) },
                text = {
                    OutlinedTextField(
                        value = dictDialogDraft.orEmpty(),
                        onValueChange = { dictDialogDraft = it },
                        singleLine = true,
                        label = { Text(stringRes(R.string.dictate__dictionary_add_hint)) },
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val entry = CustomDictionary.parseEntry(dictDialogDraft.orEmpty())
                        if (entry != null) {
                            scope.launch {
                                val existingWords = CustomWordList.parse(prefs.dictate.customWords.get())
                                when (entry) {
                                    is CustomDictionary.Entry.Term -> {
                                        prefs.dictate.customWords.set(
                                            CustomDictionary.distinctTerms(existingWords + entry.word).joinToString("\n"),
                                        )
                                    }
                                    is CustomDictionary.Entry.Replacement -> {
                                        val curMap = prefs.dictate.customMappings.get()
                                        val rules = curMap.items.filterNot {
                                            it.from.equals(entry.from, ignoreCase = true)
                                        } + DictateMappings.Mapping(from = entry.from, to = entry.to)
                                        prefs.dictate.customMappings.set(DictateMappings(rules))
                                        prefs.dictate.customWords.set(
                                            CustomDictionary.distinctTerms(existingWords + entry.to).joinToString("\n"),
                                        )
                                    }
                                }
                            }
                            Toast.makeText(context, context.getString(R.string.arianne__history_added_dict), Toast.LENGTH_SHORT).show()
                        }
                        dictDialogDraft = null
                    }) {
                        Text(stringRes(R.string.dictate__dictionary_add))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { dictDialogDraft = null }) {
                        Text(stringRes(R.string.action__cancel))
                    }
                },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (items.isEmpty()) {
                Text(
                    text = stringRes(R.string.arianne__history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                for (entry in items) {
                    val isBusy = busyEntryId == entry.id
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val timeStr = DateUtils.getRelativeTimeSpanString(
                                    entry.timestampMs,
                                    System.currentTimeMillis(),
                                    DateUtils.MINUTE_IN_MILLIS,
                                ).toString()
                                val pkg = entry.packageName
                                val meta = if (pkg.isNullOrBlank()) {
                                    timeStr
                                } else {
                                    "$timeStr · ${pkg.substringAfterLast('.')}"
                                }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row {
                                    IconButton(onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Arianne", entry.finalText))
                                        Toast.makeText(context, context.getString(R.string.arianne__history_copied), Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null)
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            AriannePrefs.saveHistory(prefs, ArianneHistoryLogic.remove(items, entry.id))
                                        }
                                    }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = null)
                                    }
                                }
                            }
                            Text(
                                text = entry.finalText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            if (entry.rawTranscript.isNotBlank() && entry.rawTranscript != entry.finalText) {
                                Text(
                                    text = "Raw: ${entry.rawTranscript}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val actionsList = listOf(
                                    PillRewriteAction.FIX_GRAMMAR to stringRes(R.string.dictate__pill_fix_grammar),
                                    PillRewriteAction.IMPROVE_WRITING to stringRes(R.string.dictate__pill_improve_writing),
                                    PillRewriteAction.MAKE_FORMAL to stringRes(R.string.dictate__pill_make_formal),
                                )
                                for ((action, label) in actionsList) {
                                    AssistChip(
                                        enabled = !isBusy,
                                        onClick = {
                                            busyEntryId = entry.id
                                            scope.launch {
                                                val res = DictateController.rewriteHistoryItem(context, entry, action)
                                                busyEntryId = null
                                                res.onSuccess {
                                                    Toast.makeText(context, context.getString(R.string.arianne__history_copied), Toast.LENGTH_SHORT).show()
                                                }.onFailure { err ->
                                                    Toast.makeText(context, err.message ?: "Rewrite failed", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        },
                                        label = { Text(if (isBusy) "…" else label) },
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val suggested = entry.finalText.split(" ").firstOrNull { it.length >= 3 }.orEmpty()
                                    dictDialogDraft = suggested
                                },
                            ) {
                                Text(stringRes(R.string.arianne__history_add_dict))
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
