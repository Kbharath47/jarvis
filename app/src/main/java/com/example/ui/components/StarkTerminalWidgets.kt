package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.ShareTechMonoFamily
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ambient 60/120fps Hacking Cyber-Matrix backdrop with falling binary/hex streaks
 * and an active laser telemetry scanline over pure #000000 AMOLED black.
 */
@Composable
fun HackingMatrixBackdrop(
    isActivePulse: Boolean,
    modifier: Modifier = Modifier,
) {
    val cyan = MaterialTheme.colorScheme.primary
    val crimson = MaterialTheme.colorScheme.tertiary
    val transition = rememberInfiniteTransition(label = "hacking_matrix")
    val fallProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "matrix_fall",
    )
    val scanSweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3100, easing = LinearEasing), RepeatMode.Restart),
        label = "laser_sweep",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val cols = 16
        val colW = size.width / cols
        for (c in 0 until cols) {
            val speed = 1f + (c % 4) * 0.35f
            val offsetY = ((fallProgress * speed + c * 0.19f) % 1.25f) * size.height - size.height * 0.15f
            val isRed = c % 5 == 0
            val streamColor = if (isRed) crimson else cyan
            val alphaBase = if (isActivePulse) 0.14f else 0.08f
            val x = c * colW + colW * 0.5f

            for (dot in 0 until 7) {
                val dy = offsetY - dot * 16f
                if (dy in 0f..size.height) {
                    val alpha = (alphaBase * (1f - dot / 7f)).coerceIn(0.01f, 0.25f)
                    drawRect(
                        color = streamColor.copy(alpha = alpha),
                        topLeft = Offset(x, dy),
                        size = Size(if (dot == 0) 3.5f else 2f, 9f),
                    )
                }
            }
        }

        // Crisp horizontal hacking radar scanline sweep
        val sweepY = scanSweep * size.height
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, cyan.copy(alpha = if (isActivePulse) 0.15f else 0.07f), Color.Transparent),
                startY = sweepY - 26f,
                endY = sweepY + 26f,
            ),
            topLeft = Offset(0f, (sweepY - 26f).coerceAtLeast(0f)),
            size = Size(size.width, 52f),
        )
    }
}

/**
 * Top iPhone-Style Dynamic Island Notch Pill integrated directly into the HUD top bar:
 * displays active persona (JARVIS / FRIDAY), user persona (Tony Stark), live voice waveform,
 * and toggles voice listening or swaps persona smoothly.
 */
