package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Code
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
import androidx.compose.material3.Surface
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
import com.example.data.JarvisSettings
import com.example.device.DeviceTelemetry
import com.example.device.InstalledAppInfo
import com.example.system.SystemPermissionSnapshot
import com.example.ui.components.CircularTelemetryGauge
import com.example.ui.components.DynamicIslandHudPill
import com.example.ui.components.HackingMatrixBackdrop
import com.example.ui.components.KernelAudioSpectrumBox
import com.example.ui.components.MemoryUsageGridChart
import com.example.ui.components.SuitHologramConsole
import com.example.ui.components.TerminalWindowFrame
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.ShareTechMonoFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Stark / Aris Tactical Multi-Window Hacking HUD on 100% #000000 AMOLED black:
 *  - Ambient 60/120fps Hacking Cyber-Matrix & laser scanline backdrop
 *  - Top iPhone-Style Dynamic Island Notch Pill (Persona: JARVIS/FRIDAY • User: Tony Stark • Waveform)
 *  - Split Windows (STR-48682547 EQ/Kernel | STR-70145159 Live Clock, Battery/Storage/RAM rings, Memory Chart)
 *  - Middle CONSOLE (Holographic Suit + Laser Sweep + Custom Iron Man Core + 48-particle rings)
 *  - Quick Voice-App Strip & Inline Polyglot Code Preview
 *  - Tactical Cyber Dock: APPS, CODE, CONFIG, THEMES, RADAR, VOICE, VAULT, CAMERA, DIALER
 *  - Bottom JARVIS/FRIDAY:~ Command Prompt
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PureVoiceHudScreen(
    settings: JarvisSettings,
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
    installedApps: List<InstalledAppInfo>,
    onTapVoice: () -> Unit,
    onTogglePersona: () -> Unit,
    onSendCommand: (String) -> Unit,
    onLaunchInstalledApp: (InstalledAppInfo) -> Unit,
    onOpenApps: () -> Unit,
    onOpenCodeStudio: () -> Unit,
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
    val isActivePulse = isListening || isSpeaking || aiState is AiUiState.Thinking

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // 0. Live Hacking Cyber-Matrix & Radar Scanline Sweep
        HackingMatrixBackdrop(isActivePulse = isActivePulse)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            // 1. TOP DYNAMIC ISLAND NOTCH PILL
            DynamicIslandHudPill(
                assistantName = settings.assistantName,
                userDisplayName = settings.userDisplayName,
                voiceBadge = settings.voiceProfile.shortLabel,
                isListening = isListening,
                isSpeaking = isSpeaking,
                isThinking = aiState is AiUiState.Thinking,
                voiceAmplitude = voiceAmplitude,
                partialTranscript = partialTranscript,
                onTapPill = onTapVoice,
                onTogglePersona = onTogglePersona,
            )

            // 2. TOP SPLIT WINDOWS (STR-48682547 | STR-70145159)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TerminalWindowFrame(
                    windowId = "STR-48682547",
                    isPulsing = isListening,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onHeaderClick = onOpenSetup,
                ) {
                    KernelAudioSpectrumBox(
                        assistantName = settings.assistantName,
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        isOffline = isOfflineMode,
                        voiceAmplitude = voiceAmplitude,
                        statusLine = when {
                            isListening -> "MIC_HOT: LISTENING"
                            isSpeaking -> "TTS_24F: SPEAKING"
                            else -> "WAKE: JARVIS / FRIDAY"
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
                    isPulsing = isActivePulse,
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
                                fontSize = 20.sp,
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
                                size = 38.dp,
                            )
                            CircularTelemetryGauge(
                                percent = storagePct,
                                label = "STORAGE",
                                ringColor = brightCyan,
                                size = 38.dp,
                            )
                            CircularTelemetryGauge(
                                percent = ramPct,
                                label = "RAM",
                                ringColor = cyan,
                                size = 38.dp,
                            )
                        }

                        MemoryUsageGridChart(
                            samples = ramHistory,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 3. MIDDLE HERO CONSOLE (Suit Wireframe + Laser Scan + Custom Iron Man Core)
            TerminalWindowFrame(
                windowId = "CONSOLE • ${settings.assistantName} NEURAL LINK",
                isPulsing = isActivePulse,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 192.dp),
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

            // 4. INLINE CODE SNIPPET PREVIEW (when Python/Java/Kotlin/etc. code generated)
            val readyCode = (aiState as? AiUiState.Ready)?.takeIf { !it.codeSnippet.isNullOrBlank() }
            AnimatedVisibility(visible = readyCode != null) {
                if (readyCode != null) {
                    Surface(
                        shape = CutCornerShape(4.dp),
                        color = Color(0xFF050D14),
                        border = BorderStroke(1.dp, brightCyan.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenCodeStudio),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "CODE OUTPUT • ${readyCode.codeLanguage ?: "SOURCE"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = crimson,
                                )
                                Text(
                                    text = "OPEN STUDIO →",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = brightCyan,
                                )
                            }
                            Text(
                                text = readyCode.codeSnippet.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = ShareTechMonoFamily,
                                    fontSize = 8.5.sp,
                                    lineHeight = 11.sp,
                                ),
                                color = Color(0xFF9DF7FF),
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 5. LOWER MONOSPACE KERNEL & LIVE VOICE/AI CONSOLE LOGS
            TerminalWindowFrame(
                windowId = "",
                showWrench = true,
                isPulsing = isListening,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp),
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
                        isListening -> "VOICE> SPEAK TELUGU OR ENGLISH..."
                        aiState is AiUiState.Thinking -> "${settings.assistantName}> THINKING..."
                        isSpeaking -> "24F_TTS> SPEAKING..."
                        else -> "ONLINE> SAY \"JARVIS\" OR \"FRIDAY\" • ${settings.userDisplayName.uppercase()}"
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
                                appendLine("ISLD:${if (permissions.overlay) "ON" else "OFF"}")
                                appendLine("MODE:${settings.suitAccent.code}")
                            }.trim(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 8.sp,
                                lineHeight = 10.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                            modifier = Modifier.weight(0.75f),
                            maxLines = 3,
                        )

                        AnimatedContent(
                            targetState = aiState,
                            modifier = Modifier.weight(1.55f),
                            label = "terminal_caption_col",
                        ) { state ->
                            val msg = when (state) {
                                is AiUiState.Ready -> state.text
                                is AiUiState.Streaming -> state.partialText
                                is AiUiState.Error -> "ERR: ${state.message}"
                                AiUiState.Thinking -> "Analyzing cross-app neural route..."
                                AiUiState.Idle -> dailySuggestions.firstOrNull()?.let { "${it.title}: ${it.message}" }
                                    ?: "Hi ${settings.userDisplayName}! Try \"WhatsApp open cheyi\", \"Type hello\", or \"Write Python code\"."
                            }
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = ShareTechMonoFamily,
                                    fontSize = 8.5.sp,
                                    lineHeight = 11.sp,
                                ),
                                color = if (state is AiUiState.Error) crimson else MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Text(
                            text = buildString {
                                appendLine("NET:${telemetry.networkStatus}")
                                appendLine("TMP:${"%.1f".format(telemetry.batteryTempC)}C")
                                appendLine("HDG:${"%.0f".format(telemetry.compassHeadingDeg)}d")
                            }.trim(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 8.sp,
                                lineHeight = 10.sp,
                            ),
                            color = cyan.copy(alpha = 0.85f),
                            modifier = Modifier.weight(0.8f),
                            maxLines = 3,
                        )
                    }
                }
            }

            // 6. QUICK INSTALLED APPS VOICE-ACCESS STRIP
            if (installedApps.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    installedApps.take(12).forEach { app ->
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { onLaunchInstalledApp(app) },
                            shape = CutCornerShape(4.dp),
                            color = Color(0xFF040A10),
                            border = BorderStroke(1.dp, cyan.copy(alpha = 0.35f)),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = app.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = brightCyan,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // 7. TACTICAL CYBER ICON MATRIX BAR (SYSTEM MATRIX)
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
                        text = "/stark/${settings.assistantName.lowercase()}/core_${permissions.allGrantedCount}_${permissions.totalCount}",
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
                    TacticalDockItem(Icons.Default.Apps, "APPS", cyan, "dock_apps", onOpenApps)
                    TacticalDockItem(Icons.Default.Code, "CODE", brightCyan, "dock_code", onOpenCodeStudio)
                    TacticalDockItem(Icons.Default.Settings, "CONFIG", cyan, "dock_config", onOpenSetup)
                    TacticalDockItem(Icons.Default.Palette, "THEMES", cyan, "dock_themes", onCycleTheme)
                    TacticalDockItem(Icons.Default.Radar, "RADAR", cyan, "dock_radar", onOpenRadar)
                    TacticalDockItem(
                        Icons.Default.Mic,
                        if (isListening) "LIVE" else "VOICE",
                        if (isListening) crimson else brightCyan,
                        "dock_voice",
                        onTapVoice,
                    )
                    TacticalDockItem(Icons.Default.Folder, "VAULT", cyan, "dock_vault", onOpenVault)
                    TacticalDockItem(Icons.Default.CameraAlt, "CAMERA", cyan, "dock_camera", onOpenCamera)
                    TacticalDockItem(Icons.Default.Phone, "DIALER", cyan, "dock_dialer", onOpenDialer)
                }
            }

            // 8. BOTTOM PERSONA TERMINAL PROMPT BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${settings.assistantName}:~ ",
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
                            text = if (partialTranscript.isNotBlank()) partialTranscript else "say \"Jarvis\" / \"Friday\" or enter command...",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 11.5.sp,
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
                        contentDescription = if (terminalInput.isNotBlank()) "Execute command" else "Toggle microphone",
                        tint = if (isListening) crimson else brightCyan,
                        modifier = Modifier.size(20.dp),
                    )
                }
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
                modifier = Modifier.size(21.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = ShareTechMonoFamily,
                fontSize = 7.5.sp,
            ),
            color = tint.copy(alpha = 0.9f),
            maxLines = 1,
        )
    }
}
