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
import androidx.compose.material3.FilterChip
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
import dev.patrickgold.florisboard.dictate.arianne.AppTone
import dev.patrickgold.florisboard.dictate.arianne.AppToneRules
import dev.patrickgold.florisboard.dictate.arianne.AriannePrefs
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.jetpref.datastore.model.collectAsState
import dev.patrickgold.jetpref.datastore.ui.SwitchPreference
import kotlinx.coroutines.launch
import org.florisboard.lib.compose.stringRes

@Composable
fun ArianneAppToneScreen() = FlorisScreen {
    title = stringRes(R.string.arianne__app_tone_title)
    previewFieldVisible = false
    iconSpaceReserved = false

    val prefs by FlorisPreferenceStore
    val scope = rememberCoroutineScope()
    val rawUserRules by prefs.dictate.arianneAppToneRules.collectAsState()
    val userRules = remember(rawUserRules) { AppToneRules.parseUserRules(rawUserRules) }
    val allRules = remember(userRules) { AppToneRules.effectiveRules(userRules) }

    var newPkg by rememberSaveable { mutableStateOf("") }
    var newTone by rememberSaveable { mutableStateOf(AppTone.FORMAL.name) }

    fun setRule(pkg: String, tone: AppTone) {
        val next = LinkedHashMap(userRules)
        next[pkg.trim()] = tone
        scope.launch { AriannePrefs.saveAppToneRules(prefs, next) }
    }

    fun removeRule(pkg: String) {
        val next = LinkedHashMap(userRules)
        next.remove(pkg)
        scope.launch { AriannePrefs.saveAppToneRules(prefs, next) }
    }

    content {
        SwitchPreference(
            prefs.dictate.arianneAppToneEnabled,
            title = stringRes(R.string.arianne__app_tone_enable),
            summary = stringRes(R.string.arianne__app_tone_summary),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = newPkg,
                onValueChange = { newPkg = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringRes(R.string.arianne__app_tone_pkg_hint)) },
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (tone in AppTone.entries) {
                    FilterChip(
                        selected = newTone == tone.name,
                        onClick = { newTone = tone.name },
                        label = { Text(tone.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    enabled = newPkg.isNotBlank(),
                    onClick = {
                        val t = AppTone.entries.firstOrNull { it.name == newTone } ?: AppTone.FORMAL
                        setRule(newPkg, t)
                        newPkg = ""
                    },
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            for ((pkg, tone) in allRules) {
                val isCustom = userRules.containsKey(pkg)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pkg,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (isCustom) "Custom · ${tone.name}" else "Default · ${tone.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilterChip(
                        selected = true,
                        onClick = {
                            val nextTone = when (tone) {
                                AppTone.FORMAL -> AppTone.CASUAL
                                AppTone.CASUAL -> AppTone.NEUTRAL
                                AppTone.NEUTRAL -> AppTone.FORMAL
                            }
                            setRule(pkg, nextTone)
                        },
                        label = { Text(tone.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                    if (isCustom) {
                        IconButton(onClick = { removeRule(pkg) }) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
