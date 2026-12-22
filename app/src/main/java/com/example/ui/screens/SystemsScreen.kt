package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.device.DeviceTelemetry
import com.example.device.InstalledAppInfo
import com.example.ui.components.HudPanelCard
import com.example.ui.components.HudSectionTitle
import com.example.ui.components.TelemetryPill

@Composable
fun SystemsScreen(
    telemetry: DeviceTelemetry,
    torchOn: Boolean,
    mediaVolumePct: Int,
    ringVolumePct: Int,
    alarmVolumePct: Int,
    installedApps: List<InstalledAppInfo>,
    onToggleTorch: () -> Unit,
    onMediaVolumeChange: (Int) -> Unit,
    onRingVolumeChange: (Int) -> Unit,
    onAlarmVolumeChange: (Int) -> Unit,
    onOpenSettingsPanel: (String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    canDrawOverlays: Boolean,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    var appQuery by remember { mutableStateOf("") }
    val filteredApps = remember(installedApps, appQuery) {
        if (appQuery.isBlank()) {
            installedApps.take(12)
        } else {
            installedApps.filter { it.label.contains(appQuery, ignoreCase = true) }.take(18)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(
                text = "SUIT & PHONE SYSTEMS",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "${telemetry.deviceName} • ${telemetry.androidVersion}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Armor Wireframe Diagnostic Card
        HudPanelCard(modifier = Modifier.fillMaxWidth()) {
            HudSectionTitle(title = "CHASSIS DIAGNOSTICS", tag = telemetry.batteryHealth)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(126.dp)
                        .height(168.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = CutCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_suit_wireframe_1797963331183),
                            contentDescription = "Armor diagnostic schematic",
                            contentScale = ContentScale.Fit,
                            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                                MaterialTheme.colorScheme.primary,
                                blendMode = androidx.compose.ui.graphics.BlendMode.Modulate,
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DiagnosticBarRow(
                        label = "ARC BATTERY",
                        valueText = "${telemetry.batteryPercent}% • ${"%.1f".format(telemetry.batteryTempC)}°C",
                        progress = (telemetry.batteryPercent / 100f).coerceIn(0f, 1f),
                        tint = if (telemetry.isCharging) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                    )
                    DiagnosticBarRow(
                        label = "MEMORY (RAM)",
                        valueText = "${"%.1f".format(telemetry.ramUsedGb)} / ${"%.1f".format(telemetry.ramTotalGb)} GB",
                        progress = telemetry.ramRatio,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    DiagnosticBarRow(
                        label = "STORAGE",
                        valueText = "${"%.0f".format(telemetry.storageUsedGb)} / ${"%.0f".format(telemetry.storageTotalGb)} GB",
                        progress = telemetry.storageRatio,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = "VOLT ${telemetry.batteryVoltageMv}mV • ${"%.2f".format(telemetry.accelGForce)}G",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Hardware Sensors Live Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TelemetryPill(
                label = "COMPASS",
                value = "${"%.0f".format(telemetry.compassHeadingDeg)}°",
                icon = Icons.Default.Explore,
                modifier = Modifier.weight(1f),
            )
            TelemetryPill(
                label = "TILT P/R",
                value = "${"%.0f".format(telemetry.pitchDeg)}°/${"%.0f".format(telemetry.rollDeg)}°",
                icon = Icons.Default.PhoneAndroid,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
            )
            TelemetryPill(
                label = "LIGHT",
                value = "${"%.0f".format(telemetry.ambientLux)} lx",
                icon = Icons.Default.LightMode,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f),
            )
        }

        // Hardware Controls: Torch + Volumes
        HudPanelCard(modifier = Modifier.fillMaxWidth()) {
            HudSectionTitle(title = "HARDWARE CONTROL", tag = "LIVE API")
            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("systems_torch_toggle")
                    .clickable(onClick = onToggleTorch),
                shape = CutCornerShape(8.dp),
                color = if (torchOn) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (torchOn) 0.9f else 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (torchOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            contentDescription = "Flashlight toggle",
                            tint = if (torchOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Rear LED Flashlight Beam",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = if (torchOn) "ACTIVE" else "OFF",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (torchOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            VolumeSliderRow("MEDIA", mediaVolumePct, Icons.Default.MusicNote, onMediaVolumeChange)
            VolumeSliderRow("RING", ringVolumePct, Icons.Default.Notifications, onRingVolumeChange)
            VolumeSliderRow("ALARM", alarmVolumePct, Icons.Default.Alarm, onAlarmVolumeChange)
        }

        // System Settings Quick Jump (One UI / S23 Ultra friendly)
        HudPanelCard(modifier = Modifier.fillMaxWidth()) {
            HudSectionTitle(title = "S23 ULTRA QUICK PANELS", tag = "ONE UI")
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PanelShortcutButton("Wi-Fi", Icons.Default.Wifi, Modifier.weight(1f)) { onOpenSettingsPanel("wifi") }
                PanelShortcutButton("Bluetooth", Icons.Default.Bluetooth, Modifier.weight(1f)) { onOpenSettingsPanel("bluetooth") }
                PanelShortcutButton("Display", Icons.Default.Brightness6, Modifier.weight(1f)) { onOpenSettingsPanel("display") }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PanelShortcutButton("Battery", Icons.Default.BatteryStd, Modifier.weight(1f)) { onOpenSettingsPanel("battery") }
                PanelShortcutButton("Overlay", Icons.Default.Memory, Modifier.weight(1f)) { onOpenSettingsPanel("overlay") }
                PanelShortcutButton("Settings", Icons.Default.Settings, Modifier.weight(1f)) { onOpenSettingsPanel("settings") }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "S23 Ultra tip: Bind Side Button double-press or Edge Panel shortcut to Jarvis for instant Iron Man HUD launch anywhere.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Android Permission & Cross-App Approval Hub (honest live status + one-tap approve)
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val micGranted = androidx.core.content.ContextCompat.checkSelfPermission(
            ctx, android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val locGranted = androidx.core.content.ContextCompat.checkSelfPermission(
            ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        HudPanelCard(modifier = Modifier.fillMaxWidth()) {
            HudSectionTitle(title = "PERMISSION APPROVAL HUB", tag = "ANDROID CONTROL")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Approve once below — Android requires explicit user consent for system overlays and cross-app control.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            PermissionStatusRow("Microphone (Wake & Voice)", micGranted) { onOpenSettingsPanel("apps") }
            PermissionStatusRow("Location (Live GPS Radar)", locGranted) { onOpenSettingsPanel("apps") }
            PermissionStatusRow("Floating Overlay (All Apps)", canDrawOverlays) { onOpenSettingsPanel("overlay") }
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("systems_accessibility_button")
                    .clickable(onClick = onOpenAccessibilitySettings),
                shape = CutCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Open Accessibility Controls",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open Accessibility Settings",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        // Installed Apps Launcher Grid
        HudPanelCard(modifier = Modifier.fillMaxWidth()) {
            HudSectionTitle(title = "APP LAUNCHER MATRIX", tag = "${installedApps.size} APPS")
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = appQuery,
                onValueChange = { appQuery = it },
                placeholder = { Text("Filter installed apps...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search apps") },
                singleLine = true,
                shape = CutCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("systems_app_search"),
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (filteredApps.isEmpty()) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "No matching launchable apps found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filteredApps.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { app ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onLaunchApp(app) },
                                    shape = CutCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Launch ${app.label}",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun DiagnosticBarRow(
    label: String,
    valueText: String,
    progress: Float,
    tint: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = tint,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    percent: Int,
    icon: ImageVector,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(48.dp),
        )
        Slider(
            value = percent.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(36.dp),
        )
    }
}

@Composable
private fun PanelShortcutButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = CutCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    onAction: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clickable(onClick = onAction),
        shape = CutCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
        border = BorderStroke(
            1.dp,
            if (granted) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (granted) "APPROVED" else "APPROVE",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

