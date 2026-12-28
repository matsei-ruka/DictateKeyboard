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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import dev.patrickgold.florisboard.BuildConfig
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.dictate.arianne.CustomPillAction
import dev.patrickgold.florisboard.dictate.arianne.PillQuickActions
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.jetpref.datastore.model.collectAsState
import dev.patrickgold.jetpref.datastore.ui.PreferenceGroup
import dev.patrickgold.jetpref.datastore.ui.SwitchPreference
import kotlinx.coroutines.launch
import org.florisboard.lib.compose.stringRes
import java.util.UUID

@Composable
fun AriannePillActionsScreen() = FlorisScreen {
    title = stringRes(if (BuildConfig.ARIANNE_LITE) R.string.arianne__lite_actions_title else R.string.arianne__pill_actions_title)
    previewFieldVisible = false
    iconSpaceReserved = false

    val prefs by FlorisPreferenceStore
    val scope = rememberCoroutineScope()
    val rawCustom by prefs.dictate.ariannePillCustomActions.collectAsState()
    val customActions = remember(rawCustom) { PillQuickActions.decodeCustomActions(rawCustom) }

    var labelDraft by rememberSaveable { mutableStateOf("") }
    var promptDraft by rememberSaveable { mutableStateOf("") }

    fun saveCustom(next: List<CustomPillAction>) {
        scope.launch {
            prefs.dictate.ariannePillCustomActions.set(PillQuickActions.encodeCustomActions(next))
        }
    }

    content {
        PreferenceGroup(title = stringRes(R.string.arianne__pill_actions_builtin)) {
            SwitchPreference(
                prefs.dictate.ariannePillFixEnabled,
                title = stringRes(R.string.dictate__pill_fix_grammar),
            )
            SwitchPreference(
                prefs.dictate.ariannePillImproveEnabled,
                title = stringRes(R.string.dictate__pill_improve_writing),
            )
            SwitchPreference(
                prefs.dictate.ariannePillFormalEnabled,
                title = stringRes(R.string.dictate__pill_make_formal),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringRes(R.string.arianne__pill_actions_custom),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )

            for (action in customActions) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(action.label, fontWeight = FontWeight.SemiBold)
                            Text(
                                action.prompt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = action.enabled,
                            onCheckedChange = { checked ->
                                saveCustom(customActions.map { if (it.id == action.id) it.copy(enabled = checked) else it })
                            },
                        )
                        IconButton(onClick = {
                            saveCustom(customActions.filterNot { it.id == action.id })
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                        }
                    }
                }
            }

            if (customActions.size < PillQuickActions.MAX_CUSTOM_ACTIONS) {
                Text(
                    text = stringRes(R.string.arianne__pill_actions_presets),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (preset in PillQuickActions.PRESETS) {
                        if (customActions.none { it.id == preset.id }) {
                            AssistChip(
                                onClick = { saveCustom(customActions + preset) },
                                label = { Text("+ ${preset.label}") },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = labelDraft,
                    onValueChange = { labelDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringRes(R.string.arianne__pill_actions_label_hint)) },
                )
                OutlinedTextField(
                    value = promptDraft,
                    onValueChange = { promptDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    label = { Text(stringRes(R.string.arianne__pill_actions_prompt_hint)) },
                )
                Button(
                    enabled = labelDraft.isNotBlank() && promptDraft.isNotBlank(),
                    onClick = {
                        saveCustom(
                            customActions + CustomPillAction(
                                id = UUID.randomUUID().toString(),
                                label = labelDraft.trim(),
                                prompt = promptDraft.trim(),
                                enabled = true,
                            ),
                        )
                        labelDraft = ""
                        promptDraft = ""
                    },
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(" " + stringRes(R.string.dictate__dictionary_add))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
