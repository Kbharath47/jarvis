package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.ProtocolEntity
import com.example.radar.AircraftBlip
import com.example.radar.DEFAULT_RADAR_SECTORS
import com.example.radar.RadarSector
import com.example.radar.RadarUiState
import com.example.ui.components.HudPanelCard
import com.example.ui.components.HudSectionTitle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RadarScreen(
    radarState: RadarUiState,
    selectedSector: RadarSector,
    protocols: List<ProtocolEntity>,
    onSelectSector: (RadarSector) -> Unit,
    onRefreshRadar: (useGps: Boolean) -> Unit,
    onRunProtocol: (ProtocolEntity) -> Unit,
    onAddProtocol: (title: String, subtitle: String, prompt: String) -> Unit,
    onDeleteProtocol: (ProtocolEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onRefreshRadar(granted)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweep_deg",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "SKY RADAR & PROTOCOLS",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "LIVE OPENSKY TRANSPONDERS • STARK MACROS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row {
                IconButton(
                    onClick = {
                        val hasLoc = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasLoc) {
                            onRefreshRadar(true)
                        } else {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                )
                            )
                        }
                    },
                    modifier = Modifier.testTag("radar_gps_button"),
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = "Scan using live GPS", tint = MaterialTheme.colorScheme.secondary)
                }
                IconButton(
                    onClick = { onRefreshRadar(false) },
                    modifier = Modifier.testTag("radar_refresh_button"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh flight radar", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Sector selector chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DEFAULT_RADAR_SECTORS.forEach { sector ->
                val active = sector.id == selectedSector.id
                Surface(
                    modifier = Modifier.clickable { onSelectSector(sector) },
                    shape = CutCornerShape(6.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                ) {
                    Text(
                        text = sector.code,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }
        }

        // Live Radar Sweeping Disc
        HudPanelCard(modifier = Modifier.fillMaxWidth()) {
            val statusLabel = when (radarState) {
                RadarUiState.Idle -> "STANDBY"
                RadarUiState.Scanning -> "SCANNING"
                is RadarUiState.Live -> "${radarState.aircraft.size} CONTACTS"
                is RadarUiState.Unavailable -> "OFFLINE"
            }
            HudSectionTitle(title = selectedSector.name.uppercase(), tag = statusLabel)
            Spacer(modifier = Modifier.height(10.dp))

            val primaryColor = MaterialTheme.colorScheme.primary
            val secondaryColor = MaterialTheme.colorScheme.secondary

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_radar_backdrop_1797963312025),
                    contentDescription = "Tactical radar grid",
                    contentScale = ContentScale.Crop,
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                        MaterialTheme.colorScheme.primary,
                        blendMode = androidx.compose.ui.graphics.BlendMode.Modulate,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension * 0.45f

                    // Rotating sweep beam
                    rotate(degrees = sweepAngle, pivot = center) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to Color.Transparent,
                                0.85f to Color.Transparent,
                                1.0f to primaryColor.copy(alpha = 0.55f),
                                center = center,
                            ),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = true,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                        )
                    }

                    // Plot real OpenSky aircraft blips
                    if (radarState is RadarUiState.Live) {
                        val maxRange = radarState.rangeKm.coerceAtLeast(50.0)
                        radarState.aircraft.forEach { blip ->
                            val normDist = (blip.distanceKm / maxRange).coerceIn(0.08, 0.96).toFloat()
                            val rad = (blip.bearingDeg - 90f) * PI / 180.0
                            val bx = center.x + (cos(rad) * radius * normDist).toFloat()
                            val by = center.y + (sin(rad) * radius * normDist).toFloat()
                            drawCircle(color = secondaryColor, radius = 6f, center = Offset(bx, by))
                            drawCircle(color = secondaryColor.copy(alpha = 0.35f), radius = 14f, center = Offset(bx, by))
                        }
                    }

                    // Center user node
                    drawCircle(color = primaryColor, radius = 6f, center = center)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (radarState) {
                RadarUiState.Idle -> {
                    Text(
                        text = "Tap Refresh or GPS to scan live aircraft transponders via OpenSky Network.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RadarUiState.Scanning -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
                }
                is RadarUiState.Unavailable -> {
                    Text(
                        text = radarState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                is RadarUiState.Live -> {
                    if (radarState.aircraft.isEmpty()) {
                        Text(
                            text = "Clear skies — 0 live transponders reported inside ${radarState.sectorName} right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            radarState.aircraft.take(5).forEach { plane ->
                                AircraftRow(plane)
                            }
                        }
                    }
                }
            }
        }

        // Custom Stark Voice Protocols / Macros
        HudPanelCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HudSectionTitle(title = "STARK PROTOCOLS", tag = "${protocols.size}", modifier = Modifier.weight(1f))
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("protocol_add_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add protocol", modifier = Modifier.size(16.dp))
                    Text("NEW", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                protocols.forEach { proto ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRunProtocol(proto) },
                        shape = CutCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = proto.title,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = proto.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = proto.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (proto.isCustom) {
                                IconButton(onClick = { onDeleteProtocol(proto) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete ${proto.title}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Execute ${proto.title}",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddProtocolDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, sub, prompt ->
                onAddProtocol(title, sub, prompt)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun AircraftRow(blip: AircraftBlip) {
    Surface(
        shape = CutCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Flight,
                contentDescription = "Aircraft ${blip.callsign}",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${blip.callsign} • ${blip.country}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "ALT ${"%.0f".format(blip.altitudeMeters)}m • SPD ${"%.0f".format(blip.velocityMs * 3.6)}km/h",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "${"%.0f".format(blip.distanceKm)} km",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun AddProtocolDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Stark Protocol", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Protocol Name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Short Description") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("J.A.R.V.I.S. Command") },
                    placeholder = { Text("e.g., Turn on torch and open maps to home") },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, subtitle, prompt) },
                enabled = title.isNotBlank() && prompt.isNotBlank(),
            ) {
                Text("SAVE")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        },
    )
}
