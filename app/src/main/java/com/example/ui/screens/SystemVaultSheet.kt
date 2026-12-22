package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.StarkNeuralJavaKernel
import com.example.data.ChatMessageEntity
import com.example.data.JarvisSettings
import com.example.data.ProtocolEntity
import com.example.device.InstalledAppInfo
import com.example.device.VoiceLanguage
import com.example.device.VoiceProfile
import com.example.radar.RadarSector
import com.example.radar.RadarUiState
import com.example.ui.components.HudPanelCard
import com.example.ui.components.HudSectionTitle
import com.example.ui.theme.ShareTechMonoFamily
import com.example.ui.theme.SuitAccent

/**
 * Stark System Vault, Persona Controls, Installed App Matrix & Polyglot Code Studio.
 */
@Composable
fun SystemVaultSheet(
    settings: JarvisSettings,
    chatHistory: List<ChatMessageEntity>,
    protocols: List<ProtocolEntity>,
    installedApps: List<InstalledAppInfo>,
    radarState: RadarUiState,
    selectedSector: RadarSector,
    initialSection: Int = 0,
    onEngageCodeBlack: () -> Unit,
    onSelectSector: (RadarSector) -> Unit,
    onRefreshRadar: (Boolean) -> Unit,
    onRunProtocol: (ProtocolEntity) -> Unit,
    onAddProtocol: (String, String, String) -> Unit,
    onDeleteProtocol: (ProtocolEntity) -> Unit,
    onAnalyzeImageUri: (Uri, String) -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onSetLanguage: (VoiceLanguage) -> Unit,
    onSetVoiceProfile: (VoiceProfile) -> Unit,
    onSetUserDisplayName: (String) -> Unit,
    onSetAssistantName: (String) -> Unit,
    onSetDynamicIslandEnabled: (Boolean) -> Unit,
    onSetSuitAccent: (SuitAccent) -> Unit,
    onClearLogs: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(enabled = true) { onClose() }
    val context = LocalContext.current
    var section by remember(initialSection) { mutableIntStateOf(initialSection) }
    var appFilter by remember { mutableStateOf("") }
    var nameDraft by remember(settings.userDisplayName) { mutableStateOf(settings.userDisplayName) }
    var codePromptDraft by remember { mutableStateOf("python") }
    var activeBlueprint by remember { mutableStateOf(StarkNeuralJavaKernel.generateCodeBlueprint("python")) }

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
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "${settings.assistantName} SYSTEM VAULT",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "${settings.userDisplayName.uppercase()} • ${settings.assistantName} NEURAL OS",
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            VaultTabChip("SYS", section == 0) { section = 0 }
            VaultTabChip("RADAR", section == 1) { section = 1 }
            VaultTabChip("LOGS (${chatHistory.size})", section == 2) { section = 2 }
            VaultTabChip("APPS (${installedApps.size})", section == 3) { section = 3 }
            VaultTabChip("CODE", section == 4) { section = 4 }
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
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = CutCornerShape(8.dp),
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("VISION SCAN")
                    }
                    OutlinedButton(
                        onClick = onClearLogs,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = CutCornerShape(8.dp),
                    ) {
                        Text("CLEAR LOGS")
                    }
                }
                chatHistory.asReversed().take(30).forEach { msg ->
                    HudPanelCard(modifier = Modifier.fillMaxWidth()) {
                        HudSectionTitle(
                            title = if (msg.role == "user") settings.userDisplayName.uppercase() else settings.assistantName,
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

            4 -> Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HudPanelCard(modifier = Modifier.fillMaxWidth()) {
                    HudSectionTitle(title = "STARK POLYGLOT CODE STUDIO", tag = "JAVA + PYTHON + KT")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Built with Kotlin + Java Neural Kernel. Tap a language to inspect/copy code or ask Jarvis/Friday by voice!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StarkNeuralJavaKernel.allFeaturedBlueprints().forEach { bp ->
                            val selected = bp.language == activeBlueprint.language
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        activeBlueprint = bp
                                        codePromptDraft = bp.language.lowercase()
                                    },
                                shape = CutCornerShape(6.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Black,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline),
                            ) {
                                Text(
                                    text = bp.language,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = codePromptDraft,
                            onValueChange = { codePromptDraft = it },
                            placeholder = { Text("e.g. python api, java sort, sql...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                activeBlueprint = StarkNeuralJavaKernel.generateCodeBlueprint(codePromptDraft)
                            },
                            modifier = Modifier.height(48.dp),
                            shape = CutCornerShape(6.dp),
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                HudPanelCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${activeBlueprint.language} • ${activeBlueprint.title}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText(activeBlueprint.title, activeBlueprint.sourceCode))
                            },
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy code", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = Color(0xFF040B11),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        shape = CutCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = activeBlueprint.sourceCode,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            ),
                            color = Color(0xFF9DF7FF),
                            modifier = Modifier.padding(10.dp),
                        )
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
                    HudSectionTitle(title = "PERSONA & NAME IDENTITY", tag = settings.assistantName)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("JARVIS", "FRIDAY").forEach { persona ->
                            val selected = settings.assistantName.equals(persona, ignoreCase = true)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clickable { onSetAssistantName(persona) },
                                shape = CutCornerShape(6.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Black,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(persona, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it },
                            label = { Text("Call you (default: Tony Stark)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { onSetUserDisplayName(nameDraft) },
                            shape = CutCornerShape(6.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("SAVE")
                        }
                    }
                }

                HudPanelCard(modifier = Modifier.fillMaxWidth()) {
                    HudSectionTitle(title = "DYNAMIC ISLAND NOTCH OVERLAY", tag = if (settings.dynamicIslandEnabled) "ON" else "OFF")
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Show iPhone-style notch pill over other apps",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = settings.dynamicIslandEnabled,
                            onCheckedChange = onSetDynamicIslandEnabled,
                        )
                    }
                }

                HudPanelCard(modifier = Modifier.fillMaxWidth()) {
                    HudSectionTitle(title = "VOICE CHARACTER (24F SWEET DEFAULT)", tag = settings.voiceProfile.shortLabel)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VoiceProfile.entries.forEach { profile ->
                            val selected = profile == settings.voiceProfile
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clickable { onSetVoiceProfile(profile) },
                                shape = CutCornerShape(6.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Black,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline),
                            ) {
                                Text(
                                    text = profile.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
                                    maxLines = 1,
                                )
                            }
                        }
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
                                    .heightIn(min = 48.dp)
                                    .clickable { onSetLanguage(lang) },
                                shape = CutCornerShape(6.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Black,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline),
                            ) {
                                Text(
                                    text = lang.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 4.dp),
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
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        shape = CutCornerShape(6.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Black,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 10.dp),
            maxLines = 1,
        )
    }
}
