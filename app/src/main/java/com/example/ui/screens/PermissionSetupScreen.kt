package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.system.JarvisDeviceAdminReceiver
import com.example.system.SystemPermissionHelper
import com.example.system.SystemPermissionSnapshot

/**
 * One-Time System Activation Wizard shown on install (or when summoned by voice)
 * so Android 17 Microphone FGS, Overlay, Accessibility, Device Admin, and Sensors
 * are approved once before entering the Zero-Button Pure Voice HUD.
 */
@Composable
fun PermissionSetupScreen(
    permissions: SystemPermissionSnapshot,
    canDismiss: Boolean,
    onRefreshPermissions: () -> Unit,
    onCompleteSetup: () -> Unit,
) {
    val context = LocalContext.current
    if (canDismiss) {
        BackHandler(enabled = true) { onCompleteSetup() }
    }

    val runtimePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        onRefreshPermissions()
    }

    val requestStandardRuntime: () -> Unit = {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.CAMERA)
        }.toTypedArray()
        runtimePermLauncher.launch(perms)
    }

    val activateNextStep: () -> Unit = {
        when {
            !permissions.microphone || !permissions.notifications || !permissions.location || !permissions.camera ->
                requestStandardRuntime()
            !permissions.overlay ->
                runCatching { context.startActivity(SystemPermissionHelper.overlaySettingsIntent(context)) }
            !permissions.accessibility ->
                runCatching { context.startActivity(SystemPermissionHelper.accessibilitySettingsIntent()) }
            !permissions.deviceAdmin ->
                runCatching {
                    val i = JarvisDeviceAdminReceiver.createActivateIntent(context)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(i)
                }
            !permissions.batteryUnrestricted ->
                runCatching { context.startActivity(SystemPermissionHelper.batteryOptimizationIntent(context)) }
            else -> onCompleteSetup()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "ONE-TIME SYSTEM ACTIVATION",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Approve once (${permissions.allGrantedCount}/${permissions.totalCount} active). Once enabled, J.A.R.V.I.S. runs hands-free across apps in the background with zero HUD buttons.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(4.dp))

            PermissionTile(
                title = "1. Microphone & Voice Wake",
                subtitle = "Required for Alexa-style \"Jarvis\" listening",
                icon = Icons.Default.Mic,
                granted = permissions.microphone,
                onClick = requestStandardRuntime,
            )
            PermissionTile(
                title = "2. Background Voice Notification",
                subtitle = "Keeps Android 17 voice service alive outside the app",
                icon = Icons.Default.NotificationsActive,
                granted = permissions.notifications,
                onClick = requestStandardRuntime,
            )
            PermissionTile(
                title = "3. Live GPS & Camera Torch",
                subtitle = "Airspace radar coordinates & flashlight hardware",
                icon = Icons.Default.LocationOn,
                granted = permissions.location && permissions.camera,
                onClick = requestStandardRuntime,
            )
            PermissionTile(
                title = "4. Floating Voice Orb Overlay",
                subtitle = "Shows minimal orb over WhatsApp/YouTube & unlocks background launch",
                icon = Icons.Default.Layers,
                granted = permissions.overlay,
                onClick = {
                    runCatching { context.startActivity(SystemPermissionHelper.overlaySettingsIntent(context)) }
                },
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CutCornerShape(8.dp),
                color = Color.Black,
                border = BorderStroke(
                    1.dp,
                    (if (permissions.accessibility) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                        .copy(alpha = if (permissions.accessibility) 0.7f else 0.55f),
                ),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (permissions.accessibility) Icons.Default.CheckCircle else Icons.Default.AccessibilityNew,
                            contentDescription = "Cross-App Accessibility Control",
                            tint = if (permissions.accessibility) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "5. Cross-App Accessibility Control",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (permissions.accessibility) {
                                    "Active: Voice Touch Pointer, Keypad & Cross-App Control ready"
                                } else {
                                    "Samsung/Android 13-17 blocked? Step 1: Tap App Info -> top-right 3 dots (⋮) -> Allow restricted settings. Step 2: Enable Accessibility."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (!permissions.accessibility) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    runCatching { context.startActivity(SystemPermissionHelper.appDetailsSettingsIntent(context)) }
                                },
                                shape = CutCornerShape(6.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("unlock_restricted_settings_btn"),
                            ) {
                                Text("1. APP INFO (⋮)", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = {
                                    runCatching { context.startActivity(SystemPermissionHelper.accessibilitySettingsIntent()) }
                                },
                                shape = CutCornerShape(6.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_accessibility_settings_btn"),
                            ) {
                                Text("2. ACCESSIBILITY", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            PermissionTile(
                title = "6. Device Administrator Lock",
                subtitle = "Instant voice screen lock & Code Black security enforcement",
                icon = Icons.Default.AdminPanelSettings,
                granted = permissions.deviceAdmin,
                onClick = {
                    runCatching {
                        val i = JarvisDeviceAdminReceiver.createActivateIntent(context)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(i)
                    }
                },
            )
            PermissionTile(
                title = "7. Unrestricted Background Battery",
                subtitle = "Prevents One UI from sleeping the background wake service",
                icon = Icons.Default.BatteryChargingFull,
                granted = permissions.batteryUnrestricted,
                onClick = {
                    runCatching { context.startActivity(SystemPermissionHelper.batteryOptimizationIntent(context)) }
                },
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!permissions.allGranted) {
                Button(
                    onClick = activateNextStep,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ),
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("activate_next_permission_button"),
                ) {
                    Text(
                        text = if (!permissions.microphone) "GRANT CORE VOICE PERMISSIONS" else "ACTIVATE NEXT SYSTEM CONTROL",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            OutlinedButton(
                onClick = onCompleteSetup,
                enabled = permissions.microphone,
                border = BorderStroke(
                    1.5.dp,
                    if (permissions.microphone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                ),
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("enter_pure_hud_button"),
            ) {
                Text(
                    text = if (permissions.allGranted) "ALL ACTIVE • ENTER PURE VOICE HUD" else "ENTER PURE VOICE HUD",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (permissions.microphone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PermissionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    granted: Boolean,
    onClick: () -> Unit,
) {
    val activeColor = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = CutCornerShape(8.dp),
        color = Color.Black,
        border = BorderStroke(1.dp, activeColor.copy(alpha = if (granted) 0.7f else 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else icon,
                contentDescription = title,
                tint = activeColor,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = if (granted) "ACTIVE" else "ENABLE",
                style = MaterialTheme.typography.labelSmall,
                color = activeColor,
            )
        }
    }
}
