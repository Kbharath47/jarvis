package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessageEntity
import com.example.data.JarvisSettings
import com.example.data.ProtocolEntity
import com.example.device.InstalledAppInfo
import com.example.device.VoiceLanguage
import com.example.radar.RadarSector
import com.example.radar.RadarUiState
import com.example.system.SystemPermissionSnapshot
import com.example.ui.components.HudPanelCard
import com.example.ui.components.HudSectionTitle
import com.example.ui.theme.SuitAccent

/**
 * Stark System Vault & Matrix Overlay opened from the tactical dock
 * (APPS, RADAR, VAULT) or voice commands ("Jarvis, open vault / open radar").
 */
@Composable
fun SystemVaultSheet(
    settings: JarvisSettings,
    permissions: SystemPermissionSnapshot,
    chatHistory: List<ChatMessageEntity>,
    protocols: List<ProtocolEntity>,
    installedApps: List<InstalledAppInfo>,
    radarState: RadarUiState,
    selectedSector: RadarSector,
    initialSection: Int = 0,
    onOpenPermissionsSetup: () -> Unit,
    onEngageCodeBlack: () -> Unit,
    onSelectSector: (RadarSector) -> Unit,
    onRefreshRadar: (Boolean) -> Unit,
    onRunProtocol: (ProtocolEntity) -> Unit,
    onAddProtocol: (String, String, String) -> Unit,
    onDeleteProtocol: (ProtocolEntity) -> Unit,
    onAnalyzeImageUri: (Uri, String) -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onSetLanguage: (VoiceLanguage) -> Unit,
    onSetSuitAccent: (SuitAccent) -> Unit,
    onClearLogs: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(enabled = true) { onClose() }
    var section by remember(initialSection) { mutableIntStateOf(initialSection) }
    var appFilter by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onAnalyzeImageUri(uri, "Scan and analyze this image concisely.")
            onClose()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "J.A.R.V.I.S. SYSTEM VAULT",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "PERMISSIONS ${permissions.allGrantedCount}/${permissions.totalCount} • TERMINAL ACCESS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("vault_close_button"),
            ) {
                Icon(Icons.Default.Close, contentDescription = "Return to Terminal HUD", tint = MaterialTheme.colorScheme.primary)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            VaultTabChip("SYS", section == 0, Modifier.weight(1f)) { section = 0 }
            VaultTabChip("RADAR", section == 1, Modifier.weight(1f)) { section = 1 }
            VaultTabChip("LOGS (${chatHistory.size})", section == 2, Modifier.weight(1.1f)) { section = 2 }
            VaultTabChip("APPS (${installedApps.size})", section == 3, Modifier.weight(1.1f)) { section = 3 }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (section) {
            1 -> RadarScreen(
                radarState = radarState,
                selectedSector = selectedSector,
                protocols = protocols,
                onSelectSector = onSelectSector,
                onRefreshRadar = onRefreshRadar,
                onRunProtocol = {
                    onRunProtocol(it)
                    onClose()
                },
                onAddProtocol = onAddProtocol,
                onDeleteProtocol = onDeleteProtocol,
                modifier = Modifier.weight(1f),
            )
            2 -> Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f),
                        shape = CutCornerShape(8.dp),
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("VISION SCAN")
                    }
                    OutlinedButton(
                        onClick = onClearLogs,
                        modifier = Modifier.weight(1f),
                        shape = CutCornerShape(8.dp),
                    ) {
                        Text("CLEAR LOGS")
                    }
                }
                chatHistory.asReversed().take(30).forEach { msg ->
                    HudPanelCard(modifier = Modifier.fillMaxWidth()) {
                        HudSectionTitle(
                            title = if (msg.role == "user") "VOICE COMMAND" else "J.A.R.V.I.S.",
                            tag = msg.actionBadge ?: "",
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(msg.content, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            3 -> Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = appFilter,
                    onValueChange = { appFilter = it },
                    placeholder = { Text("Search installed apps...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apps_search_field"),
                )
                val filteredApps = remember(installedApps, appFilter) {
                    val q = appFilter.trim()
                    if (q.isEmpty()) installedApps
                    else installedApps.filter {
                        it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filteredApps, key = { it.packageName }) { appInfo ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onLaunchApp(appInfo)
                                    onClose()
                                },
                            shape = CutCornerShape(6.dp),
                            color = Color.Black,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Apps,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appInfo.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = appInfo.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HudPanelCard(modifier = Modifier.fillMaxWidth()) {
                    HudSectionTitle(title = "SYSTEM PERMISSIONS", tag = "${permissions.allGrantedCount}/${permissions.totalCount}")
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onOpenPermissionsSetup,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("OPEN PERMISSION ACTIVATION WIZARD")
                    }
                }

                HudPanelCard(modifier = Modifier.fillMaxWidth()) {
                    HudSectionTitle(title = "VOICE LANGUAGE", tag = settings.voiceLanguage.shortLabel)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VoiceLanguage.entries.forEach { lang ->
                            val selected = lang == settings.voiceLanguage
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSetLanguage(lang) },
                                shape = CutCornerShape(6.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Black,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline),
                            ) {
                                Text(
                                    text = lang.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                )
                            }
                        }
                    }
                }

                HudPanelCard(modifier = Modifier.fillMaxWidth()) {
                    HudSectionTitle(title = "DISPLAY MODE", tag = settings.suitAccent.code)
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SuitAccent.entries.forEach { accent ->
                            val selected = accent == settings.suitAccent
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onSetSuitAccent(accent) },
                                shape = CutCornerShape(6.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Black,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(accent.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(accent.code, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onClose()
                        onEngageCodeBlack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("ENGAGE CODE BLACK SECURITY")
                }
            }
        }
    }
}

@Composable
private fun VaultTabChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = CutCornerShape(6.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Black,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            maxLines = 1,
        )
    }
}
