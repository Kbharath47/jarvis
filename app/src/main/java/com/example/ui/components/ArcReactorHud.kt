package com.example.ui.components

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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.isActive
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.SuitAccent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full-screen ultra-crisp QLED Red Iron Man Helmet Core over 100% pure #000000 AMOLED black.
 * Zero muddy blur overlays — razor-sharp vector rings, reactive RMS spikes, and bright glowing visor eyes.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArcReactorOrb(
    isListening: Boolean,
    isThinking: Boolean,
    isSpeaking: Boolean,
    isCharging: Boolean,
    voiceAmplitude: Float,
    pitchDeg: Float,
    rollDeg: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    size: Dp = 340.dp,
    suitAccent: SuitAccent = SuitAccent.RED_QLED_AMOLED,
) {
    val crimson = MaterialTheme.colorScheme.primary
    val visorCyan = MaterialTheme.colorScheme.secondary
    val gold = MaterialTheme.colorScheme.tertiary

    val activeColor = when {
        isListening -> visorCyan
        isSpeaking -> crimson
        isThinking -> gold
        isCharging -> gold
        else -> crimson
    }

    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var outerAngle by remember { mutableFloatStateOf(0f) }
    var midAngle by remember { mutableFloatStateOf(360f) }
    val spinBoost = when {
        isThinking -> 2.8f
        isListening -> 2.1f
        isSpeaking -> 1.7f
        else -> 1.0f
    }
    LaunchedEffect(spinBoost) {
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    animTimeSec += dt
                    outerAngle = (outerAngle + dt * 44f * spinBoost) % 360f
                    midAngle = (midAngle - dt * 72f * spinBoost + 360f) % 360f
                }
                lastNanos = nanos
            }
        }
    }
    val eyePulse = 0.80f + 0.20f * abs(sin(animTimeSec * if (isListening || isSpeaking) 7.5f else 3.2f))

    val ampAnimated by animateFloatAsState(
        targetValue = when {
            isListening -> voiceAmplitude.coerceIn(0.22f, 1f)
            isSpeaking -> 0.72f * eyePulse
            isThinking -> 0.45f
            else -> 0.08f
        },
        animationSpec = tween(75),
        label = "amp_anim",
    )

    val parallaxX = (rollDeg.coerceIn(-25f, 25f) / 25f) * 8f
    val parallaxY = (pitchDeg.coerceIn(-25f, 25f) / 25f) * 8f
    val helmetDiameter = size * 0.74f

    val helmetColorFilter = when (suitAccent) {
        SuitAccent.RED_QLED_AMOLED -> null
        SuitAccent.STEALTH_EMERALD -> ColorFilter.tint(MaterialTheme.colorScheme.primary, BlendMode.Modulate)
        else -> null
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .testTag("arc_reactor_button")
            .semantics {
                contentDescription = when {
                    isListening -> "Jarvis listening. Tap helmet to pause or long-press for system vault."
                    isThinking -> "Jarvis processing command."
                    isSpeaking -> "Jarvis speaking. Tap helmet to interrupt."
                    else -> "Jarvis Red Helmet core. Say Jarvis anytime, tap to listen, or long-press for system vault."
                }
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, color = activeColor, radius = size / 2),
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        // Razor-sharp QLED vector HUD rings (NO blurry wide radial clouds)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = this.size.minDimension / 2f

            // Outer razor-crisp segmented targeting ring
            rotate(degrees = outerAngle, pivot = center) {
                val tickR = radius * 0.97f
                for (i in 0 until 72) {
                    val rad = (i * 5f) * PI / 180.0
                    val isMajor = i % 6 == 0
                    val innerR = tickR - if (isMajor) 14f else 6f
                    drawLine(
                        color = if (isMajor) visorCyan else crimson.copy(alpha = 0.85f),
                        start = Offset(
                            center.x + (cos(rad) * innerR).toFloat(),
                            center.y + (sin(rad) * innerR).toFloat(),
                        ),
                        end = Offset(
                            center.x + (cos(rad) * tickR).toFloat(),
                            center.y + (sin(rad) * tickR).toFloat(),
                        ),
                        strokeWidth = if (isMajor) 3f else 1.5f,
                        cap = StrokeCap.Square,
                    )
                }

                val arcSize = Size(radius * 1.82f, radius * 1.82f)
                val arcTopLeft = Offset(center.x - arcSize.width / 2f, center.y - arcSize.height / 2f)
                listOf(10f, 100f, 190f, 280f).forEachIndexed { idx, start ->
                    drawArc(
                        color = if (idx % 2 == 0) crimson else visorCyan,
                        startAngle = start,
                        sweepAngle = 54f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 3.5f, cap = StrokeCap.Square),
                    )
                }
            }

            // Counter-rotating sharp gold/cyan QLED ring
            rotate(degrees = midAngle, pivot = center) {
                val midR = radius * 0.84f
                drawCircle(
                    color = crimson.copy(alpha = 0.45f),
                    radius = midR,
                    center = center,
                    style = Stroke(width = 1.5f),
                )
                val segSize = Size(midR * 1.94f, midR * 1.94f)
                val segTL = Offset(center.x - segSize.width / 2f, center.y - segSize.height / 2f)
                for (i in 0 until 8) {
                    val col = when (i % 4) {
                        0 -> visorCyan
                        2 -> crimson
                        else -> gold.copy(alpha = 0.9f)
                    }
                    drawArc(
                        color = col,
                        startAngle = i * 45f + 8f,
                        sweepAngle = 22f,
                        useCenter = false,
                        topLeft = segTL,
                        size = segSize,
                        style = Stroke(width = 5f, cap = StrokeCap.Square),
                    )
                }
            }

            // Live sharp acoustic waveform ring
            val waveBaseR = radius * 0.77f
            for (i in 0 until 48) {
                val rad = (i * 7.5f) * PI / 180.0
                val waveMod = (0.3f + 0.7f * abs(sin(rad * 5.0 + outerAngle * 0.12))).toFloat()
                val barLen = 3f + ampAnimated * 24f * waveMod
                val barColor = when {
                    isListening -> visorCyan
                    isSpeaking -> crimson
                    isThinking -> gold
                    else -> crimson.copy(alpha = 0.7f)
                }
                drawLine(
                    color = barColor,
                    start = Offset(
                        center.x + (cos(rad) * waveBaseR).toFloat(),
                        center.y + (sin(rad) * waveBaseR).toFloat(),
                    ),
                    end = Offset(
                        center.x + (cos(rad) * (waveBaseR + barLen)).toFloat(),
                        center.y + (sin(rad) * (waveBaseR + barLen)).toFloat(),
                    ),
                    strokeWidth = 3f,
                    cap = StrokeCap.Square,
                )
            }

            // High-density orbiting cyan & crimson holographic particle swarm (48 particles)
            for (p in 0 until 48) {
                val track = radius * (0.76f + (p % 5) * 0.048f)
                val dir = if (p % 2 == 0) 1f else -1f
                val spd = if (p % 3 == 0) 1.4f else 0.85f
                val deg = p * 7.5f + animTimeSec * 62f * spd * spinBoost * dir
                val rad = deg * PI / 180.0
                val px = center.x + (cos(rad) * track).toFloat()
                val py = center.y + (sin(rad) * track).toFloat()
                val trailRad = (deg - 5.5f * dir) * PI / 180.0
                val tx = center.x + (cos(trailRad) * track).toFloat()
                val ty = center.y + (sin(trailRad) * track).toFloat()
                val col = when (p % 3) {
                    0 -> visorCyan
                    1 -> crimson
                    else -> Color.White.copy(alpha = 0.85f)
                }
                val dotR = 2.0f + (p % 3) * 0.85f
                drawLine(col.copy(alpha = 0.45f), Offset(tx, ty), Offset(px, py), strokeWidth = dotR, cap = StrokeCap.Round)
                drawCircle(col, dotR, Offset(px, py))
            }
        }

        // Full-Screen Crisp Red Iron Man Helmet + Bright Electric Visor Eyes
        Box(
            modifier = Modifier
                .offset { IntOffset(parallaxX.roundToInt(), parallaxY.roundToInt()) }
                .size(helmetDiameter)
                .clip(CircleShape)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_iron_helmet_1797964104855),
                contentDescription = "Red Iron Man helmet core",
                contentScale = ContentScale.Crop,
                colorFilter = helmetColorFilter,
                modifier = Modifier.fillMaxSize(),
            )

            // Crisp QLED edge fade into pure #000000 AMOLED black + bright pinpoint eye flares
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                val r = this.size.minDimension / 2f

                // Pure black perimeter blend so helmet melts cleanly into #000000 AMOLED screen
                drawCircle(
                    brush = Brush.radialGradient(
                        0.72f to Color.Transparent,
                        0.95f to Color.Black.copy(alpha = 0.85f),
                        1.0f to Color.Black,
                        center = c,
                        radius = r,
                    ),
                    radius = r,
                    center = c,
                )

                // Razor-sharp glowing perimeter ring
                drawCircle(
                    color = activeColor,
                    radius = r - 2f,
                    center = c,
                    style = Stroke(width = if (isListening || isSpeaking) 5f else 3f),
                )

                // Bright Electric QLED Eye Slit Glows positioned directly on the helmet visor eyes
                val eyeBoost = (0.72f + ampAnimated * 0.28f) * eyePulse
                val eyeY = c.y - r * 0.09f
                val eyeOffsetX = r * 0.24f
                val eyeW = r * 0.22f
                val eyeH = r * 0.075f

                listOf(c.x - eyeOffsetX, c.x + eyeOffsetX).forEachIndexed { idx, ex ->
                    val tilt = if (idx == 0) 8f else -8f
                    rotate(degrees = tilt, pivot = Offset(ex, eyeY)) {
                        // Crisp electric cyan QLED eye halo
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = eyeBoost),
                                    visorCyan.copy(alpha = 0.92f * eyeBoost),
                                    Color.Transparent,
                                ),
                                center = Offset(ex, eyeY),
                                radius = eyeW * 1.15f,
                            ),
                            topLeft = Offset(ex - eyeW, eyeY - eyeH * 1.6f),
                            size = Size(eyeW * 2f, eyeH * 3.2f),
                        )
                        // Razor-bright hot white core slit
                        drawOval(
                            color = Color.White.copy(alpha = 0.96f * eyeBoost),
                            topLeft = Offset(ex - eyeW * 0.55f, eyeY - eyeH * 0.55f),
                            size = Size(eyeW * 1.1f, eyeH * 1.1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HudPanelCard(
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val shape = CutCornerShape(8.dp)
    val baseModifier = modifier.drawBehind {
        val len = 16.dp.toPx()
        val stroke = 2.dp.toPx()
        drawLine(primary, Offset(size.width - len, 0f), Offset(size.width, 0f), stroke)
        drawLine(secondary, Offset(0f, size.height), Offset(len, size.height), stroke)
    }

    Surface(
        modifier = if (onClick != null) baseModifier.clickable(onClick = onClick) else baseModifier,
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            content = content,
        )
    }
}

@Composable
fun TelemetryPill(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CutCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun HudSectionTitle(
    title: String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val barColor = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(
                modifier = Modifier
                    .width(4.dp)
                    .height(14.dp)
                    .drawBehind { drawRect(barColor) },
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = tag,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}
