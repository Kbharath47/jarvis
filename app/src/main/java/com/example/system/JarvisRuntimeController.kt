package com.example.system

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.ai.AiUiState
import com.example.ai.JarvisActionType
import com.example.ai.JarvisAiRepository
import com.example.ai.OfflineCommandEngine
import com.example.ai.ProactiveSuggestion
import com.example.ai.RoutineAdvisorEngine
import com.example.data.ActivityEventEntity
import com.example.data.ChatMessageEntity
import com.example.data.DEFAULT_STARK_PROTOCOLS
import com.example.data.JarvisDatabase
import com.example.data.JarvisPreferencesRepository
import com.example.data.JarvisSettings
import com.example.data.ProtocolEntity
import com.example.device.DeviceActionExecutor
import com.example.device.DeviceTelemetry
import com.example.device.DeviceTelemetryManager
import com.example.device.InstalledAppInfo
import com.example.device.JarvisVoiceEngine
import com.example.device.LiveInternetTaskEngine
import com.example.device.VoiceLanguage
import com.example.device.VoiceProfile
import com.example.radar.DEFAULT_RADAR_SECTORS
import com.example.radar.FlightRadarRepository
import com.example.radar.RadarSector
import com.example.radar.RadarUiState
import com.example.ui.theme.SuitAccent
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val TAG = "JarvisRuntime"

/**
 * Application-scoped autonomous voice & device runtime shared seamlessly between
 * the HUD Activity, Dynamic Island Notch Overlay, and [JarvisVoiceService].
 */