@Composable
fun DynamicIslandHudPill(
    assistantName: String,
    userDisplayName: String,
    voiceBadge: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    voiceAmplitude: Float,
    partialTranscript: String,
    onTapPill: () -> Unit,
    onTogglePersona: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cyan = MaterialTheme.colorScheme.secondary
    val crimson = MaterialTheme.colorScheme.tertiary
    val isActive = isListening || isSpeaking || isThinking

    val pillWidth by animateDpAsState(
        targetValue = if (isActive) 348.dp else 284.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "island_w",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isListening -> cyan
            isThinking -> MaterialTheme.colorScheme.tertiary
            isSpeaking -> Color(0xFF00FFA3)
            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
        },
        label = "island_border",
    )

    val waveTransition = rememberInfiniteTransition(label = "island_wave")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "island_wave_phase",
    )

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .width(pillWidth)
                .heightIn(min = 48.dp)
                .clickable(onClick = onTapPill)
                .testTag("dynamic_island_hud_pill"),
            shape = RoundedCornerShape(50),
            color = Color(0xFF04070B),
            border = BorderStroke(1.25.dp, borderColor),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Left Mini Arc Reactor + Persona Switch Tap Target
                Row(
                    modifier = Modifier
                        .clickable(onClick = onTogglePersona)
                        .padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Canvas(modifier = Modifier.size(20.dp)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f
                        drawCircle(crimson, radius = r, center = c, style = Stroke(2.4f))
                        drawCircle(
                            color = if (isListening) Color.White else cyan,
                            radius = r * (0.42f + 0.14f * abs(sin(wavePhase))),
                            center = c,
                        )
                    }
                    Column {
                        Text(
                            text = assistantName,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = cyan,
                            maxLines = 1,
                        )
                        Text(
                            text = userDisplayName.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 8.sp,
                            ),
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Center Live Status / Transcript
                Text(
                    text = when {
                        isListening && partialTranscript.isNotBlank() -> partialTranscript
                        isListening -> "LISTENING (TE+EN)..."
                        isThinking -> "NEURAL MATRIX..."
                        isSpeaking -> "SPEAKING..."
                        else -> "$voiceBadge • TAP"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.sp,
                    ),
                    color = if (isActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                )

                // Right Equalizer Spectrum Bars
                Canvas(modifier = Modifier.size(width = 32.dp, height = 20.dp)) {
                    val bars = 5
                    val step = size.width / bars
                    val energy = when {
                        isListening -> voiceAmplitude.coerceIn(0.35f, 1f)
                        isSpeaking -> 0.85f
                        isThinking -> 0.65f
                        else -> 0.22f
                    }
                    for (b in 0 until bars) {
                        val mod = 0.3f + 0.7f * abs(sin(wavePhase + b * 0.95f))
                        val bh = size.height * (0.2f + energy * 0.8f * mod)
                        drawRoundRect(
                            color = if (b % 2 == 0) cyan else crimson,
                            topLeft = Offset(b * step + 1f, (size.height - bh) / 2f),
                            size = Size(step * 0.55f, bh),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Corner-bracketed Stark Terminal Window Frame with animated lock-on corner accents.
 */
@Composable
fun TerminalWindowFrame(
    windowId: String,
    modifier: Modifier = Modifier,
    showWrench: Boolean = true,
    isPulsing: Boolean = false,
    onHeaderClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val cyan = MaterialTheme.colorScheme.primary
    val crimson = MaterialTheme.colorScheme.tertiary
    val lineColor = if (isPulsing) cyan.copy(alpha = 0.72f) else cyan.copy(alpha = 0.42f)
    val bracketColor = if (isPulsing) cyan else Color.White.copy(alpha = 0.92f)

    Column(
        modifier = modifier
            .background(Color(0xD9000000))
            .drawBehind {
                val w = size.width
                val h = size.height
                drawRect(color = lineColor, style = Stroke(width = 1.dp.toPx()))
                val b = 7.dp.toPx()
                val bw = 1.8.dp.toPx()
                drawLine(bracketColor, Offset(0f, 0f), Offset(b, 0f), bw)
                drawLine(bracketColor, Offset(0f, 0f), Offset(0f, b), bw)
                drawLine(if (isPulsing) crimson else bracketColor, Offset(w - b, 0f), Offset(w, 0f), bw)
                drawLine(if (isPulsing) crimson else bracketColor, Offset(w, 0f), Offset(w, b), bw)
                drawLine(bracketColor, Offset(0f, h), Offset(b, h), bw)
                drawLine(bracketColor, Offset(0f, h - b), Offset(0f, h), bw)
                drawLine(bracketColor, Offset(w - b, h), Offset(w, h), bw)
                drawLine(bracketColor, Offset(w, h - b), Offset(w, h), bw)
            }
            .padding(5.dp),
    ) {
        if (windowId.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (onHeaderClick != null) Modifier.clickable(onClick = onHeaderClick) else Modifier)
                    .padding(horizontal = 2.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = windowId,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 1.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                if (showWrench) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f, fill = false), content = content)
    }
}

/**
 * Top-Left Terminal Kernel & Audio Spectrum Window.
 */
@Composable
fun KernelAudioSpectrumBox(
    assistantName: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    isOffline: Boolean,
    voiceAmplitude: Float,
    statusLine: String,
    modifier: Modifier = Modifier,
) {
    val cyan = MaterialTheme.colorScheme.primary
    val brightCyan = MaterialTheme.colorScheme.secondary
    val crimson = MaterialTheme.colorScheme.tertiary
    val dayStr = SimpleDateFormat("dd", Locale.getDefault()).format(Date())

    val infiniteTransition = rememberInfiniteTransition(label = "eq_bars")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "eq_phase",
    )
    val amp by animateFloatAsState(
        targetValue = when {
            isListening -> voiceAmplitude.coerceIn(0.32f, 1f)
            isSpeaking -> 0.78f
            else -> 0.18f
        },
        animationSpec = tween(70),
        label = "eq_amp",
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val barCount = 11
            val slotW = size.width / barCount
            for (i in 0 until barCount) {
                val mod = 0.3f + 0.7f * abs(sin(phase + i * 0.78f))
                val barH = size.height * (0.16f + amp * 0.72f * mod)
                val x = i * slotW + slotW * 0.22f
                drawRect(
                    color = when {
                        i % 4 == 0 -> crimson.copy(alpha = 0.22f)
                        isListening -> brightCyan.copy(alpha = 0.28f)
                        else -> cyan.copy(alpha = 0.18f)
                    },
                    topLeft = Offset(x, size.height - barH),
                    size = Size(slotW * 0.56f, barH),
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(3.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = buildString {
                    appendLine("${assistantName}_OS: ${if (isOffline) "LOCAL" else "GEMINI+JAVA"};")
                    appendLine("LANG: EN+TE+TANGLISH;")
                    appendLine("DAY_NODE: #$dayStr • A11Y;")
                    appendLine("VOICE: 24F_SWEET_NEURAL;")
                    appendLine("ISLAND: ${if (isListening) "MIC_HOT" else "ONLINE"};")
                }.trim(),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 8.5.sp,
                    lineHeight = 10.5.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = statusLine,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                color = if (isListening) crimson else brightCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Crisp Circular Telemetry Gauge matching BATTERY / STORAGE / RAM rings.
 */
@Composable
fun CircularTelemetryGauge(
    percent: Int,
    label: String,
    ringColor: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 44.dp,
) {
    val clamped = percent.coerceIn(0, 100)
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 4.dp.toPx()
            drawArc(
                color = ringColor.copy(alpha = 0.2f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke),
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = (clamped / 100f) * 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Butt),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped%",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.sp),
                color = ringColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * Live Memory Usage Grid Line Chart.
 */
@Composable
fun MemoryUsageGridChart(
    samples: List<Float>,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "NEURAL MEMORY STREAM",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, letterSpacing = 1.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(Color.Black),
        ) {
            val cols = 10
            val rows = 4
            for (c in 0..cols) {
                val x = (size.width / cols) * c
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }
            for (r in 0..rows) {
                val y = (size.height / rows) * r
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }

            if (samples.size >= 2) {
                val path = Path()
                val fillPath = Path()
                val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
                samples.forEachIndexed { idx, value ->
                    val x = idx * stepX
                    val y = size.height * (1f - value.coerceIn(0.05f, 0.98f))
                    if (idx == 0) {
                        path.moveTo(x, y)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, y)
                    } else {
                        path.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    if (idx == samples.lastIndex) {
                        fillPath.lineTo(x, size.height)
                        fillPath.close()
                    }
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.35f), Color.Transparent),
                    ),
                )
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
    }
}

/**
 * Middle CONSOLE Window combining:
 *  - Holographic cyan Stark suit schematic + vertical laser scanner sweep
 *  - Prominent Red Iron Man Helmet with bright glowing electric cyan eyes
 *  - High-FPS (60/120fps vsync) 48-particle spinning cyan-and-red holographic HUD rings
 *  - Top-right crimson targeting reticle & bottom-right Battery/Storage reactor gauge
 */
@Composable
fun SuitHologramConsole(
    batteryPct: Int,
    storagePct: Int,
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    voiceAmplitude: Float,
    modifier: Modifier = Modifier,
) {
    val cyan = MaterialTheme.colorScheme.primary
    val brightCyan = MaterialTheme.colorScheme.secondary
    val crimson = MaterialTheme.colorScheme.tertiary

    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var outerSpinDeg by remember { mutableFloatStateOf(0f) }
    var midSpinDeg by remember { mutableFloatStateOf(0f) }
    var innerSpinDeg by remember { mutableFloatStateOf(0f) }

    val speedFactor = when {
        isThinking -> 3.0f
        isListening -> 2.2f
        isSpeaking -> 1.8f
        else -> 1.0f
    }

    LaunchedEffect(speedFactor) {
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    animTimeSec += dt
                    outerSpinDeg = (outerSpinDeg + dt * 44f * speedFactor) % 360f
                    midSpinDeg = (midSpinDeg - dt * 72f * speedFactor + 360f) % 360f
                    innerSpinDeg = (innerSpinDeg + dt * 118f * speedFactor) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    val ampSmooth by animateFloatAsState(
        targetValue = when {
            isListening -> voiceAmplitude.coerceIn(0.28f, 1f)
            isSpeaking -> 0.76f
            isThinking -> 0.58f
            else -> 0.16f
        },
        animationSpec = tween(55),
        label = "holo_amp",
    )
    val eyePulse = 0.80f + 0.20f * abs(sin(animTimeSec * if (isListening || isSpeaking) 7.5f else 3.2f))

    val particleSeeds = remember {
        List(48) { idx ->
            floatArrayOf(
                (idx * 7.5f),
                0.76f + (idx % 5) * 0.052f,
                if (idx % 3 == 0) 1.35f else 0.85f,
                if (idx % 2 == 0) 1f else -1f,
                1.3f + (idx % 4) * 0.55f,
                (idx % 3).toFloat(),
            )
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        Row(
            modifier = Modifier.fillMaxSize().padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left: Holographic Suit Wireframe + Laser Scanner Sweep + Dual-Tone Radar Ring
            Box(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_suit_wireframe_1797963331183),
                    contentDescription = "Stark holographic suit schematic",
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(cyan, BlendMode.Modulate),
                    modifier = Modifier.fillMaxSize(),
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Vertical hacking scanner laser sweeping suit wireframe
                    val scanY = ((animTimeSec * 0.45f) % 1f) * size.height
                    drawLine(
                        color = brightCyan.copy(alpha = 0.7f),
                        start = Offset(size.width * 0.12f, scanY),
                        end = Offset(size.width * 0.88f, scanY),
                        strokeWidth = 2.2f,
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, brightCyan.copy(alpha = 0.16f), Color.Transparent),
                            startY = scanY - 18f,
                            endY = scanY + 18f,
                        ),
                        topLeft = Offset(size.width * 0.12f, (scanY - 18f).coerceAtLeast(0f)),
                        size = Size(size.width * 0.76f, 36f),
                    )

                    val radarC = Offset(size.width * 0.24f, size.height * 0.72f)
                    val radarR = minOf(size.width, size.height) * 0.23f
                    rotate(outerSpinDeg * 1.4f, pivot = radarC) {
                        drawCircle(cyan.copy(alpha = 0.75f), radarR, radarC, style = Stroke(2f))
                        drawArc(
                            color = brightCyan,
                            startAngle = 0f,
                            sweepAngle = 78f,
                            useCenter = false,
                            topLeft = Offset(radarC.x - radarR * 0.82f, radarC.y - radarR * 0.82f),
                            size = Size(radarR * 1.64f, radarR * 1.64f),
                            style = Stroke(3.5f),
                        )
                        drawArc(
                            color = crimson,
                            startAngle = 180f,
                            sweepAngle = 54f,
                            useCenter = false,
                            topLeft = Offset(radarC.x - radarR * 0.82f, radarC.y - radarR * 0.82f),
                            size = Size(radarR * 1.64f, radarR * 1.64f),
                            style = Stroke(3.2f),
                        )
                    }
                    for (p in 0 until 14) {
                        val a = ((p * 25.7f + midSpinDeg * 1.2f) * PI / 180.0)
                        val pr = radarR * (0.55f + (p % 3) * 0.20f)
                        drawCircle(
                            color = if (p % 2 == 0) brightCyan else crimson,
                            radius = 2.1f,
                            center = Offset(
                                radarC.x + (cos(a) * pr).toFloat(),
                                radarC.y + (sin(a) * pr).toFloat(),
                            ),
                        )
                    }
                    drawCircle(cyan.copy(alpha = 0.45f), radarR * 0.5f, radarC, style = Stroke(1.5f))
                }
            }

            // Center-Right: Central Glowing Red Iron Man Helmet inside High-FPS 48-Particle Holographic Rings
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier.size(144.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_jarvis_suit_icon),
                            contentDescription = "Iron Man suit core",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val r = size.minDimension / 2f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.68f to Color.Transparent,
                                    0.97f to Color.Black,
                                    center = c,
                                    radius = r,
                                ),
                                radius = r,
                                center = c,
                            )

                            val boost = (0.78f + ampSmooth * 0.22f) * eyePulse
                            val eyeY = c.y - r * 0.26f
                            val eyeXOff = r * 0.14f
                            val eyeW = r * 0.14f
                            val eyeH = r * 0.06f
                            listOf(c.x - eyeXOff, c.x + eyeXOff).forEach { ex ->
                                drawOval(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = boost),
                                            brightCyan.copy(alpha = 0.94f * boost),
                                            Color.Transparent,
                                        ),
                                        center = Offset(ex, eyeY),
                                        radius = eyeW * 1.4f,
                                    ),
                                    topLeft = Offset(ex - eyeW, eyeY - eyeH * 1.6f),
                                    size = Size(eyeW * 2f, eyeH * 3.2f),
                                )
                            }
                        }
                    }

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f

                        rotate(degrees = outerSpinDeg, pivot = c) {
                            val outerTickR = r * 0.98f
                            for (i in 0 until 72) {
                                val rad = (i * 5f) * PI / 180.0
                                val isMajor = i % 6 == 0
                                val len = if (isMajor) 9f else 4.2f
                                drawLine(
                                    color = if (i % 2 == 0) brightCyan.copy(alpha = if (isMajor) 0.95f else 0.55f)
                                    else crimson.copy(alpha = if (isMajor) 0.95f else 0.55f),
                                    start = Offset(
                                        c.x + (cos(rad) * (outerTickR - len)).toFloat(),
                                        c.y + (sin(rad) * (outerTickR - len)).toFloat(),
                                    ),
                                    end = Offset(
                                        c.x + (cos(rad) * outerTickR).toFloat(),
                                        c.y + (sin(rad) * outerTickR).toFloat(),
                                    ),
                                    strokeWidth = if (isMajor) 2.2f else 1.1f,
                                    cap = StrokeCap.Square,
                                )
                            }

                            val arcBox1 = Size(r * 1.84f, r * 1.84f)
                            val arcTL1 = Offset(c.x - arcBox1.width / 2f, c.y - arcBox1.height / 2f)
                            for (s in 0 until 6) {
                                drawArc(
                                    color = if (s % 2 == 0) brightCyan else crimson,
                                    startAngle = s * 60f + 6f,
                                    sweepAngle = 36f,
                                    useCenter = false,
                                    topLeft = arcTL1,
                                    size = arcBox1,
                                    style = Stroke(width = 3.2f, cap = StrokeCap.Round),
                                )
                            }
                        }

                        rotate(degrees = midSpinDeg, pivot = c) {
                            val arcBox2 = Size(r * 1.62f, r * 1.62f)
                            val arcTL2 = Offset(c.x - arcBox2.width / 2f, c.y - arcBox2.height / 2f)
                            for (s in 0 until 8) {
                                drawArc(
                                    color = if (s % 2 == 0) crimson else cyan,
                                    startAngle = s * 45f + 5f,
                                    sweepAngle = 24f,
                                    useCenter = false,
                                    topLeft = arcTL2,
                                    size = arcBox2,
                                    style = Stroke(width = if (s % 2 == 0) 3.8f else 2.4f, cap = StrokeCap.Square),
                                )
                            }
                        }

                        rotate(degrees = innerSpinDeg, pivot = c) {
                            val innerR = r * 0.71f
                            drawCircle(
                                color = if (isListening) brightCyan.copy(alpha = 0.85f) else crimson.copy(alpha = 0.75f),
                                radius = innerR,
                                center = c,
                                style = Stroke(1.8f),
                            )
                            for (k in 0 until 36) {
                                val rad = (k * 10f) * PI / 180.0
                                val wave = 0.3f + 0.7f * abs(sin(rad * 4.0 + animTimeSec * 8.0))
                                val spikeLen = 3f + ampSmooth * 11f * wave.toFloat()
                                drawLine(
                                    color = if (k % 2 == 0) brightCyan else crimson,
                                    start = Offset(
                                        c.x + (cos(rad) * innerR).toFloat(),
                                        c.y + (sin(rad) * innerR).toFloat(),
                                    ),
                                    end = Offset(
                                        c.x + (cos(rad) * (innerR + spikeLen)).toFloat(),
                                        c.y + (sin(rad) * (innerR + spikeLen)).toFloat(),
                                    ),
                                    strokeWidth = 1.6f,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }

                        particleSeeds.forEachIndexed { idx, seed ->
                            val baseDeg = seed[0]
                            val rFrac = seed[1] + 0.025f * sin(animTimeSec * 3.5f + idx)
                            val spd = seed[2] * speedFactor
                            val dir = seed[3]
                            val pSize = seed[4] * (0.85f + 0.4f * ampSmooth)
                            val channel = seed[5].toInt()

                            val angleDeg = baseDeg + animTimeSec * 58f * spd * dir
                            val rad = angleDeg * PI / 180.0
                            val pr = r * rFrac
                            val px = c.x + (cos(rad) * pr).toFloat()
                            val py = c.y + (sin(rad) * pr).toFloat()

                            val trailRad = (angleDeg - 6f * dir) * PI / 180.0
                            val tx = c.x + (cos(trailRad) * pr).toFloat()
                            val ty = c.y + (sin(trailRad) * pr).toFloat()

                            val pColor = when (channel) {
                                0 -> brightCyan
                                1 -> crimson
                                else -> Color.White.copy(alpha = 0.85f)
                            }
                            drawLine(
                                color = pColor.copy(alpha = 0.45f),
                                start = Offset(tx, ty),
                                end = Offset(px, py),
                                strokeWidth = pSize * 0.9f,
                                cap = StrokeCap.Round,
                            )
                            drawCircle(
                                color = pColor,
                                radius = pSize,
                                center = Offset(px, py),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "STORAGE",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = cyan,
                        )
                        Text(
                            text = "$storagePct%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "NEURAL DISK",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    CircularTelemetryGauge(
                        percent = batteryPct,
                        label = "CORE",
                        ringColor = brightCyan,
                        size = 48.dp,
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(26.dp),
        ) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f
            rotate(degrees = outerSpinDeg, pivot = c) {
                drawCircle(crimson, r * 0.78f, c, style = Stroke(2f))
                drawLine(crimson, Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.5f)
                drawLine(crimson, Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.5f)
            }
        }
    }
}
