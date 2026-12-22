package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiUiState

/**
 * Full-screen translucent Blue Glass Live Voice Conversation Mode
 * inspired by ChatGPT Sky / macOS live voice loop:
 * Continuously alternates Listen -> Execute -> Speak -> Auto-Listen.
 */
@Composable
fun SkyVoiceOverlay(
    isListening: Boolean,
    isSpeaking: Boolean,
    aiState: AiUiState,
    partialTranscript: String,
    voiceAmplitude: Float,
    isOfflineMode: Boolean,
    onInterruptAndListen: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(enabled = true) { onClose() }

    val cyan = MaterialTheme.colorScheme.primary
    val blue = MaterialTheme.colorScheme.secondary
    val mint = MaterialTheme.colorScheme.tertiary

    val activeColor = when {
        isListening -> mint
        isSpeaking -> cyan
        aiState is AiUiState.Thinking -> blue
        else -> cyan
    }

    val infiniteTransition = rememberInfiniteTransition(label = "sky_orb")
    val spin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing), RepeatMode.Restart),
        label = "sky_spin",
    )
    val breathe by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sky_breathe",
    )
    val amp by animateFloatAsState(
        targetValue = when {
            isListening -> voiceAmplitude.coerceIn(0.2f, 1f)
            isSpeaking -> 0.72f * breathe
            aiState is AiUiState.Thinking -> 0.42f
            else -> 0.14f
        },
        animationSpec = tween(90),
        label = "sky_amp",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
                        MaterialTheme.colorScheme.background.copy(alpha = 0.98f),
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CutCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, activeColor.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = if (isOfflineMode) "LIVE VOICE • OFFLINE CORE" else "LIVE VOICE • NEURAL LINK",
                        style = MaterialTheme.typography.labelSmall,
                        color = activeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Text(
                    text = "J.A.R.V.I.S.",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            // Center breathing holographic orb (ChatGPT Sky-inspired fluid rings)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(260.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    activeColor.copy(alpha = 0.55f),
                                    blue.copy(alpha = 0.25f),
                                    Color.Transparent,
                                ),
                                center = c,
                                radius = r * (0.75f + amp * 0.25f),
                            ),
                            radius = r,
                            center = c,
                        )

                        rotate(spin, pivot = c) {
                            drawCircle(
                                color = cyan.copy(alpha = 0.65f),
                                radius = r * (0.64f + amp * 0.14f),
                                center = c,
                                style = Stroke(width = 3f),
                            )
                            drawCircle(
                                color = mint.copy(alpha = 0.5f),
                                radius = r * (0.74f + amp * 0.18f),
                                center = c,
                                style = Stroke(width = 1.6f),
                            )
                        }

                        // Fluid glowing inner plasma sphere
                        val innerR = r * (0.36f + amp * 0.12f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.92f),
                                    activeColor.copy(alpha = 0.85f),
                                    blue.copy(alpha = 0.45f),
                                ),
                                center = Offset(c.x - innerR * 0.18f, c.y - innerR * 0.18f),
                                radius = innerR * 1.25f,
                            ),
                            radius = innerR,
                            center = c,
                        )
                    }
                    Icon(
                        imageVector = if (isSpeaking) Icons.Default.GraphicEq else Icons.Default.Mic,
                        contentDescription = "Live voice status",
                        tint = MaterialTheme.colorScheme.background,
                        modifier = Modifier.size(40.dp),
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = when {
                        isListening -> "Listening..."
                        aiState is AiUiState.Thinking -> "Thinking & executing..."
                        isSpeaking -> "Speaking..."
                        else -> "Standby — speak anytime"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = activeColor,
                )

                Spacer(modifier = Modifier.height(10.dp))

                val caption = when {
                    partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                    aiState is AiUiState.Ready -> aiState.text
                    aiState is AiUiState.Streaming -> aiState.partialText
                    else -> "Speak naturally in English or Telugu. Commands execute across apps automatically."
                }
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            // Bottom circular controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                    border = BorderStroke(1.5.dp, activeColor),
                ) {
                    IconButton(
                        onClick = onInterruptAndListen,
                        modifier = Modifier.size(64.dp).testTag("sky_voice_mic_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Speak now",
                            tint = activeColor,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(64.dp).testTag("sky_voice_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Exit Live Voice Mode",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }
    }
}
