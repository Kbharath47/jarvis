package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Corner-bracketed Stark Terminal Window Frame matching the Aris/Jarvis reference HUD:
 * Pure #000000 AMOLED interior, hairline border, crisp white L-brackets at all 4 corners,
 * and optional top title bar (e.g. STR-48682547 / STR-70145159 / CONSOLE).
 */
@Composable
fun TerminalWindowFrame(
    windowId: String,
    modifier: Modifier = Modifier,
    showWrench: Boolean = true,
    onHeaderClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val bracketColor = Color.White.copy(alpha = 0.92f)

    Column(
        modifier = modifier
            .background(Color.Black)
            .drawBehind {
                val w = size.width
                val h = size.height
                // Hairline box border
                drawRect(color = lineColor, style = Stroke(width = 1.dp.toPx()))
                // Crisp L-brackets at all 4 corners
                val b = 7.dp.toPx()
                val bw = 1.8.dp.toPx()
                // Top-left
                drawLine(bracketColor, Offset(0f, 0f), Offset(b, 0f), bw)
                drawLine(bracketColor, Offset(0f, 0f), Offset(0f, b), bw)
                // Top-right
                drawLine(bracketColor, Offset(w - b, 0f), Offset(w, 0f), bw)
                drawLine(bracketColor, Offset(w, 0f), Offset(w, b), bw)
                // Bottom-left
                drawLine(bracketColor, Offset(0f, h), Offset(b, h), bw)
                drawLine(bracketColor, Offset(0f, h - b), Offset(0f, h), bw)
                // Bottom-right
                drawLine(bracketColor, Offset(w - b, h), Offset(w, h), bw)
                drawLine(bracketColor, Offset(w, h - b), Offset(w, h), bw)
            }
            .padding(6.dp),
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
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp),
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
 * Top-Left Terminal Kernel & Audio Spectrum Window (matches STR-48682547 in reference).
 */
@Composable
fun KernelAudioSpectrumBox(
    isListening: Boolean,
    isSpeaking: Boolean,
    isOffline: Boolean,
    voiceAmplitude: Float,
    statusLine: String,
    modifier: Modifier = Modifier,
) {
    val cyan = MaterialTheme.colorScheme.primary
    val brightCyan = MaterialTheme.colorScheme.secondary
    val dayStr = SimpleDateFormat("dd", Locale.getDefault()).format(Date())

    val infiniteTransition = rememberInfiniteTransition(label = "eq_bars")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "eq_phase",
    )
    val amp by animateFloatAsState(
        targetValue = when {
            isListening -> voiceAmplitude.coerceIn(0.28f, 1f)
            isSpeaking -> 0.72f
            else -> 0.16f
        },
        animationSpec = tween(80),
        label = "eq_amp",
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Vertical EQ bars behind subtle config code
        Canvas(modifier = Modifier.fillMaxSize()) {
            val barCount = 9
            val slotW = size.width / barCount
            for (i in 0 until barCount) {
                val mod = 0.35f + 0.65f * abs(sin(phase + i * 0.75f))
                val barH = size.height * (0.18f + amp * 0.68f * mod)
                val x = i * slotW + slotW * 0.25f
                drawRect(
                    color = if (isListening) brightCyan.copy(alpha = 0.26f) else cyan.copy(alpha = 0.16f),
                    topLeft = Offset(x, size.height - barH),
                    size = Size(slotW * 0.5f, barH),
                )
            }
            // Faint date watermark behind config text
            val r = minOf(size.width, size.height) * 0.14f
            for (k in 0..3) {
                drawCircle(
                    color = cyan.copy(alpha = 0.22f),
                    radius = r * 0.55f,
                    center = Offset(size.width * (0.18f + k * 0.22f), size.height * 0.9f),
                    style = Stroke(width = 1.5f),
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = buildString {
                    appendLine("JARVIS_CORE: ${if (isOffline) "LOCAL_AI" else "HYBRID_GEMINI"};")
                    appendLine("WAKE_LOOP: ALEXA_READY;")
                    appendLine("DAY_INDEX: $dayStr;")
                    appendLine("ACCESSIBILITY: BOUND;")
                    appendLine("TTS_PIPELINE: ${if (isSpeaking) "ACTIVE" else "STANDBY"};")
                }.trim(),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = statusLine,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = brightCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Crisp Circular Telemetry Gauge matching BATTERY / STORAGE / RAM rings in STR-70145159.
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
 * Live Memory Usage Grid Line Chart matching top-right graph in STR-70145159.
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
            text = "MEMORY USAGE",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 1.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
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
 *  - Holographic cyan Stark suit schematic + circular HUD radar
 *  - Prominent Red Iron Man Helmet with bright glowing electric cyan eyes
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

    // Vsync-locked high-frame-rate continuous clock (supports 60Hz / 120Hz displays cleanly without jitter)
    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var outerSpinDeg by remember { mutableFloatStateOf(0f) }
    var midSpinDeg by remember { mutableFloatStateOf(0f) }
    var innerSpinDeg by remember { mutableFloatStateOf(0f) }

    val speedFactor = when {
        isThinking -> 2.8f
        isListening -> 2.1f
        isSpeaking -> 1.7f
        else -> 1.0f
    }

    LaunchedEffect(speedFactor) {
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    animTimeSec += dt
                    outerSpinDeg = (outerSpinDeg + dt * 42f * speedFactor) % 360f
                    midSpinDeg = (midSpinDeg - dt * 68f * speedFactor + 360f) % 360f
                    innerSpinDeg = (innerSpinDeg + dt * 112f * speedFactor) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    val ampSmooth by animateFloatAsState(
        targetValue = when {
            isListening -> voiceAmplitude.coerceIn(0.25f, 1f)
            isSpeaking -> 0.72f
            isThinking -> 0.55f
            else -> 0.14f
        },
        animationSpec = tween(55),
        label = "holo_amp",
    )
    val eyePulse = 0.80f + 0.20f * abs(sin(animTimeSec * if (isListening || isSpeaking) 7.5f else 3.2f))

    // Deterministic high-density particle cloud seeds (48 particles across 3 orbital bands)
    val particleSeeds = remember {
        List(48) { idx ->
            floatArrayOf(
                (idx * 7.5f),                        // baseAngleDeg
                0.76f + (idx % 5) * 0.052f,          // radiusFactor (around outer-to-inner HUD shell)
                if (idx % 3 == 0) 1.35f else 0.85f,  // speedMultiplier
                if (idx % 2 == 0) 1f else -1f,       // spinDirection
                1.3f + (idx % 4) * 0.55f,            // dotSizePxBase
                (idx % 3).toFloat(),                 // colorChannel (0=brightCyan, 1=crimson, 2=white/cyan)
            )
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        Row(
            modifier = Modifier.fillMaxSize().padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left: Holographic Suit Wireframe + High-FPS Dual-Tone Radar Ring & Orbiting Particles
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
                    // High-density radar micro particles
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

            // Center-Right: Central Glowing Red Iron Man Helmet inside High-FPS Dense Cyan & Red Holographic Rings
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
                    // Inner Red Iron Man Helmet Sphere
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_iron_helmet_1797964104855),
                            contentDescription = "Red Iron Man helmet core",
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

                            // Bright Electric QLED Eyes
                            val boost = (0.78f + ampSmooth * 0.22f) * eyePulse
                            val eyeY = c.y - r * 0.09f
                            val eyeXOff = r * 0.24f
                            val eyeW = r * 0.22f
                            val eyeH = r * 0.08f
                            listOf(c.x - eyeXOff, c.x + eyeXOff).forEach { ex ->
                                drawOval(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = boost),
                                            brightCyan.copy(alpha = 0.94f * boost),
                                            Color.Transparent,
                                        ),
                                        center = Offset(ex, eyeY),
                                        radius = eyeW * 1.25f,
                                    ),
                                    topLeft = Offset(ex - eyeW, eyeY - eyeH * 1.6f),
                                    size = Size(eyeW * 2f, eyeH * 3.2f),
                                )
                                drawOval(
                                    color = Color.White,
                                    topLeft = Offset(ex - eyeW * 0.52f, eyeY - eyeH * 0.52f),
                                    size = Size(eyeW * 1.04f, eyeH * 1.04f),
                                )
                            }
                        }
                    }

                    // High-FPS, High-Particle-Density Spinning Cyan-and-Red Holographic HUD Rings
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f

                        // Layer 1: Outer 72-tick cyan & crimson telemetry graduation ring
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

                            // 6 segmented cyan & red orbital blades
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

                        // Layer 2: Counter-rotating crimson & cyan interceptor ring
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

                        // Layer 3: Inner high-speed holographic energy ring + voice-reactive spikes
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

                        // Layer 4: 48 High-Density Orbiting Cyan & Crimson Photonic Particles + Trails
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

                            // Motion trail dot slightly behind particle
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

                // Bottom-Right Battery & Storage Dial Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "BATTERY",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = cyan,
                        )
                        Text(
                            text = "$storagePct%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "STORAGE",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    CircularTelemetryGauge(
                        percent = batteryPct,
                        label = "CORE",
                        ringColor = brightCyan,
                        size = 50.dp,
                    )
                }
            }
        }

        // Top-right crimson targeting reticle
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
