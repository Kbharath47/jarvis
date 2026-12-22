package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiUiState
import com.example.ai.ProactiveSuggestion
import com.example.device.DeviceTelemetry
import com.example.device.VoiceLanguage
import com.example.ui.components.ArcReactorOrb
import com.example.ui.components.HudPanelCard
import com.example.ui.components.HudSectionTitle
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.SuitAccent

@Composable
fun CoreScreen(
    telemetry: DeviceTelemetry,
    aiState: AiUiState,
    isListening: Boolean,
    isSpeaking: Boolean,
    partialTranscript: String,
    voiceAmplitude: Float,
    torchOn: Boolean,
    voiceLanguage: VoiceLanguage,
    suitAccent: SuitAccent,
    wakeWordEnabled: Boolean,
    isOfflineMode: Boolean,
    dailySuggestions: List<ProactiveSuggestion>,
    onToggleVoice: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onOpenSkyVoice: () -> Unit,
    onSendCommand: (String) -> Unit,
    onToggleTorch: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenRadar: () -> Unit,
    onEngageCodeBlack: () -> Unit,
    onOpenCommsForVision: () -> Unit,
    onStopSpeaking: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var commandInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Header Status Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "J.A.R.V.I.S.",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (telemetry.isSamsungS23Ultra) {
                        "S23 ULTRA • ${suitAccent.code} GLASS OS"
                    } else {
                        "${telemetry.deviceName} • ${suitAccent.code}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = CutCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(
                    1.dp,
                    if (isOfflineMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = if (isOfflineMode) Icons.Default.CloudOff else Icons.Default.Wifi,
                        contentDescription = if (isOfflineMode) "Offline Core Active" else "Online Neural Link",
                        tint = if (isOfflineMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (isOfflineMode) "OFFLINE CORE" else "${telemetry.networkStatus} • ${voiceLanguage.shortLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Live 3-Metric Telemetry Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TelemetryPill(
                label = if (telemetry.isCharging) "CHARGING" else "BATTERY",
                value = "${telemetry.batteryPercent}%",
                icon = if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                tint = if (telemetry.isCharging) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            TelemetryPill(
                label = "TEMP",
                value = "${"%.1f".format(telemetry.batteryTempC)}°C",
                icon = Icons.Default.Thermostat,
                tint = if (telemetry.batteryTempC > 41f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
            )
            TelemetryPill(
                label = "RAM",
                value = "${(telemetry.ramRatio * 100).toInt()}%",
                icon = Icons.Default.Memory,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Hero Holographic Blue Glass Iron Man Helmet Core
        ArcReactorOrb(
            isListening = isListening,
            isThinking = aiState is AiUiState.Thinking,
            isSpeaking = isSpeaking,
            isCharging = telemetry.isCharging,
            voiceAmplitude = voiceAmplitude,
            pitchDeg = telemetry.pitchDeg,
            rollDeg = telemetry.rollDeg,
            suitAccent = suitAccent,
            onClick = onToggleVoice,
            size = 256.dp,
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Wake Mode + Sky Live Voice Dual Control Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .testTag("wake_word_toggle_button")
                    .clickable(onClick = onToggleWakeWord),
                shape = CutCornerShape(8.dp),
                color = if (wakeWordEnabled) {
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                },
                border = BorderStroke(
                    1.dp,
                    if (wakeWordEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Hearing,
                        contentDescription = "Wake Word Mode",
                        tint = if (wakeWordEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = if (wakeWordEnabled) "WAKE: ON" else "WAKE: \"JARVIS\"",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (wakeWordEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .testTag("sky_voice_open_button")
                    .clickable(onClick = onOpenSkyVoice),
                shape = CutCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "Live Voice Conversation Mode",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "LIVE VOICE",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
        }

        if (isListening || partialTranscript.isNotBlank() || isSpeaking) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = when {
                        isListening -> if (partialTranscript.isNotBlank()) "\"$partialTranscript\"" else "Listening (English / Telugu)..."
                        else -> "Speaking response..."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isSpeaking) {
                    Surface(
                        modifier = Modifier.clickable(onClick = onStopSpeaking),
                        shape = CutCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "MUTE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Live Holographic AI Readout Glass Card
        HudPanelCard(modifier = Modifier.fillMaxWidth()) {
            HudSectionTitle(
                title = "NEURAL OUTPUT",
                tag = when (aiState) {
                    is AiUiState.Ready -> aiState.actionBadge ?: "ONLINE"
                    is AiUiState.Thinking -> "COMPUTING"
                    is AiUiState.Streaming -> "STREAMING"
                    is AiUiState.Error -> "ERROR"
                    AiUiState.Idle -> if (isOfflineMode) "LOCAL READY" else "ONLINE"
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (aiState is AiUiState.Thinking) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            AnimatedContent(targetState = aiState, label = "ai_readout") { state ->
                val displayText = when (state) {
                    AiUiState.Idle -> "Ready online & offline, Sir. Say \"Jarvis, YouTube open cheyi\", \"WhatsApp hi\", \"Torch on\", or tap LIVE VOICE for continuous conversation."
                    AiUiState.Thinking -> "Analyzing command via Gemini & local execution engine..."
                    is AiUiState.Streaming -> state.partialText
                    is AiUiState.Ready -> state.text
                    is AiUiState.Error -> state.message
                }
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (state is AiUiState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Command Input Dock
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                placeholder = {
                    Text(
                        text = "Command J.A.R.V.I.S. (EN / Telugu)...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                singleLine = true,
                shape = CutCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.56f),
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (commandInput.isNotBlank()) {
                            onSendCommand(commandInput)
                            commandInput = ""
                        }
                    },
                ),
                modifier = Modifier.weight(1f).testTag("core_command_input"),
            )
            Surface(
                shape = CutCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            ) {
                IconButton(
                    onClick = {
                        if (commandInput.isNotBlank()) {
                            onSendCommand(commandInput)
                            commandInput = ""
                        } else {
                            onToggleVoice()
                        }
                    },
                    modifier = Modifier.testTag("core_send_or_mic_button"),
                ) {
                    Icon(
                        imageVector = if (commandInput.isNotBlank()) Icons.AutoMirrored.Filled.Send else Icons.Default.Mic,
                        contentDescription = if (commandInput.isNotBlank()) "Send command" else "Voice input",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Quick Action Tactical Grid (includes WhatsApp!)
        HudSectionTitle(title = "CROSS-APP CONTROLS", tag = "INSTANT EXEC")
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickTacticalChip(
                label = "WhatsApp",
                icon = Icons.AutoMirrored.Filled.Chat,
                accentColor = MaterialTheme.colorScheme.tertiary,
                tag = "quick_whatsapp_button",
                onClick = onOpenWhatsApp,
            )
            QuickTacticalChip(
                label = if (torchOn) "Torch ON" else "Torch OFF",
                icon = if (torchOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                highlight = torchOn,
                tag = "quick_torch_button",
                onClick = onToggleTorch,
            )
            QuickTacticalChip(
                label = "Vision Scan",
                icon = Icons.Default.CameraAlt,
                tag = "quick_vision_button",
                onClick = onOpenCommsForVision,
            )
            QuickTacticalChip(
                label = "Sky Radar",
                icon = Icons.Default.Radar,
                tag = "quick_radar_button",
                onClick = onOpenRadar,
            )
            QuickTacticalChip(
                label = "Camera",
                icon = Icons.Default.VolumeUp,
                tag = "quick_camera_button",
                onClick = onOpenCamera,
            )
            QuickTacticalChip(
                label = "Code Black",
                icon = Icons.Default.Shield,
                accentColor = MaterialTheme.colorScheme.error,
                tag = "quick_code_black_button",
                onClick = onEngageCodeBlack,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Proactive Daily Life Circle Intelligence Card
        HudPanelCard(modifier = Modifier.fillMaxWidth()) {
            HudSectionTitle(title = "DAILY LIFE INTELLIGENCE", tag = "AUTO-ADVISOR")
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dailySuggestions.forEach { tip ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSendCommand(tip.commandToRun) },
                        shape = CutCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = tip.title,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${tip.title} • ${tip.tag}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = tip.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "RUN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun QuickTacticalChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tag: String,
    highlight: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    Surface(
        modifier = Modifier
            .testTag(tag)
            .clickable(onClick = onClick),
        shape = CutCornerShape(8.dp),
        color = if (highlight) {
            accentColor.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        },
        border = BorderStroke(
            width = if (highlight) 1.5.dp else 1.dp,
            color = if (highlight) accentColor else accentColor.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlight) accentColor else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
