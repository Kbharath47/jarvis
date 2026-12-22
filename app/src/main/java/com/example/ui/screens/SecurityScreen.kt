package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.JarvisSettings
import com.example.device.VoiceLanguage
import com.example.ui.components.HudPanelCard
import com.example.ui.components.HudSectionTitle
import com.example.ui.theme.SuitAccent

@Composable
fun SecurityScreen(
    settings: JarvisSettings,
    onEngageCodeBlack: () -> Unit,
    onUpdatePin: (String) -> Unit,
    onSetMotionAlert: (Boolean) -> Unit,
    onSetChargingCues: (Boolean) -> Unit,
    onSetTtsEnabled: (Boolean) -> Unit,
    onSetVoiceLanguage: (VoiceLanguage) -> Unit,
    onSetVoicePitch: (Float) -> Unit,
    onSetVoiceRate: (Float) -> Unit,
    onSetSuitAccent: (SuitAccent) -> Unit,
    onTestVoice: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pinDraft by remember(settings.codeBlackPin) { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(
                text = "SECURITY & CALIBRATION",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "CODE BLACK ANTI-THEFT • VOICE & SUIT HUD",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Code Black Trigger Card
        HudPanelCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
            backgroundColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Code Black Protocol",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CODE BLACK LOCKOUT",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = "Crimson security screen with live accelerometer motion alarm and PIN disarm.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onEngageCodeBlack,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("engage_code_black_button"),
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text("ENGAGE CODE BLACK", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(modifier = Modifier.height(10.dp))
            SettingToggleRow(
                label = "Motion Spike Alarm",
                subtitle = "Triggers voice & siren warning if moved while armed",
                checked = settings.motionAlertEnabled,
                onCheckedChange = onSetMotionAlert,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = pinDraft,
                    onValueChange = { pinDraft = it.filter(Char::isDigit).take(4) },
                    label = { Text("New 4-digit PIN (current: ${settings.codeBlackPin})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        onUpdatePin(pinDraft)
                        pinDraft = ""
                    },
                    enabled = pinDraft.length == 4,
                    shape = CutCornerShape(8.dp),
                ) {
                    Text("SET")
                }
            }
        }

        // Suit Accent Theme Selector
        HudPanelCard(modifier = Modifier.fillMaxWidth()) {
            HudSectionTitle(title = "ARMOR HUD THEME", tag = settings.suitAccent.code)
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SuitAccent.entries.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { accent ->
                            val selected = accent == settings.suitAccent
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSetSuitAccent(accent) },
                                shape = CutCornerShape(8.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Palette,
                                        contentDescription = accent.label,
                                        tint = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(accent.code, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                    Text(accent.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Voice & Language Calibration
        HudPanelCard(modifier = Modifier.fillMaxWidth()) {
            HudSectionTitle(title = "VOICE SYNTHESIS & LANGUAGE", tag = settings.voiceLanguage.shortLabel)
            Spacer(modifier = Modifier.height(8.dp))
            SettingToggleRow(
                label = "Jarvis Spoken Replies (TTS)",
                subtitle = "Speak AI answers aloud automatically",
                checked = settings.ttsEnabled,
                onCheckedChange = onSetTtsEnabled,
            )
            SettingToggleRow(
                label = "Charging Voice Cues",
                subtitle = "Announce charger connect/disconnect events",
                checked = settings.chargingVoiceCues,
                onCheckedChange = onSetChargingCues,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                VoiceLanguage.entries.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { lang ->
                            val selected = lang == settings.voiceLanguage
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSetVoiceLanguage(lang) },
                                shape = CutCornerShape(6.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                            ) {
                                Text(
                                    text = lang.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text("Voice Pitch: ${"%.2f".format(settings.voicePitch)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(value = settings.voicePitch, onValueChange = onSetVoicePitch, valueRange = 0.65f..1.3f)
            Text("Speech Rate: ${"%.2f".format(settings.voiceRate)}x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(value = settings.voiceRate, onValueChange = onSetVoiceRate, valueRange = 0.8f..1.4f)
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onTestVoice,
                    modifier = Modifier.weight(1f).testTag("test_voice_button"),
                    shape = CutCornerShape(8.dp),
                ) {
                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("TEST VOICE")
                }
                OutlinedButton(
                    onClick = onClearHistory,
                    modifier = Modifier.weight(1f),
                    shape = CutCornerShape(8.dp),
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("CLEAR LOG")
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun CodeBlackLockoutOverlay(
    breachCount: Int,
    onDisarmAttempt: (String) -> Boolean,
) {
    var enteredPin by remember { mutableStateOf("") }
    var wrongFeedback by remember { mutableStateOf(false) }

    // Block accidental back exit while armed
    BackHandler(enabled = true) {
        wrongFeedback = true
    }

    val crimson = MaterialTheme.colorScheme.error
    val amber = MaterialTheme.colorScheme.secondary
    val infiniteTransition = rememberInfiniteTransition(label = "code_black")
    val spin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "cb_spin",
    )
    val strobeAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "cb_strobe",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        // Distinct top & bottom emergency hazard bars
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeW = 28.dp.toPx()
            val barH = 12.dp.toPx()
            var x = -barH
            while (x < size.width + stripeW) {
                val pathTop = androidx.compose.ui.graphics.Path().apply {
                    moveTo(x, 0f)
                    lineTo(x + stripeW * 0.5f, 0f)
                    lineTo(x + stripeW * 0.5f - barH, barH)
                    lineTo(x - barH, barH)
                    close()
                }
                drawPath(pathTop, color = crimson.copy(alpha = strobeAlpha))
                val pathBottom = androidx.compose.ui.graphics.Path().apply {
                    moveTo(x, size.height - barH)
                    lineTo(x + stripeW * 0.5f, size.height - barH)
                    lineTo(x + stripeW * 0.5f - barH, size.height)
                    lineTo(x - barH, size.height)
                    close()
                }
                drawPath(pathBottom, color = crimson.copy(alpha = strobeAlpha))
                x += stripeW
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = CutCornerShape(6.dp),
                color = crimson.copy(alpha = 0.16f + strobeAlpha * 0.14f),
                border = BorderStroke(1.dp, crimson.copy(alpha = strobeAlpha)),
            ) {
                Text(
                    text = "⚠ SECURITY LOCKOUT ENGAGED ⚠",
                    style = MaterialTheme.typography.labelLarge,
                    color = amber,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }

            Box(modifier = Modifier.size(168.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = size.minDimension / 2f
                    rotate(spin, pivot = c) {
                        drawCircle(crimson.copy(alpha = 0.78f), radius = r * 0.92f, center = c, style = Stroke(4f))
                        for (start in listOf(0f, 90f, 180f, 270f)) {
                            drawArc(
                                color = if (start.toInt() % 180 == 0) crimson else amber,
                                startAngle = start,
                                sweepAngle = 48f,
                                useCenter = false,
                                style = Stroke(9f),
                            )
                        }
                    }
                    drawCircle(crimson.copy(alpha = 0.12f + strobeAlpha * 0.12f), radius = r * 0.62f, center = c)
                }
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Code Black shield active",
                    tint = crimson,
                    modifier = Modifier.size(56.dp),
                )
            }

            Text(
                text = "CODE BLACK",
                style = MaterialTheme.typography.displayMedium,
                color = crimson,
            )
            Text(
                text = if (breachCount > 0) {
                    "MOTION / ACCESS BREACHES: $breachCount"
                } else {
                    "ANTI-THEFT MOTION SHIELD ARMED"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            OutlinedTextField(
                value = enteredPin,
                onValueChange = {
                    enteredPin = it.filter(Char::isDigit).take(4)
                    wrongFeedback = false
                },
                label = { Text("Enter 4-digit Authorization PIN") },
                isError = wrongFeedback,
                supportingText = if (wrongFeedback) {
                    { Text("INVALID PIN — UNAUTHORIZED ACCESS LOGGED") }
                } else null,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("code_black_pin_input"),
            )

            Button(
                onClick = {
                    val ok = onDisarmAttempt(enteredPin)
                    if (!ok) {
                        wrongFeedback = true
                        enteredPin = ""
                    }
                },
                enabled = enteredPin.length == 4,
                colors = ButtonDefaults.buttonColors(containerColor = crimson),
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("code_black_disarm_button"),
            ) {
                Text("DISARM PROTOCOL", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
