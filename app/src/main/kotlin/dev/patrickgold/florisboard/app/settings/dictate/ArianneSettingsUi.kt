/*
 * Copyright (C) 2026 Matsei Ruka (Arianne)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.app.settings.dictate

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.app.apptheme.LocalAriannePillTheme
import dev.patrickgold.florisboard.app.apptheme.arianneBadgeFill
import dev.patrickgold.florisboard.app.apptheme.arianneIconAccent
import dev.patrickgold.florisboard.dictate.arianne.AriannePillTheme
import dev.patrickgold.florisboard.dictate.overlay.AriannePromptMenuUi
import dev.patrickgold.jetpref.datastore.model.PreferenceData
import dev.patrickgold.jetpref.datastore.model.collectAsState
import kotlinx.coroutines.launch

/**
 * Circular medallion showing the active [AriannePillTheme]'s real artwork with a soft accent ring.
 */
@Composable
fun ArianneMedallionIcon(
    theme: AriannePillTheme = LocalAriannePillTheme.current,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    val ringColor = Color(theme.accent).copy(alpha = if (theme.isDark) 0.55f else 0.38f)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(BorderStroke(1.5.dp, ringColor), CircleShape)
            .padding(1.5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = AriannePromptMenuUi.medallionFor(theme)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size - 3.dp)
                .clip(CircleShape),
        )
    }
}

/**
 * Soft rounded accent-tinted icon badge matching the long-press pill menu.
 */
@Composable
fun ArianneIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
) {
    val theme = LocalAriannePillTheme.current
    val fill = arianneBadgeFill(theme, strong = strong)
    val tint = arianneIconAccent(theme)
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(fill),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun ArianneSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
fun AriannePreferenceRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    strongBadge: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ArianneIconBadge(icon = icon, strong = strongBadge)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!summary.isNullOrBlank()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun ArianneSwitchRow(
    pref: PreferenceData<Boolean>,
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    summaryOn: String? = null,
    summaryOff: String? = null,
) {
    val checked by pref.collectAsState()
    val scope = rememberCoroutineScope()
    val summary = if (checked) summaryOn else summaryOff
    AriannePreferenceRow(
        icon = icon,
        title = title,
        summary = summary,
        modifier = modifier,
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = { next -> scope.launch { pref.set(next) } },
            )
        },
        onClick = { scope.launch { pref.set(!checked) } },
    )
}
