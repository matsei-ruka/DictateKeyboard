package dev.patrickgold.florisboard.app.settings.dictate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.dictate.arianne.AriannePrefs
import dev.patrickgold.florisboard.dictate.arianne.VoiceSnippet
import dev.patrickgold.florisboard.dictate.arianne.VoiceSnippets
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.jetpref.datastore.model.collectAsState
import kotlinx.coroutines.launch
import org.florisboard.lib.compose.stringRes

@Composable
fun ArianneSnippetsScreen() = FlorisScreen {
    title = stringRes(R.string.arianne__snippets_title)
    previewFieldVisible = false
    iconSpaceReserved = false

    val prefs by FlorisPreferenceStore
    val scope = rememberCoroutineScope()
    val raw by prefs.dictate.arianneVoiceSnippets.collectAsState()
    val snippets = remember(raw) { VoiceSnippets.parse(raw) }

    var triggerDraft by rememberSaveable { mutableStateOf("") }
    var expansionDraft by rememberSaveable { mutableStateOf("") }

    fun save(next: List<VoiceSnippet>) {
        scope.launch { AriannePrefs.saveVoiceSnippets(prefs, next) }
    }

    content {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringRes(R.string.arianne__snippets_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = triggerDraft,
                onValueChange = { triggerDraft = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringRes(R.string.arianne__snippets_trigger_hint)) },
            )
            OutlinedTextField(
                value = expansionDraft,
                onValueChange = { expansionDraft = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringRes(R.string.arianne__snippets_expansion_hint)) },
            )
            Button(
                enabled = triggerDraft.isNotBlank() && expansionDraft.isNotBlank(),
                onClick = {
                    val cleanedTrigger = triggerDraft.trim()
                    val cleanedExp = expansionDraft.trim()
                    val updated = snippets.filterNot { it.trigger.equals(cleanedTrigger, ignoreCase = true) } +
                        VoiceSnippet(cleanedTrigger, cleanedExp)
                    save(updated)
                    triggerDraft = ""
                    expansionDraft = ""
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(" " + stringRes(R.string.dictate__dictionary_add))
            }

            if (snippets.isEmpty()) {
                Text(
                    text = stringRes(R.string.arianne__snippets_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                for (item in snippets) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.trigger, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = item.expansion,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = {
                                save(snippets.filterNot { it.trigger.equals(item.trigger, ignoreCase = true) })
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = null)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
