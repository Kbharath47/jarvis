package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.example.ai.AiUiState
import com.example.ai.ProactiveSuggestion
import com.example.data.ActivityEventEntity
import com.example.data.ChatMessageEntity
import com.example.data.JarvisSettings
import com.example.data.ProtocolEntity
import com.example.device.DeviceTelemetry
import com.example.device.InstalledAppInfo
import com.example.device.VoiceLanguage
import com.example.device.VoiceProfile
import com.example.radar.RadarSector
import com.example.radar.RadarUiState
import com.example.system.JarvisRuntimeController
import com.example.system.SystemPermissionSnapshot
import com.example.ui.theme.SuitAccent
import kotlinx.coroutines.flow.StateFlow

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val runtime = JarvisRuntimeController.getInstance(application)

    val settings: StateFlow<JarvisSettings> = runtime.settings
    val telemetry: StateFlow<DeviceTelemetry> = runtime.telemetry
    val isListening: StateFlow<Boolean> = runtime.isListening
    val isSpeaking: StateFlow<Boolean> = runtime.isSpeaking
    val partialTranscript: StateFlow<String> = runtime.partialTranscript
    val voiceAmplitude: StateFlow<Float> = runtime.voiceAmplitude
    val aiState: StateFlow<AiUiState> = runtime.aiState
    val isOfflineMode: StateFlow<Boolean> = runtime.isOfflineMode
    val ramHistory: StateFlow<List<Float>> = runtime.ramHistory
    val permissions: StateFlow<SystemPermissionSnapshot> = runtime.permissions
    val dailySuggestions: StateFlow<List<ProactiveSuggestion>> = runtime.dailySuggestions
    val chatHistory: StateFlow<List<ChatMessageEntity>> = runtime.chatHistory
    val protocols: StateFlow<List<ProtocolEntity>> = runtime.protocols
    val activityEvents: StateFlow<List<ActivityEventEntity>> = runtime.activityEvents
    val installedApps: StateFlow<List<InstalledAppInfo>> = runtime.installedApps
    val radarState: StateFlow<RadarUiState> = runtime.radarState
    val selectedSector: StateFlow<RadarSector> = runtime.selectedSector
    val codeBlackActive: StateFlow<Boolean> = runtime.codeBlackActive
    val codeBlackBreachCount: StateFlow<Int> = runtime.codeBlackBreachCount
    val statusBanner: StateFlow<String?> = runtime.statusBanner
    val showSetupSheet: StateFlow<Boolean> = runtime.showSetupSheet
    val showVaultSheet: StateFlow<Boolean> = runtime.showVaultSheet
    val requestedVaultTab: StateFlow<Int> = runtime.requestedVaultTab

    fun onStartLifecycle() = runtime.onUiStarted()
    fun onStopLifecycle() = runtime.onUiStopped()
    fun refreshPermissions() = runtime.refreshPermissionSnapshot()
    fun ensureVoiceServiceReady() = runtime.ensureVoiceServiceOrInAppLoop()

    fun toggleVoiceListening() = runtime.toggleDirectVoiceListening()
    fun sendCommand(prompt: String) = runtime.processCommand(prompt, speakReply = true)
    fun analyzeImageWithUri(uri: Uri, prompt: String) = runtime.analyzeImageWithUri(uri, prompt)
    fun dismissBanner() = runtime.dismissBanner()

    fun openSetupSheet() = runtime.openSetupOverlay()
    fun closeSetupSheet() = runtime.closeSetupOverlay()
    fun openVaultSheet(tab: Int = 0) = runtime.openVaultOverlay(tab)
    fun closeVaultSheet() = runtime.closeVaultOverlay()

    fun openCamera() = runtime.openCamera()
    fun openDialer() = runtime.openDialer()
    fun launchApp(appInfo: InstalledAppInfo) = runtime.launchInstalledApp(appInfo.packageName)
    fun cycleSuitAccent() = runtime.cycleSuitAccent()

    fun selectRadarSector(sector: RadarSector) = runtime.selectRadarSector(sector)
    fun refreshRadar(useGps: Boolean) = runtime.refreshRadar(useGps)
    fun addCustomProtocol(t: String, s: String, p: String) = runtime.addCustomProtocol(t, s, p)
    fun deleteProtocol(protocol: ProtocolEntity) = runtime.deleteProtocol(protocol)
    fun clearChatHistory() = runtime.clearChatHistory()

    fun engageCodeBlack() = runtime.engageCodeBlack()
    fun attemptDisarmCodeBlack(pin: String): Boolean = runtime.attemptDisarmCodeBlack(pin)

    fun setSuitAccent(accent: SuitAccent) = runtime.setSuitAccent(accent)
    fun setVoiceLanguage(lang: VoiceLanguage) = runtime.setVoiceLanguage(lang)
    fun setVoiceProfile(profile: VoiceProfile) = runtime.setVoiceProfile(profile)
    fun setUserDisplayName(name: String) = runtime.setUserDisplayName(name)
    fun setAssistantName(name: String) = runtime.setAssistantName(name)
    fun setDynamicIslandEnabled(enabled: Boolean) = runtime.setDynamicIslandEnabled(enabled)
    fun setCodeBlackPin(pin: String) = runtime.setCodeBlackPin(pin)
}
