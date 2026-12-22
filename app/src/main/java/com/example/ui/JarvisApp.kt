package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.CodeBlackLockoutOverlay
import com.example.ui.screens.PermissionSetupScreen
import com.example.ui.screens.PureVoiceHudScreen
import com.example.ui.screens.SystemVaultSheet
import com.example.ui.theme.JarvisTheme
import com.example.viewmodel.JarvisViewModel
import kotlinx.coroutines.delay

@Composable
fun JarvisApp(viewModel: JarvisViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val voiceAmplitude by viewModel.voiceAmplitude.collectAsStateWithLifecycle()
    val isOfflineMode by viewModel.isOfflineMode.collectAsStateWithLifecycle()
    val ramHistory by viewModel.ramHistory.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val dailySuggestions by viewModel.dailySuggestions.collectAsStateWithLifecycle()
    val chatHistory by viewModel.chatHistory.collectAsStateWithLifecycle()
    val protocols by viewModel.protocols.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val radarState by viewModel.radarState.collectAsStateWithLifecycle()
    val selectedSector by viewModel.selectedSector.collectAsStateWithLifecycle()
    val codeBlackActive by viewModel.codeBlackActive.collectAsStateWithLifecycle()
    val codeBlackBreaches by viewModel.codeBlackBreachCount.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val showSetupSheet by viewModel.showSetupSheet.collectAsStateWithLifecycle()
    val showVaultSheet by viewModel.showVaultSheet.collectAsStateWithLifecycle()

    var vaultInitialSection by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onStartLifecycle()
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.refreshPermissions()
                    viewModel.ensureVoiceServiceReady()
                }
                Lifecycle.Event.ON_STOP -> viewModel.onStopLifecycle()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(3000L)
            viewModel.dismissBanner()
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshPermissions()
        if (granted) {
            viewModel.ensureVoiceServiceReady()
            viewModel.toggleVoiceListening()
        }
    }

    val triggerMicOrRequest: () -> Unit = {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            viewModel.toggleVoiceListening()
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    JarvisTheme(
        suitAccent = settings.suitAccent,
        codeBlackActive = codeBlackActive,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            when {
                codeBlackActive -> {
                    CodeBlackLockoutOverlay(
                        breachCount = codeBlackBreaches,
                        onDisarmAttempt = { pin -> viewModel.attemptDisarmCodeBlack(pin) },
                    )
                }

                // One-Time First-Run System Activation Wizard (or opened from CONFIG)
                showSetupSheet || (!settings.setupWizardCompleted && !permissions.allGranted) -> {
                    PermissionSetupScreen(
                        permissions = permissions,
                        canDismiss = settings.setupWizardCompleted || permissions.microphone,
                        onRefreshPermissions = {
                            viewModel.refreshPermissions()
                            viewModel.ensureVoiceServiceReady()
                        },
                        onCompleteSetup = { viewModel.closeSetupSheet() },
                    )
                }

                showVaultSheet -> {
                    SystemVaultSheet(
                        settings = settings,
                        permissions = permissions,
                        chatHistory = chatHistory,
                        protocols = protocols,
                        installedApps = installedApps,
                        radarState = radarState,
                        selectedSector = selectedSector,
                        initialSection = vaultInitialSection,
                        onOpenPermissionsSetup = { viewModel.openSetupSheet() },
                        onEngageCodeBlack = { viewModel.engageCodeBlack() },
                        onSelectSector = { viewModel.selectRadarSector(it) },
                        onRefreshRadar = { viewModel.refreshRadar(it) },
                        onRunProtocol = { viewModel.sendCommand(it.commandPrompt) },
                        onAddProtocol = { t, s, p -> viewModel.addCustomProtocol(t, s, p) },
                        onDeleteProtocol = { viewModel.deleteProtocol(it) },
                        onAnalyzeImageUri = { uri, p -> viewModel.analyzeImageWithUri(uri, p) },
                        onLaunchApp = { viewModel.launchApp(it) },
                        onSetLanguage = { viewModel.setVoiceLanguage(it) },
                        onSetSuitAccent = { viewModel.setSuitAccent(it) },
                        onClearLogs = { viewModel.clearChatHistory() },
                        onClose = { viewModel.closeVaultSheet() },
                    )
                }

                else -> {
                    PureVoiceHudScreen(
                        telemetry = telemetry,
                        aiState = aiState,
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        partialTranscript = partialTranscript,
                        voiceAmplitude = voiceAmplitude,
                        isOfflineMode = isOfflineMode,
                        ramHistory = ramHistory,
                        permissions = permissions,
                        dailySuggestions = dailySuggestions,
                        suitAccent = settings.suitAccent,
                        onTapVoice = triggerMicOrRequest,
                        onSendCommand = { viewModel.sendCommand(it) },
                        onOpenApps = {
                            vaultInitialSection = 3
                            viewModel.openVaultSheet()
                        },
                        onOpenSetup = { viewModel.openSetupSheet() },
                        onCycleTheme = { viewModel.cycleSuitAccent() },
                        onOpenRadar = {
                            vaultInitialSection = 1
                            viewModel.openVaultSheet()
                        },
                        onOpenVault = {
                            vaultInitialSection = 2
                            viewModel.openVaultSheet()
                        },
                        onOpenCamera = { viewModel.openCamera() },
                        onOpenDialer = { viewModel.openDialer() },
                    )
                }
            }

            // Crisp QLED status toast
            AnimatedVisibility(
                visible = statusBanner != null && !codeBlackActive,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 56.dp, start = 16.dp, end = 16.dp),
            ) {
                Surface(
                    shape = CutCornerShape(6.dp),
                    color = Color.Black,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.clickable { viewModel.dismissBanner() },
                ) {
                    Text(
                        text = statusBanner.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}
