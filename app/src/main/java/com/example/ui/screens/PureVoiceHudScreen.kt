package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiUiState
import com.example.ai.ProactiveSuggestion
import com.example.device.DeviceTelemetry
import com.example.system.SystemPermissionSnapshot
import com.example.ui.components.CircularTelemetryGauge
import com.example.ui.components.KernelAudioSpectrumBox
import com.example.ui.components.MemoryUsageGridChart
import com.example.ui.components.SuitHologramConsole
import com.example.ui.components.TerminalWindowFrame
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.ShareTechMonoFamily
import com.example.ui.theme.SuitAccent
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Stark / Aris Tactical Multi-Window Terminal HUD on 100% #000000 AMOLED black:
 *  - Top-Left (STR-48682547): Live EQ spectrum & kernel pipeline status
 *  - Top-Right (STR-70145159): Live HH:MM:SS clock, Battery/Storage/RAM rings, Memory Usage chart
 *  - Middle Hero (CONSOLE): Holographic Stark suit schematic + Red Iron Man Helmet with glowing eyes
 *  - Lower Console Feed: Live AI speech/response + system & sensor telemetry columns
 *  - Tactical Cyber Dock: APPS, CONFIG, THEMES, RADAR, VOICE, VAULT, CAMERA, DIALER
 *  - Bottom JARVIS:~ Command Prompt: Continuous voice transcript + direct command input
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PureVoiceHudScreen(
    telemetry: DeviceTelemetry,
    aiState: AiUiState,
    isListening: Boolean,
    isSpeaking: Boolean,
    partialTranscript: String,
    voiceAmplitude: Float,
    isOfflineMode: Boolean,
    ramHistory: List<Float>,
    permissions: SystemPermissionSnapshot,
    dailySuggestions: List<ProactiveSuggestion>,
    suitAccent: SuitAccent,
    onTapVoice: () -> Unit,
    onSendCommand: (String) -> Unit,
    onOpenApps: () -> Unit,
    onOpenSetup: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenRadar: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenDialer: () -> Unit,
) {
    val cyan = MaterialTheme.colorScheme.primary
    val brightCyan = MaterialTheme.colorScheme.secondary
    val crimson = MaterialTheme.colorScheme.tertiary

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val clockText = remember(nowMs) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(nowMs))
    }

    val storagePct = (telemetry.storageRatio * 100f).toInt().coerceIn(0, 100)
    val ramPct = (telemetry.ramRatio * 100f).toInt().coerceIn(0, 100)
    var terminalInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // 1. TOP SPLIT WINDOWS (STR-48682547 | STR-70145159)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(186.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TerminalWindowFrame(
                windowId = "STR-48682547",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onHeaderClick = onOpenSetup,
            ) {
                KernelAudioSpectrumBox(
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    isOffline = isOfflineMode,
                    voiceAmplitude = voiceAmplitude,
                    statusLine = when {
                        isListening -> "MIC_HOT: LISTENING"
                        isSpeaking -> "TTS_OUT: ACTIVE"
                        else -> "WAKE: \"JARVIS\" READY"
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .combinedClickable(
                            onClick = onTapVoice,
                            onLongClick = onOpenSetup,
                        )
                        .testTag("terminal_audio_box"),
                )
            }

            TerminalWindowFrame(
                windowId = "STR-70145159",
                modifier = Modifier
                    .weight(1.08f)
                    .fillMaxHeight(),
                onHeaderClick = onOpenVault,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = OrbitronFamily,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                        ),
                        color = brightCyan,
                        maxLines = 1,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularTelemetryGauge(
                            percent = telemetry.batteryPercent,
                            label = "BATTERY",
                            ringColor = cyan,
                            size = 42.dp,
                        )
                        CircularTelemetryGauge(
                            percent = storagePct,
                            label = "STORAGE",
                            ringColor = brightCyan,
                            size = 42.dp,
                        )
                        CircularTelemetryGauge(
                            percent = ramPct,
                            label = "RAM",
                            ringColor = cyan,
                            size = 42.dp,
                        )
                    }

                    MemoryUsageGridChart(
                        samples = ramHistory,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // 2. MIDDLE HERO CONSOLE (Suit Wireframe + Red Iron Man Helmet + Glowing Eyes)
        TerminalWindowFrame(
            windowId = "CONSOLE",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 210.dp),
            onHeaderClick = onOpenVault,
        ) {
            SuitHologramConsole(
                batteryPct = telemetry.batteryPercent,
                storagePct = storagePct,
                isListening = isListening,
                isSpeaking = isSpeaking,
                isThinking = aiState is AiUiState.Thinking,
                voiceAmplitude = voiceAmplitude,
                modifier = Modifier
                    .fillMaxSize()
                    .combinedClickable(
                        onClick = onTapVoice,
                        onLongClick = onOpenVault,
                    )
                    .testTag("jarvis_console_core"),
            )
        }

        // 3. LOWER MONOSPACE KERNEL & LIVE VOICE/AI CONSOLE LOGS
        TerminalWindowFrame(
            windowId = "",
            showWrench = true,
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
            onHeaderClick = onOpenVault,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                val activeStatus = when {
                    isListening && partialTranscript.isNotBlank() -> "VOICE> \"$partialTranscript\""
                    isListening -> "VOICE> LISTENING CONTINUOUSLY..."
                    aiState is AiUiState.Thinking -> "CORE> THINKING AUTONOMOUSLY..."
                    isSpeaking -> "TTS> SPEAKING RESPONSE..."
                    else -> "ALEXA_WAKE> ONLINE • SAY \"JARVIS\""
                }
                Text(
                    text = activeStatus,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.sp,
                    ),
                    color = if (isListening) brightCyan else cyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = buildString {
                            appendLine("A11Y:${if (permissions.accessibility) "ON" else "OFF"}")
                            appendLine("ADMN:${if (permissions.deviceAdmin) "ON" else "OFF"}")
                            appendLine("OVRL:${if (permissions.overlay) "ON" else "OFF"}")
                            appendLine("MODE:${suitAccent.code}")
                        }.trim(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 8.sp,
                            lineHeight = 10.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        modifier = Modifier.weight(0.8f),
                        maxLines = 4,
                    )

                    AnimatedContent(
                        targetState = aiState,
                        modifier = Modifier.weight(1.5f),
                        label = "terminal_caption_col",
                    ) { state ->
                        val msg = when (state) {
                            is AiUiState.Ready -> state.text
                            is AiUiState.Streaming -> state.partialText
                            is AiUiState.Error -> "ERR: ${state.message}"
                            AiUiState.Thinking -> "Executing autonomous plan across device agents..."
                            AiUiState.Idle -> dailySuggestions.firstOrNull()?.let { "${it.title}: ${it.message}" }
                                ?: "Ready. Try \"Jarvis open WhatsApp\", \"Lock screen\", or \"Scroll down\"."
                        }
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 8.5.sp,
                                lineHeight = 11.sp,
                            ),
                            color = if (state is AiUiState.Error) crimson else MaterialTheme.colorScheme.onSurface,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Text(
                        text = buildString {
                            appendLine("NET:${telemetry.networkStatus}")
                            appendLine("TMP:${"%.1f".format(telemetry.batteryTempC)}C")
                            appendLine("HDG:${"%.0f".format(telemetry.compassHeadingDeg)}d")
                            appendLine("LUX:${"%.0f".format(telemetry.ambientLux)}")
                        }.trim(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 8.sp,
                            lineHeight = 10.sp,
                        ),
                        color = cyan.copy(alpha = 0.85f),
                        modifier = Modifier.weight(0.85f),
                        maxLines = 4,
                    )
                }
            }
        }

        // 4. TACTICAL CYBER ICON MATRIX BAR (SYSTEM MATRIX)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "SYSTEM MATRIX",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = cyan.copy(alpha = 0.8f),
                )
                Text(
                    text = "/system/jarvis/core_${permissions.allGrantedCount}_${permissions.totalCount}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = cyan.copy(alpha = 0.35f), thickness = 1.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TacticalDockItem(
                    icon = Icons.Default.Apps,
                    label = "APPS",
                    tint = cyan,
                    tag = "dock_apps",
                    onClick = onOpenApps,
                )
                TacticalDockItem(
                    icon = Icons.Default.Settings,
                    label = "CONFIG",
                    tint = cyan,
                    tag = "dock_config",
                    onClick = onOpenSetup,
                )
                TacticalDockItem(
                    icon = Icons.Default.Palette,
                    label = "THEMES",
                    tint = cyan,
                    tag = "dock_themes",
                    onClick = onCycleTheme,
                )
                TacticalDockItem(
                    icon = Icons.Default.Radar,
                    label = "RADAR",
                    tint = cyan,
                    tag = "dock_radar",
                    onClick = onOpenRadar,
                )
                TacticalDockItem(
                    icon = Icons.Default.Mic,
                    label = if (isListening) "LIVE" else "VOICE",
                    tint = if (isListening) crimson else brightCyan,
                    tag = "dock_voice",
                    onClick = onTapVoice,
                )
                TacticalDockItem(
                    icon = Icons.Default.Folder,
                    label = "VAULT",
                    tint = cyan,
                    tag = "dock_vault",
                    onClick = onOpenVault,
                )
                TacticalDockItem(
                    icon = Icons.Default.CameraAlt,
                    label = "CAMERA",
                    tint = cyan,
                    tag = "dock_camera",
                    onClick = onOpenCamera,
                )
                TacticalDockItem(
                    icon = Icons.Default.Phone,
                    label = "DIALER",
                    tint = cyan,
                    tag = "dock_dialer",
                    onClick = onOpenDialer,
                )
            }
        }

        // 5. BOTTOM JARVIS:~ TERMINAL PROMPT BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "JARVIS:~ ",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = crimson,
            )

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (terminalInput.isEmpty()) {
                    Text(
                        text = if (partialTranscript.isNotBlank()) partialTranscript else "say \"Jarvis\" or enter command...",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 12.sp,
                        ),
                        color = if (partialTranscript.isNotBlank()) brightCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = terminalInput,
                    onValueChange = { terminalInput = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 13.sp,
                        color = brightCyan,
                    ),
                    cursorBrush = SolidColor(brightCyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            val trimmed = terminalInput.trim()
                            if (trimmed.isNotEmpty()) {
                                terminalInput = ""
                                onSendCommand(trimmed)
                            }
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("terminal_command_input"),
                )
            }

            IconButton(
                onClick = {
                    val trimmed = terminalInput.trim()
                    if (trimmed.isNotEmpty()) {
                        terminalInput = ""
                        onSendCommand(trimmed)
                    } else {
                        onTapVoice()
                    }
                },
                modifier = Modifier.testTag("terminal_action_button"),
            ) {
                Icon(
                    imageVector = if (terminalInput.isNotBlank()) Icons.AutoMirrored.Filled.Send else Icons.Default.Mic,
                    contentDescription = if (terminalInput.isNotBlank()) "Execute command" else "Toggle Jarvis microphone",
                    tint = if (isListening) crimson else brightCyan,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun TacticalDockItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.width(50.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(tag),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = ShareTechMonoFamily,
                fontSize = 8.sp,
            ),
            color = tint.copy(alpha = 0.9f),
            maxLines = 1,
        )
    }
}
