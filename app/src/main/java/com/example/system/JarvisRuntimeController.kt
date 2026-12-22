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
import com.example.device.VoiceLanguage
import com.example.radar.DEFAULT_RADAR_SECTORS
import com.example.radar.FlightRadarRepository
import com.example.radar.RadarSector
import com.example.radar.RadarUiState
import com.example.ui.theme.SuitAccent
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val TAG = "JarvisRuntime"

/**
 * Application-scoped autonomous voice & device runtime shared seamlessly between
 * the Zero-Button HUD Activity and the Alexa-style background [JarvisVoiceService].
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

    val voiceEngine = JarvisVoiceEngine(
        context = app,
        onFinalTranscript = { transcript ->
            processCommand(transcript, speakReply = true)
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
                val cue = if (charging) {
                    "Arc core power linked. Charging at $pct percent, Sir."
                } else {
                    "External power disconnected. Battery at $pct percent."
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

    private var uiForeground = false
    private var toneGenerator: ToneGenerator? = null

    init {
        scope.launch {
            if (protocolDao.count() == 0) {
                protocolDao.insertAll(DEFAULT_STARK_PROTOCOLS)
            }
        }
        scope.launch {
            settings.collect { s ->
                voiceEngine.updateSettings(s.voiceLanguage, s.voicePitch, s.voiceRate, s.ttsEnabled)
                DEFAULT_RADAR_SECTORS.firstOrNull { it.id == s.radarSectorId }?.let {
                    _selectedSector.value = it
                }
            }
        }
        scope.launch {
            combine(isListening, isSpeaking, aiState) { listening, speaking, ai ->
                when {
                    listening -> FloatingOrbOverlay.OrbVisualState.LISTENING
                    ai is AiUiState.Thinking -> FloatingOrbOverlay.OrbVisualState.THINKING
                    speaking -> FloatingOrbOverlay.OrbVisualState.SPEAKING
                    else -> FloatingOrbOverlay.OrbVisualState.STANDBY
                }
            }.collect { visual ->
                floatingOrb.updateState(visual)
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

    fun refreshPermissionSnapshot() {
        _permissions.value = SystemPermissionHelper.captureSnapshot(app)
    }

    fun onUiStarted() {
        uiForeground = true
        floatingOrb.hide()
        telemetryManager.start()
        refreshPermissionSnapshot()
        ensureVoiceServiceOrInAppLoop()
    }

    fun onUiStopped() {
        uiForeground = false
        val perms = SystemPermissionHelper.captureSnapshot(app)
        if (settings.value.backgroundVoiceServiceEnabled && perms.coreVoiceReady) {
            if (perms.overlay) floatingOrb.showIfPermitted()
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

    fun toggleDirectVoiceListening() {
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
        _showVaultSheet.value = false
        _showSetupSheet.value = true
    }

    fun closeSetupOverlay() {
        _showSetupSheet.value = false
        scope.launch { prefsRepo.setSetupWizardCompleted(true) }
        ensureVoiceServiceOrInAppLoop()
    }

    fun openVaultOverlay() {
        _showSetupSheet.value = false
        _showVaultSheet.value = true
        if (_radarState.value is RadarUiState.Idle) {
            refreshRadar(useGpsIfAvailable = false)
        }
    }

    fun closeVaultOverlay() {
        _showVaultSheet.value = false
    }

    fun processCommand(rawPrompt: String, speakReply: Boolean = true) {
        val prompt = rawPrompt.trim()
        if (prompt.isBlank()) return

        scope.launch {
            _aiState.value = AiUiState.Thinking
            chatDao.insert(ChatMessageEntity(role = "user", content = prompt))

            telemetryManager.refreshSystemSnapshot()
            val online = actionExecutor.isNetworkOnline()
            _isOfflineMode.value = !online
            voiceEngine.setPreferOffline(!online)

            val routineAdvice = RoutineAdvisorEngine.pickSpokenAdvice(activityEvents.value, telemetry.value)

            // Fast-path: check LocalNeuralCoreEngine first for instant chained or system-control execution
            val localCandidate = OfflineCommandEngine.interpretOffline(
                rawPrompt = prompt,
                telemetry = telemetry.value,
                routineSuggestion = routineAdvice,
                recentEvents = activityEvents.value,
                recentMessages = chatHistory.value.takeLast(8),
                installedApps = _installedApps.value,
                screenSummaryProvider = {
                    JarvisAccessibilityService.instance?.readVisibleScreenSummary().orEmpty()
                },
            )

            // Execute locally immediately if offline OR if it's an unambiguous hardware/accessibility/multi-step command
            val isInstantLocalAction = localCandidate.action.type != JarvisActionType.NONE &&
                localCandidate.statusTag != "OFFLINE AI"
            if (!online || isInstantLocalAction || localCandidate.followUpActions.isNotEmpty() || localCandidate.statusTag == "NEURAL CALC") {
                commitResponseAndExecute(localCandidate, prompt, speakReply, badgePrefix = if (online) "CORE • " else "OFFLINE • ")
                return@launch
            }

            // Online deep reasoning via Firebase AI Logic (Gemini)
            val recentHistory = chatHistory.value.takeLast(6).map { msg ->
                if (msg.role == "user") content("user") { text(msg.content) } else content("model") { text(msg.content) }
            }
            val enrichedContext = buildString {
                appendLine(telemetry.value.toContextSummary())
                appendLine("AccessibilityActive=${JarvisAccessibilityService.isConnected}")
                appendLine("DeviceAdminActive=${JarvisDeviceAdminReceiver.isAdminActive(app)}")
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

        for ((idx, act) in allActions.withIndex()) {
            if (idx > 0) delay(350L)
            val exec = actionExecutor.executeAction(
                action = act,
                onCodeBlackRequested = { engageCodeBlack() },
                onRadarRefreshRequested = {
                    openVaultOverlay()
                    refreshRadar(useGpsIfAvailable = false)
                },
                onOpenSetupRequested = { openSetupOverlay() },
                onOpenVaultRequested = { openVaultOverlay() },
            )
            if (exec != null) {
                lastResultBadge = exec.badge
                lastDetail = exec.detail
            }
        }

        _torchOn.value = actionExecutor.isTorchOn
        logActivityEvent(response.action.type, response.action.target.ifBlank { originalPrompt.take(28) })

        val finalSpoken = if (response.action.type == JarvisActionType.READ_SCREEN && lastDetail.isNotBlank()) {
            lastDetail
        } else {
            response.spokenReply.ifBlank { "Executed, Sir." }
        }

        val badge = badgePrefix + (lastResultBadge ?: response.statusTag)
        chatDao.insert(ChatMessageEntity(role = "jarvis", content = finalSpoken, actionBadge = badge))
        _aiState.value = AiUiState.Ready(text = finalSpoken, actionBadge = badge)
        _statusBanner.value = badge
        if (speakReply) {
            voiceEngine.speak(finalSpoken)
        }
    }

    private fun logActivityEvent(type: JarvisActionType, label: String) {
        val category = when (type) {
            JarvisActionType.SEND_SMS, JarvisActionType.SEND_WHATSAPP, JarvisActionType.DIAL_NUMBER -> "COMMS"
            JarvisActionType.SEARCH_YOUTUBE, JarvisActionType.MEDIA_PLAY_PAUSE, JarvisActionType.MEDIA_NEXT, JarvisActionType.MEDIA_PREVIOUS, JarvisActionType.VOLUME_UP, JarvisActionType.VOLUME_DOWN -> "MEDIA"
            JarvisActionType.OPEN_MAPS -> "NAVIGATION"
            JarvisActionType.ACTIVATE_CODE_BLACK, JarvisActionType.LOCK_SCREEN -> "SECURITY"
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
        voiceEngine.speak("Code Black protocol engaged. Anti-theft motion shield is armed.", force = true)
    }

    fun attemptDisarmCodeBlack(enteredPin: String): Boolean {
        return if (enteredPin == settings.value.codeBlackPin) {
            _codeBlackActive.value = false
            _codeBlackBreachCount.value = 0
            voiceEngine.speak("Authorization accepted. Welcome back, Sir.", force = true)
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
    fun setCodeBlackPin(pin: String) = scope.launch { prefsRepo.setCodeBlackPin(pin) }
    fun openCamera() { actionExecutor.openCamera() }
    fun openDialer() {
        runCatching {
            val i = Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(i)
        }
    }
    fun launchInstalledApp(pkg: String) { actionExecutor.launchAppByPackage(pkg) }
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