class JarvisRuntimeController private constructor(private val app: Application) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val db = JarvisDatabase.getInstance(app)
    private val chatDao = db.chatMessageDao()
    private val protocolDao = db.protocolDao()
    private val activityDao = db.activityEventDao()
    val prefsRepo = JarvisPreferencesRepository(app)
    private val aiRepo = JarvisAiRepository()
    val actionExecutor = DeviceActionExecutor(app)
    private val radarRepo = FlightRadarRepository()

    @Volatile
    private var hasGreetedThisSession = false

    val voiceEngine = JarvisVoiceEngine(
        context = app,
        onFinalTranscript = { transcript ->
            processCommand(transcript, speakReply = true)
        },
        onWakeWordOnly = {
            handleWakeGreeting()
        },
        onError = { message ->
            _statusBanner.value = message
        },
    )

    private val floatingOrb = FloatingOrbOverlay(
        context = app,
        onTapListen = { toggleDirectVoiceListening() },
    )

    private val telemetryManager = DeviceTelemetryManager(
        context = app,
        onPowerStateChanged = { charging, pct ->
            if (settings.value.chargingVoiceCues) {
                val user = settings.value.userDisplayName
                val cue = if (charging) {
                    "Arc core power linked. Charging at $pct percent, $user."
                } else {
                    "External power disconnected. Battery at $pct percent, $user."
                }
                _statusBanner.value = if (charging) "CHARGING • $pct%" else "BATTERY • $pct%"
                voiceEngine.speak(cue)
            }
        },
        onMotionSpike = { gForce ->
            if (_codeBlackActive.value && settings.value.motionAlertEnabled) {
                triggerCodeBlackAlarm(gForce)
            }
        },
    )

    val settings: StateFlow<JarvisSettings> = prefsRepo.settingsFlow
        .stateIn(scope, SharingStarted.Eagerly, JarvisSettings())

    val chatHistory: StateFlow<List<ChatMessageEntity>> = chatDao.observeAll()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val protocols: StateFlow<List<ProtocolEntity>> = protocolDao.observeAll()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val activityEvents: StateFlow<List<ActivityEventEntity>> = activityDao.observeRecent()
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val telemetry: StateFlow<DeviceTelemetry> = telemetryManager.telemetry
    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val partialTranscript: StateFlow<String> = voiceEngine.partialText
    val voiceAmplitude: StateFlow<Float> = voiceEngine.voiceAmplitude

    val dailySuggestions: StateFlow<List<ProactiveSuggestion>> = combine(activityEvents, telemetry) { events, tel ->
        RoutineAdvisorEngine.generateLocalSuggestions(events, tel)
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _isOfflineMode = MutableStateFlow(false)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    private val _ramHistory = MutableStateFlow(List(20) { 0.28f })
    val ramHistory: StateFlow<List<Float>> = _ramHistory.asStateFlow()

    private val _permissions = MutableStateFlow(SystemPermissionHelper.captureSnapshot(app))
    val permissions: StateFlow<SystemPermissionSnapshot> = _permissions.asStateFlow()

    private val _torchOn = MutableStateFlow(false)
    val torchOn: StateFlow<Boolean> = _torchOn.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _radarState = MutableStateFlow<RadarUiState>(RadarUiState.Idle)
    val radarState: StateFlow<RadarUiState> = _radarState.asStateFlow()

    private val _selectedSector = MutableStateFlow(DEFAULT_RADAR_SECTORS.first())
    val selectedSector: StateFlow<RadarSector> = _selectedSector.asStateFlow()

    private val _codeBlackActive = MutableStateFlow(false)
    val codeBlackActive: StateFlow<Boolean> = _codeBlackActive.asStateFlow()

    private val _codeBlackBreachCount = MutableStateFlow(0)
    val codeBlackBreachCount: StateFlow<Int> = _codeBlackBreachCount.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _showSetupSheet = MutableStateFlow(false)
    val showSetupSheet: StateFlow<Boolean> = _showSetupSheet.asStateFlow()

    private val _showVaultSheet = MutableStateFlow(false)
    val showVaultSheet: StateFlow<Boolean> = _showVaultSheet.asStateFlow()

    private val _requestedVaultTab = MutableStateFlow(0)
    val requestedVaultTab: StateFlow<Int> = _requestedVaultTab.asStateFlow()

    private val _skyDiveStatus = MutableStateFlow("")
    private var activeSkyDiveJob: Job? = null
    private var uiForeground = false
    private var toneGenerator: ToneGenerator? = null

    init {
        JarvisAccessibilityService.onPointerVisual = { x, y, label ->
            floatingOrb.showTouchPointerRipple(x, y, label)
        }
        JarvisAccessibilityService.onHighlightVisual = { l, t, r, b, label ->
            floatingOrb.showTargetHighlight(l, t, r, b, label)
        }
        scope.launch {
            if (protocolDao.count() == 0) {
                protocolDao.insertAll(DEFAULT_STARK_PROTOCOLS)
            }
        }
        scope.launch {
            settings.collect { s ->
                voiceEngine.updateSettings(
                    language = s.voiceLanguage,
                    profile = s.voiceProfile,
                    pitch = s.voicePitch,
                    rate = s.voiceRate,
                    enabled = s.ttsEnabled,
                )
                DEFAULT_RADAR_SECTORS.firstOrNull { it.id == s.radarSectorId }?.let {
                    _selectedSector.value = it
                }
            }
        }
        scope.launch {
            combine(isListening, isSpeaking, aiState, partialTranscript, combine(settings, _skyDiveStatus) { s, sd -> s to sd }) { listening, speaking, ai, partial, (s, skyStatus) ->
                val visual = when {
                    skyStatus.isNotBlank() -> FloatingOrbOverlay.OrbVisualState.SKYDIVE
                    listening -> FloatingOrbOverlay.OrbVisualState.LISTENING
                    ai is AiUiState.Thinking -> FloatingOrbOverlay.OrbVisualState.THINKING
                    speaking -> FloatingOrbOverlay.OrbVisualState.SPEAKING
                    else -> FloatingOrbOverlay.OrbVisualState.STANDBY
                }
                val caption = when {
                    skyStatus.isNotBlank() -> skyStatus
                    listening && partial.isNotBlank() -> partial
                    listening -> "Listening to ${s.userDisplayName}..."
                    ai is AiUiState.Thinking -> "Computing neural plan..."
                    ai is AiUiState.Ready && speaking -> ai.text
                    else -> ""
                }
                Triple(visual, s.assistantName, caption)
            }.collect { (visual, persona, caption) ->
                floatingOrb.updateStatus(visual, persona, caption)
            }
        }
        scope.launch {
            _installedApps.value = withContext(Dispatchers.IO) { actionExecutor.queryInstalledApps() }
        }
        scope.launch {
            while (true) {
                telemetryManager.refreshSystemSnapshot()
                val ratio = telemetryManager.telemetry.value.ramRatio.coerceIn(0.05f, 0.98f)
                _ramHistory.value = (_ramHistory.value + ratio).takeLast(24)
                val online = actionExecutor.isNetworkOnline()
                _isOfflineMode.value = !online
                voiceEngine.setPreferOffline(!online)
                delay(2500L)
            }
        }
    }

    private fun handleWakeGreeting() {
        val s = settings.value
        val first = !hasGreetedThisSession
        hasGreetedThisSession = true
        val greeting = if (first) {
            "Hi ${s.userDisplayName}! I am ${s.assistantName}, all Stark systems are online and ready for your command."
        } else {
            "Yes ${s.userDisplayName}, I am listening."
        }
        _statusBanner.value = "HI ${s.userDisplayName.uppercase()}"
        _aiState.value = AiUiState.Ready(text = greeting, actionBadge = "${s.assistantName} READY")
        voiceEngine.speak(greeting, force = true)
    }

    fun refreshPermissionSnapshot() {
        _permissions.value = SystemPermissionHelper.captureSnapshot(app)
    }

    fun onUiStarted() {
        uiForeground = true
        voiceEngine.setAppInForeground(true)
        floatingOrb.hide()
        telemetryManager.start()
        refreshPermissionSnapshot()
        ensureVoiceServiceOrInAppLoop()
    }

    fun onUiStopped() {
        uiForeground = false
        voiceEngine.setAppInForeground(false)
        val perms = SystemPermissionHelper.captureSnapshot(app)
        if (settings.value.backgroundVoiceServiceEnabled && perms.coreVoiceReady) {
            if (perms.overlay && settings.value.dynamicIslandEnabled) {
                floatingOrb.showIfPermitted()
            }
            voiceEngine.setWakeWordLoop(settings.value.wakeWordEnabled)
        } else {
            telemetryManager.stop()
            voiceEngine.setWakeWordLoop(false)
        }
    }

    fun ensureVoiceServiceOrInAppLoop() {
        val perms = SystemPermissionHelper.captureSnapshot(app)
        _permissions.value = perms
        if (!perms.microphone) return

        voiceEngine.setWakeWordLoop(settings.value.wakeWordEnabled)
        if (settings.value.backgroundVoiceServiceEnabled && perms.notifications) {
            runCatching {
                ContextCompat.startForegroundService(
                    app,
                    Intent(app, JarvisVoiceService::class.java),
                )
            }.onFailure { e ->
                Log.w(TAG, "Foreground voice service deferred until visible/permitted", e)
            }
        }
    }

    fun stopBackgroundVoiceService() {
        voiceEngine.setWakeWordLoop(false)
        floatingOrb.hide()
        runCatching { app.stopService(Intent(app, JarvisVoiceService::class.java)) }
    }

    fun stopActiveTasks() {
        activeSkyDiveJob?.cancel()
        activeSkyDiveJob = null
        _skyDiveStatus.value = ""
        voiceEngine.stopSpeaking()
    }

    fun toggleDirectVoiceListening() {
        if (activeSkyDiveJob?.isActive == true) {
            stopActiveTasks()
            _statusBanner.value = "SKYDIVE STOPPED"
        }
        if (isListening.value) {
            voiceEngine.stopListening()
        } else {
            triggerHapticTick()
            voiceEngine.startListening(awaitDirectCommand = true)
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun openSetupOverlay() {
        val intent = if (!SystemPermissionHelper.captureSnapshot(app).overlay) {
            SystemPermissionHelper.overlaySettingsIntent(app)
        } else {
            SystemPermissionHelper.accessibilitySettingsIntent()
        }
        runCatching { app.startActivity(intent) }
    }

    fun closeSetupOverlay() {
        _showSetupSheet.value = false
        scope.launch { prefsRepo.setSetupWizardCompleted(true) }
        ensureVoiceServiceOrInAppLoop()
    }

    fun openVaultOverlay(initialTab: Int = 0) {
        _showSetupSheet.value = false
        _requestedVaultTab.value = initialTab
        _showVaultSheet.value = true
        if (initialTab == 1 && _radarState.value is RadarUiState.Idle) {
            refreshRadar(useGpsIfAvailable = false)
        }
    }

    fun closeVaultOverlay() {
        _showVaultSheet.value = false
    }

    fun processCommand(rawPrompt: String, speakReply: Boolean = true) {
        val prompt = rawPrompt.trim()
        if (prompt.isBlank()) return

        val lower = prompt.lowercase()
        // Instant SkyDive / Speech interruption
        if (lower in setOf("stop", "cancel", "abort", "aapu", "aapeyi", "ruko", "stop jarvis", "stop friday", "stop skydive")) {
            stopActiveTasks()
            val msg = "Stopped, ${settings.value.userDisplayName}."
            _aiState.value = AiUiState.Ready(msg, actionBadge = "STOPPED")
            _statusBanner.value = "STOPPED"
            if (speakReply) voiceEngine.speak(msg)
            return
        }

        // Redirect any previously active SkyDive loop when a fresh command arrives
        activeSkyDiveJob?.cancel()
        activeSkyDiveJob = null
        _skyDiveStatus.value = ""

        val firstGreeting = !hasGreetedThisSession
        hasGreetedThisSession = true

        if (lower.startsWith("friday") && settings.value.assistantName != "FRIDAY" && !lower.contains("jarvis")) {
            scope.launch { prefsRepo.setAssistantName("FRIDAY") }
        } else if (lower.startsWith("jarvis") && settings.value.assistantName != "JARVIS" && !lower.contains("friday")) {
            scope.launch { prefsRepo.setAssistantName("JARVIS") }
        }

        scope.launch {
            _aiState.value = AiUiState.Thinking
            chatDao.insert(ChatMessageEntity(role = "user", content = prompt))

            telemetryManager.refreshSystemSnapshot()
            val online = actionExecutor.isNetworkOnline()
            _isOfflineMode.value = !online
            voiceEngine.setPreferOffline(!online)

            val s = settings.value
            val routineAdvice = RoutineAdvisorEngine.pickSpokenAdvice(activityEvents.value, telemetry.value)

            val localCandidate = OfflineCommandEngine.interpretOffline(
                rawPrompt = prompt,
                telemetry = telemetry.value,
                routineSuggestion = routineAdvice,
                recentEvents = activityEvents.value,
                recentMessages = chatHistory.value.takeLast(8),
                installedApps = _installedApps.value,
                userDisplayName = s.userDisplayName,
                assistantName = s.assistantName,
                isFirstGreeting = firstGreeting,
                screenSummaryProvider = {
                    JarvisAccessibilityService.instance?.readVisibleScreenSummary().orEmpty()
                },
            )

            // Detect multi-step cross-app / SkyDive UI goals so Online Gemini + Accessibility executes step-by-step
            val looksMultiStepGoal = lower.contains(" and ") ||
                lower.contains(" then ") ||
                lower.contains("search ") ||
                lower.contains("play ") ||
                lower.contains("order ") ||
                lower.contains("find ") ||
                lower.contains("check ") ||
                lower.contains("book ") ||
                lower.contains("turn on ") ||
                lower.contains("turn off ") ||
                lower.contains("enable ") ||
                lower.contains("disable ")

            val isInstantSingleHardwareAction = localCandidate.action.type != JarvisActionType.NONE &&
                localCandidate.action.type != JarvisActionType.GENERATE_CODE &&
                localCandidate.statusTag != "OFFLINE AI" &&
                (!online || !looksMultiStepGoal || localCandidate.action.type in setOf(
                    JarvisActionType.FLASHLIGHT_ON,
                    JarvisActionType.FLASHLIGHT_OFF,
                    JarvisActionType.LOCK_SCREEN,
                    JarvisActionType.TAKE_SCREENSHOT,
                    JarvisActionType.MUTE_AUDIO,
                    JarvisActionType.SET_VOLUME,
                    JarvisActionType.VOLUME_UP,
                    JarvisActionType.VOLUME_DOWN,
                    JarvisActionType.RINGER_MODE,
                    JarvisActionType.BRIGHTNESS_CONTROL,
                    JarvisActionType.GLOBAL_HOME,
                    JarvisActionType.GLOBAL_BACK,
                    JarvisActionType.GLOBAL_RECENTS,
                    JarvisActionType.GLOBAL_NOTIFICATIONS,
                    JarvisActionType.SET_USER_NAME,
                    JarvisActionType.SET_ASSISTANT_NAME,
                    JarvisActionType.DIAGNOSTICS,
                ))

            if (!online || isInstantSingleHardwareAction || localCandidate.statusTag in setOf("NEURAL CALC", "GREETING")) {
                commitResponseAndExecute(localCandidate, prompt, speakReply, badgePrefix = if (online) "CORE • " else "OFFLINE • ")
                return@launch
            }

            // Online Live Internet Data + Deep SkyDive Reasoning via Firebase AI Logic (Gemini)
            val liveWebContext = LiveInternetTaskEngine.gatherLiveWebContext(prompt)
            val recentHistory = chatHistory.value.takeLast(6).map { msg ->
                if (msg.role == "user") content("user") { text(msg.content) } else content("model") { text(msg.content) }
            }
            val appsSample = _installedApps.value.take(40).joinToString(", ") { it.label }
            val enrichedContext = buildString {
                appendLine("[USER_NAME]=${s.userDisplayName}")
                appendLine("[ASSISTANT_NAME]=${s.assistantName}")
                appendLine("[IS_FIRST_GREETING]=$firstGreeting")
                appendLine(telemetry.value.toContextSummary())
                appendLine("AccessibilityActive=${JarvisAccessibilityService.isConnected}")
                appendLine("DeviceAdminActive=${JarvisDeviceAdminReceiver.isAdminActive(app)}")
                if (appsSample.isNotBlank()) {
                    appendLine("[INSTALLED_APPS]=$appsSample")
                }
                if (liveWebContext.isNotBlank()) {
                    appendLine("[LIVE INTERNET DATA]")
                    appendLine(liveWebContext)
                }
                val uiTree = JarvisAccessibilityService.instance?.dumpInteractiveUiTree().orEmpty()
                if (uiTree.isNotBlank()) {
                    appendLine("[ACTIVE SCREEN UI NODES]")
                    appendLine(uiTree)
                }
                appendLine("[DAILY ROUTINE]")
                append(RoutineAdvisorEngine.buildRoutineContextSummary(activityEvents.value))
            }

            try {
                val reply = aiRepo.interpretCommand(
                    userPrompt = prompt,
                    telemetryContext = enrichedContext,
                    conversationHistory = recentHistory,
                )
                commitResponseAndExecute(reply, prompt, speakReply, badgePrefix = "")
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Online AI timed out — executing local neural core fallback", e)
                commitResponseAndExecute(localCandidate, prompt, speakReply, badgePrefix = "LOCAL • ")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Online AI error — executing local neural core fallback", e)
                commitResponseAndExecute(localCandidate, prompt, speakReply, badgePrefix = "LOCAL • ")
            }
        }
    }

    private suspend fun commitResponseAndExecute(
        response: com.example.ai.JarvisAiResponse,
        originalPrompt: String,
        speakReply: Boolean,
        badgePrefix: String,
    ) {
        val allActions = listOf(response.action) + response.followUpActions
        var lastResultBadge: String? = null
        var lastDetail = ""
        val executedHistory = mutableListOf<String>()

        for ((idx, act) in allActions.withIndex()) {
            if (idx > 0) delay(420L)
            val exec = executeSingleAction(act)
            if (exec != null) {
                lastResultBadge = exec.badge
                lastDetail = exec.detail
                executedHistory.add("${act.type.wireValue}(${act.target}) -> ${exec.badge}")
            }
        }

        _torchOn.value = actionExecutor.isTorchOn
        voiceEngine.extendActiveConversation(45_000L)
        if (settings.value.dynamicIslandEnabled && (response.requiresAgentLoop || response.action.type in setOf(
                JarvisActionType.OPEN_APP,
                JarvisActionType.SEARCH_YOUTUBE,
                JarvisActionType.SEARCH_WEB,
                JarvisActionType.TOGGLE_SYSTEM_SETTING,
                JarvisActionType.SEND_WHATSAPP,
                JarvisActionType.SEND_SMS,
                JarvisActionType.OPEN_MAPS,
                JarvisActionType.OPEN_URL,
            ))
        ) {
            floatingOrb.showIfPermitted()
        }
        logActivityEvent(response.action.type, response.action.target.ifBlank { originalPrompt.take(28) })

        val finalSpoken = if (response.action.type == JarvisActionType.READ_SCREEN && lastDetail.isNotBlank()) {
            lastDetail
        } else {
            response.spokenReply.ifBlank { "Executed, ${settings.value.userDisplayName}." }
        }

        val badge = badgePrefix + (lastResultBadge ?: response.statusTag)
        chatDao.insert(ChatMessageEntity(role = "jarvis", content = finalSpoken, actionBadge = badge))
        _aiState.value = AiUiState.Ready(
            text = finalSpoken,
            actionBadge = badge,
            codeSnippet = response.codeSnippet,
            codeLanguage = response.codeLanguage,
        )
        _statusBanner.value = badge
        if (speakReply) {
            voiceEngine.speak(finalSpoken)
        }

        // Launch autonomous multi-step SkyDive Screen Agent if online & Accessibility connected
        if (response.requiresAgentLoop && JarvisAccessibilityService.isConnected && actionExecutor.isNetworkOnline()) {
            val goal = response.agentGoal.ifBlank { originalPrompt }
            launchSkyDiveAgentLoop(goal = goal, initialSteps = executedHistory, speakReply = speakReply)
        }
    }

    private fun launchSkyDiveAgentLoop(
        goal: String,
        initialSteps: List<String>,
        speakReply: Boolean,
    ) {
        activeSkyDiveJob?.cancel()
        val maxSteps = 8
        val user = settings.value.userDisplayName
        val history = initialSteps.toMutableList()

        activeSkyDiveJob = scope.launch {
            try {
                floatingOrb.showIfPermitted()
                delay(1100L) // Allow target app window to load cleanly

                for (step in 1..maxSteps) {
                    if (!isActive) break
                    val a11y = JarvisAccessibilityService.instance ?: break
                    val uiTree = a11y.dumpInteractiveUiTree()

                    _skyDiveStatus.value = "STEP $step/$maxSteps • Scanning UI..."
                    val decision = aiRepo.planNextAgentStep(
                        goal = goal,
                        stepNumber = step,
                        maxSteps = maxSteps,
                        stepHistory = history,
                        liveUiTree = uiTree,
                        userDisplayName = user,
                    )

                    if (decision.done) {
                        val doneMsg = decision.finalReply.ifBlank { "Task complete, $user." }
                        _skyDiveStatus.value = "SKYDIVE COMPLETE"
                        _statusBanner.value = "SKYDIVE DONE"
                        chatDao.insert(ChatMessageEntity(role = "jarvis", content = doneMsg, actionBadge = "SKYDIVE DONE"))
                        _aiState.value = AiUiState.Ready(doneMsg, actionBadge = "SKYDIVE DONE")
                        if (speakReply) voiceEngine.speak(doneMsg)
                        delay(1600L)
                        break
                    }

                    _skyDiveStatus.value = "STEP $step/$maxSteps • ${decision.stepNarration}"
                    val result = executeSingleAction(decision.action)
                    history.add("${decision.action.type.wireValue}(${decision.action.target}) -> ${result?.badge ?: "DONE"}")
                    delay(decision.waitMs)
                }
            } catch (e: CancellationException) {
                Log.i(TAG, "SkyDive agent loop cancelled / interrupted")
            } catch (e: Exception) {
                Log.w(TAG, "SkyDive agent loop ended early", e)
            } finally {
                _skyDiveStatus.value = ""
            }
        }
    }

    private fun executeSingleAction(act: com.example.ai.JarvisAction) = actionExecutor.executeAction(
        action = act,
        onCodeBlackRequested = { engageCodeBlack() },
        onRadarRefreshRequested = {
            openVaultOverlay(initialTab = 1)
            refreshRadar(useGpsIfAvailable = false)
        },
        onOpenSetupRequested = { openSetupOverlay() },
        onOpenVaultRequested = { openVaultOverlay(initialTab = 0) },
        onOpenCodeStudioRequested = { openVaultOverlay(initialTab = 4) },
        onSetUserNameRequested = { name -> setUserDisplayName(name) },
        onSetAssistantNameRequested = { name -> setAssistantName(name) },
    )

    private fun logActivityEvent(type: JarvisActionType, label: String) {
        val category = when (type) {
            JarvisActionType.SEND_SMS, JarvisActionType.SEND_WHATSAPP, JarvisActionType.DIAL_NUMBER -> "COMMS"
            JarvisActionType.SEARCH_YOUTUBE, JarvisActionType.MEDIA_PLAY_PAUSE, JarvisActionType.MEDIA_NEXT, JarvisActionType.MEDIA_PREVIOUS, JarvisActionType.VOLUME_UP, JarvisActionType.VOLUME_DOWN -> "MEDIA"
            JarvisActionType.OPEN_MAPS -> "NAVIGATION"
            JarvisActionType.ACTIVATE_CODE_BLACK, JarvisActionType.LOCK_SCREEN -> "SECURITY"
            JarvisActionType.GENERATE_CODE, JarvisActionType.OPEN_CODE_STUDIO -> "CODE"
            JarvisActionType.GLOBAL_HOME, JarvisActionType.GLOBAL_BACK, JarvisActionType.GLOBAL_RECENTS, JarvisActionType.GLOBAL_NOTIFICATIONS, JarvisActionType.GLOBAL_QUICK_SETTINGS, JarvisActionType.TAKE_SCREENSHOT, JarvisActionType.SCROLL_DOWN, JarvisActionType.SCROLL_UP, JarvisActionType.SWIPE_LEFT, JarvisActionType.SWIPE_RIGHT -> "AUTOMATION"
            else -> "SYSTEM"
        }
        val hour = RoutineAdvisorEngine.currentHour()
        scope.launch {
            activityDao.insert(
                ActivityEventEntity(
                    category = category,
                    label = label.ifBlank { category },
                    hourOfDay = hour,
                    timeBucket = RoutineAdvisorEngine.currentTimeBucket(hour),
                )
            )
        }
    }

    fun analyzeImageWithUri(uri: Uri, prompt: String) {
        scope.launch {
            _aiState.value = AiUiState.Thinking
            try {
                val bitmap = withContext(Dispatchers.IO) { decodeScaledBitmap(uri) }
                if (bitmap == null) {
                    _aiState.value = AiUiState.Error("Unable to read selected image.")
                    return@launch
                }
                analyzeBitmap(bitmap, prompt, uri.toString())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Vision scan failed.")
            }
        }
    }

    fun analyzeBitmap(bitmap: Bitmap, prompt: String, uriLabel: String? = null) {
        scope.launch {
            val cleanPrompt = prompt.trim().ifBlank { "Scan and analyze this image." }
            _aiState.value = AiUiState.Thinking
            chatDao.insert(ChatMessageEntity(role = "user", content = "[VISION SCAN] $cleanPrompt", imageUri = uriLabel))
            try {
                val reply = aiRepo.streamVisionAnalysis(
                    bitmap = scaleForInlineUpload(bitmap),
                    prompt = cleanPrompt,
                    telemetryContext = telemetry.value.toContextSummary(),
                    onChunk = { _aiState.value = AiUiState.Streaming(it) },
                )
                if (reply.isNotBlank()) {
                    chatDao.insert(ChatMessageEntity(role = "jarvis", content = reply, actionBadge = "OPTICS SCAN"))
                    _aiState.value = AiUiState.Ready(reply, "OPTICS SCAN")
                    voiceEngine.speak(reply)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Vision scan requires online connection.")
            }
        }
    }

    private fun decodeScaledBitmap(uri: Uri): Bitmap? {
        return app.contentResolver.openInputStream(uri)?.use { stream ->
            val original = BitmapFactory.decodeStream(stream) ?: return null
            scaleForInlineUpload(original)
        }
    }

    private fun scaleForInlineUpload(bitmap: Bitmap): Bitmap {
        val maxDim = 1024
        val w = bitmap.width
        val h = bitmap.height
        val scaled = if (w > maxDim || h > maxDim) {
            val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
            Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt(), (h * ratio).toInt(), true)
        } else bitmap
        ByteArrayOutputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        return scaled
    }

    fun selectRadarSector(sector: RadarSector) {
        _selectedSector.value = sector
        scope.launch { prefsRepo.setRadarSectorId(sector.id) }
        refreshRadar(useGpsIfAvailable = false)
    }

    @SuppressLint("MissingPermission")
    fun refreshRadar(useGpsIfAvailable: Boolean) {
        scope.launch {
            _radarState.value = RadarUiState.Scanning
            var lat = _selectedSector.value.lat
            var lon = _selectedSector.value.lon
            var label = "${_selectedSector.value.name} (${_selectedSector.value.code})"
            if (useGpsIfAvailable) {
                val lm = app.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                val loc: Location? = runCatching {
                    lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                        ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                }.getOrNull()
                if (loc != null) {
                    lat = loc.latitude
                    lon = loc.longitude
                    label = "LIVE GPS (${"%.2f".format(lat)}, ${"%.2f".format(lon)})"
                }
            }
            _radarState.value = radarRepo.scanAirspace(lat, lon, label)
        }
    }

    fun addCustomProtocol(title: String, subtitle: String, commandPrompt: String) {
        if (title.isBlank() || commandPrompt.isBlank()) return
        scope.launch {
            protocolDao.insert(
                ProtocolEntity(
                    title = title.trim(),
                    subtitle = subtitle.trim().ifBlank { "Custom voice macro" },
                    commandPrompt = commandPrompt.trim(),
                    iconName = "bolt",
                    isCustom = true,
                )
            )
        }
    }

    fun deleteProtocol(protocol: ProtocolEntity) {
        scope.launch { protocolDao.delete(protocol) }
    }

    fun clearChatHistory() {
        scope.launch {
            chatDao.clearAll()
            _aiState.value = AiUiState.Idle
        }
    }

    fun engageCodeBlack() {
        _codeBlackActive.value = true
        _codeBlackBreachCount.value = 0
        triggerHapticAlarm()
        voiceEngine.speak("Code Black protocol engaged. Anti-theft shield is armed.", force = true)
    }

    fun attemptDisarmCodeBlack(enteredPin: String): Boolean {
        return if (enteredPin == settings.value.codeBlackPin) {
            _codeBlackActive.value = false
            _codeBlackBreachCount.value = 0
            voiceEngine.speak("Authorization accepted. Welcome back, ${settings.value.userDisplayName}.", force = true)
            _statusBanner.value = "CODE BLACK DISARMED"
            true
        } else {
            _codeBlackBreachCount.value += 1
            triggerCodeBlackAlarm(2.0f)
            false
        }
    }

    private fun triggerCodeBlackAlarm(gForce: Float) {
        _codeBlackBreachCount.value += 1
        triggerHapticAlarm()
        try {
            if (toneGenerator == null) toneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, 90)
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 450)
        } catch (_: Exception) {
        }
        val msg = if (gForce > 1.8f) "Warning! Unauthorized access detected." else "Warning! Motion detected."
        voiceEngine.speak(msg, force = true)
    }

    private fun triggerHapticTick() {
        try {
            getVibrator()?.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {
        }
    }

    private fun triggerHapticAlarm() {
        try {
            getVibrator()?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 140, 80, 140), -1))
        } catch (_: Exception) {
        }
    }

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun setSuitAccent(accent: SuitAccent) = scope.launch { prefsRepo.setSuitAccent(accent) }
    fun setVoiceLanguage(lang: VoiceLanguage) = scope.launch { prefsRepo.setVoiceLanguage(lang) }
    fun setVoiceProfile(profile: VoiceProfile) = scope.launch { prefsRepo.setVoiceProfile(profile) }
    fun setUserDisplayName(name: String) = scope.launch { prefsRepo.setUserDisplayName(name) }
    fun setAssistantName(name: String) = scope.launch { prefsRepo.setAssistantName(name) }
    fun setDynamicIslandEnabled(enabled: Boolean) = scope.launch {
        prefsRepo.setDynamicIslandEnabled(enabled)
        if (!enabled) floatingOrb.hide()
    }
    fun setCodeBlackPin(pin: String) = scope.launch { prefsRepo.setCodeBlackPin(pin) }
    fun openCamera() { actionExecutor.openCamera() }
    fun openDialer() {
        runCatching {
            val i = Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(i)
        }
    }
    fun launchInstalledApp(pkg: String) {
        actionExecutor.launchAppByPackage(pkg)
        if (settings.value.dynamicIslandEnabled) {
            floatingOrb.showIfPermitted()
        }
        voiceEngine.extendActiveConversation(45_000L)
    }
    fun cycleSuitAccent() {
        val all = SuitAccent.entries
        val next = all[(all.indexOf(settings.value.suitAccent) + 1) % all.size]
        setSuitAccent(next)
        _statusBanner.value = "THEME: ${next.label.uppercase()}"
    }

    companion object {
        @Volatile
        private var INSTANCE: JarvisRuntimeController? = null

        fun getInstance(context: Context): JarvisRuntimeController {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: JarvisRuntimeController(context.applicationContext as Application).also {
                    INSTANCE = it
                }
            }
        }
    }
}
