/*
 * Copyright (C) 2026 DevEmperor (Dictate)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.app.settings.advanced

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.ime.keyboard.HardwareAppShortcuts
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.jetpref.datastore.model.collectAsState
import dev.patrickgold.jetpref.material.ui.JetPrefListItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.florisboard.lib.compose.FlorisCanvasIcon
import org.florisboard.lib.compose.florisScrollbar
import org.florisboard.lib.compose.rippleClickable
import org.florisboard.lib.compose.stringRes

/**
 * Which app each Sym + letter opens (HardwareAppShortcuts). The 26 letters are listed; tapping one opens
 * the app list for it in place, with "Remove shortcut" on top when the letter already has an app. Back
 * returns from the app list to the letters.
 */
@Composable
fun PhysicalKeyboardAppShortcutsScreen() = FlorisScreen {
    title = stringRes(R.string.physical_keyboard__app_shortcuts_assign__title)
    scrollable = false

    val prefs by FlorisPreferenceStore

    content {
        val context = LocalContext.current
        val coroutineScope = rememberCoroutineScope()
        val shortcuts by prefs.physicalKeyboard.appShortcuts.collectAsState()
        var editing by remember { mutableStateOf<Char?>(null) }

        val installed by produceState<List<LaunchableApp>?>(initialValue = null) {
            value = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
        }
        val byPackage = remember(installed) { installed?.associateBy { it.pkg }.orEmpty() }

        val letter = editing
        if (letter == null) {
            val state = rememberLazyListState()
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .florisScrollbar(state, isVertical = true),
                state = state,
            ) {
                item {
                    Text(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        text = stringRes(R.string.physical_keyboard__app_shortcuts__note),
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalContentColor.current.copy(alpha = 0.72f),
                    )
                }
                items(HardwareAppShortcuts.LETTERS, key = { it }) { l ->
                    val pkg = shortcuts.packageFor(l)
                    val app = pkg?.let { byPackage[it] }
                    JetPrefListItem(
                        modifier = Modifier.rippleClickable { editing = l },
                        icon = { AppIcon(app?.icon) },
                        text = stringRes(
                            R.string.physical_keyboard__app_shortcuts__key,
                            "letter" to l.uppercaseChar().toString(),
                        ),
                        secondaryText = when {
                            pkg == null -> stringRes(R.string.physical_keyboard__app_shortcuts__not_assigned)
                            app != null -> app.label
                            else -> pkg
                        },
                        singleLineSecondaryText = true,
                    )
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        } else {
            BackHandler { editing = null }
            AppPicker(
                letter = letter,
                current = shortcuts.packageFor(letter),
                installed = installed,
                onPick = { pkg ->
                    coroutineScope.launch {
                        val now = prefs.physicalKeyboard.appShortcuts.get()
                        prefs.physicalKeyboard.appShortcuts.set(
                            if (pkg == null) now.without(letter) else now.with(letter, pkg),
                        )
                    }
                    editing = null
                },
            )
        }
    }
}

@Composable
private fun AppPicker(
    letter: Char,
    current: String?,
    installed: List<LaunchableApp>?,
    onPick: (String?) -> Unit,
) {
    var searchTerm by remember(letter) { mutableStateOf(TextFieldValue()) }
    val filtered = remember(installed, searchTerm.text) {
        val term = searchTerm.text.trim().lowercase()
        when {
            installed == null -> null
            term.isEmpty() -> installed
            else -> installed.filter {
                it.label.lowercase().contains(term) || it.pkg.lowercase().contains(term)
            }
        }
    }
    val state = rememberLazyListState()
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            text = stringRes(
                R.string.physical_keyboard__app_shortcuts__pick_title,
                "letter" to letter.uppercaseChar().toString(),
            ),
            style = MaterialTheme.typography.titleMedium,
        )
        TextField(
            modifier = Modifier.fillMaxWidth(),
            value = searchTerm,
            onValueChange = { searchTerm = it },
            placeholder = { Text(stringRes(R.string.physical_keyboard__app_shortcuts__search)) },
            leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RectangleShape,
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
        )
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .florisScrollbar(state, isVertical = true),
            state = state,
        ) {
            if (current != null) {
                item {
                    JetPrefListItem(
                        modifier = Modifier.rippleClickable { onPick(null) },
                        icon = { Icon(imageVector = Icons.Default.Clear, contentDescription = null) },
                        text = stringRes(R.string.physical_keyboard__app_shortcuts__remove),
                    )
                }
            }
            when {
                filtered == null -> item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                filtered.isEmpty() -> item {
                    Text(
                        modifier = Modifier.padding(16.dp),
                        text = stringRes(
                            R.string.physical_keyboard__app_shortcuts__no_apps,
                            "search_term" to searchTerm.text,
                        ),
                        color = LocalContentColor.current.copy(alpha = 0.54f),
                    )
                }
                else -> items(filtered, key = { it.pkg }) { app ->
                    JetPrefListItem(
                        modifier = Modifier.rippleClickable { onPick(app.pkg) },
                        icon = { AppIcon(app.icon) },
                        text = app.label,
                        secondaryText = app.pkg,
                        singleLineSecondaryText = true,
                        trailing = { RadioButton(selected = app.pkg == current, onClick = null) },
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun AppIcon(icon: Drawable?) {
    if (icon != null) {
        FlorisCanvasIcon(drawable = icon, modifier = Modifier.size(32.dp))
    } else {
        Spacer(modifier = Modifier.size(32.dp))
    }
}

/** One app a letter can open. [icon] is null when the system will not hand one over. */
private data class LaunchableApp(
    val pkg: String,
    val label: String,
    val icon: Drawable?,
)

/**
 * The apps with a launcher entry, sorted by name. This goes through the manifest's existing <queries>
 * entry for MAIN/LAUNCHER, which is exactly the set a shortcut can open (it starts the app through
 * getLaunchIntentForPackage), so no QUERY_ALL_PACKAGES is needed.
 */
private fun loadLaunchableApps(context: Context): List<LaunchableApp> {
    val pm = context.packageManager
    val found = LinkedHashMap<String, LaunchableApp>()
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = runCatching { pm.queryIntentActivities(intent, 0) }.getOrDefault(emptyList())
    for (info in resolved) {
        val pkg = info.activityInfo?.packageName ?: continue
        if (pkg == context.packageName || found.containsKey(pkg)) continue
        found[pkg] = LaunchableApp(
            pkg = pkg,
            label = runCatching { info.loadLabel(pm).toString() }.getOrNull()?.takeIf { it.isNotBlank() } ?: pkg,
            icon = runCatching { info.loadIcon(pm) }.getOrNull()?.takeIf { it.intrinsicWidth > 0 && it.intrinsicHeight > 0 },
        )
    }
    return found.values.sortedBy { it.label.lowercase() }
}
