package dev.patrickgold.florisboard.app.settings.dictate

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.BuildConfig
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.app.LocalNavController
import dev.patrickgold.florisboard.app.Routes
import dev.patrickgold.florisboard.dictate.arianne.ArianneEmblemCanvas
import dev.patrickgold.florisboard.dictate.arianne.AriannePillTheme
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.florisboard.lib.util.InputMethodUtils
import kotlinx.coroutines.launch
import org.florisboard.lib.compose.stringRes

@Composable
fun ArianneOnboardingScreen() = FlorisScreen {
    title = stringRes(R.string.arianne__onboarding_welcome)
    previewFieldVisible = false
    iconSpaceReserved = false

    val prefs by FlorisPreferenceStore
    val navController = LocalNavController.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Lite is keyboard-first: no floating pill, no accessibility or overlay permission.
    val lite = BuildConfig.ARIANNE_LITE
    var step by rememberSaveable { mutableIntStateOf(0) }

    val crimson = Color(0xFFC8102E)
    val paperWhite = Color(0xFFFAF8F5)
    val inkBlack = Color(0xFF141414)

    fun finishOnboarding() {
        scope.launch {
            prefs.dictate.arianneOnboardingDone.set(true)
            navController.popBackStack()
        }
    }

    actions {
        TextButton(onClick = { finishOnboarding() }) {
            Text(stringRes(R.string.arianne__onboarding_skip))
        }
    }

    content {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // C03 Valentino Crimson signature medallion
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(paperWhite)
                    .border(2.dp, crimson, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(72.dp)) {
                    drawIntoCanvas { c ->
                        ArianneEmblemCanvas.draw(
                            canvas = c.nativeCanvas,
                            context = context,
                            theme = AriannePillTheme.VALENTINO_CRIMSON,
                            width = size.width,
                            height = size.height,
                        )
                    }
                }
            }

            Text(
                text = stringRes(R.string.arianne__onboarding_welcome),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringRes(if (lite) R.string.arianne__lite_onboarding_tagline else R.string.arianne__onboarding_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            // Step indicator dots
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0..2) {
                    Box(
                        modifier = Modifier
                            .size(if (i == step) 12.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (i == step) crimson else MaterialTheme.colorScheme.outlineVariant),
                    )
                }
            }

            // Active step card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = paperWhite),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (step) {
                        0 -> {
                            Text(
                                text = stringRes(if (lite) R.string.arianne__lite_onboarding_step1_title else R.string.arianne__onboarding_step1_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = inkBlack,
                            )
                            Text(
                                text = stringRes(if (lite) R.string.arianne__lite_onboarding_step1_body else R.string.arianne__onboarding_step1_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF44403C),
                            )
                            if (lite) {
                                OutlinedButton(
                                    onClick = { InputMethodUtils.showImeEnablerActivity(context) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringRes(R.string.arianne__lite_onboarding_step1_btn))
                                }
                                OutlinedButton(
                                    onClick = { InputMethodUtils.showImePicker(context) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringRes(R.string.arianne__lite_onboarding_step1_picker_btn))
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { navController.navigate(Routes.Settings.DictateFloatingButton) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringRes(R.string.arianne__onboarding_step1_btn))
                                }
                            }
                        }
                        1 -> {
                            Text(
                                text = stringRes(R.string.arianne__onboarding_step2_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = inkBlack,
                            )
                            Text(
                                text = stringRes(R.string.arianne__onboarding_step2_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF44403C),
                            )
                            OutlinedButton(
                                onClick = { navController.navigate(Routes.Settings.DictateProviders) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringRes(R.string.arianne__onboarding_step2_btn))
                            }
                        }
                        else -> {
                            Text(
                                text = stringRes(if (lite) R.string.arianne__lite_onboarding_step3_title else R.string.arianne__onboarding_step3_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = inkBlack,
                            )
                            Text(
                                text = stringRes(if (lite) R.string.arianne__lite_onboarding_step3_body else R.string.arianne__onboarding_step3_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF44403C),
                            )
                            if (!lite) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringRes(R.string.arianne__onboarding_step3_btn))
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        if (step < 2) step += 1 else finishOnboarding()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = crimson, contentColor = paperWhite),
                ) {
                    Text(
                        if (step < 2) {
                            stringRes(R.string.arianne__onboarding_next)
                        } else {
                            stringRes(R.string.arianne__onboarding_finish)
                        },
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
