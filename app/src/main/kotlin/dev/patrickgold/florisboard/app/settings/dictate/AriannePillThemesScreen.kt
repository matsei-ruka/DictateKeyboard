package dev.patrickgold.florisboard.app.settings.dictate

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.patrickgold.florisboard.BuildConfig
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.dictate.arianne.ArianneEmblemCanvas
import dev.patrickgold.florisboard.dictate.arianne.AriannePillTheme
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.jetpref.datastore.model.collectAsState
import kotlinx.coroutines.launch
import org.florisboard.lib.compose.stringRes

@Composable
fun AriannePillThemesScreen() = FlorisScreen {
    val artworkContext = LocalContext.current

    title = stringRes(if (BuildConfig.ARIANNE_LITE) R.string.arianne__lite_themes_title else R.string.arianne__pill_themes_title)
    previewFieldVisible = false
    iconSpaceReserved = false

    val prefs by FlorisPreferenceStore
    val scope = rememberCoroutineScope()
    val selectedId by prefs.dictate.ariannePillTheme.collectAsState()

    content {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (theme in AriannePillTheme.entries) {
                val isSelected = theme.id == selectedId
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch { prefs.dictate.ariannePillTheme.set(theme.id) }
                        },
                    border = if (isSelected) {
                        BorderStroke(2.dp, Color(theme.accent))
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${theme.code} — ${theme.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = theme.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(theme.accent),
                                )
                            }
                        }

                        // Live floating pill preview (signature emblem + Fix / Improve / Formal chips)
                        val pillShape = RoundedCornerShape(if (theme.isRetroKeycap) 12.dp else 26.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(pillShape)
                                .background(Color(theme.pillBg))
                                .border(1.dp, Color(theme.pillBorder), pillShape)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Canvas(modifier = Modifier.size(34.dp)) {
                                drawIntoCanvas { c ->
                                    ArianneEmblemCanvas.draw(
                                        canvas = c.nativeCanvas,
                                        context = artworkContext,
                                        theme = theme,
                                        width = size.width,
                                        height = size.height,
                                    )
                                }
                            }
                            val chipShape = RoundedCornerShape(if (theme.isRetroKeycap) 7.dp else 16.dp)
                            val font = if (theme.isRetroKeycap) FontFamily.Monospace else FontFamily.Default
                            listOf("Fix" to false, "Improve" to false, "Formal" to true).forEach { (label, isFormal) ->
                                Box(
                                    modifier = Modifier
                                        .clip(chipShape)
                                        .background(Color(if (isFormal) theme.formalChipBg else theme.chipBg))
                                        .then(
                                            if (theme.isRetroKeycap) {
                                                Modifier.border(1.dp, Color(theme.pillBorder), chipShape)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .padding(horizontal = 11.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = font,
                                        color = Color(if (isFormal) theme.formalChipText else theme.chipText),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
