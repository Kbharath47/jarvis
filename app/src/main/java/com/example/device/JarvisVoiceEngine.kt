package com.example.device

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.ai.OfflineCommandEngine
import com.example.core.StarkNeuralJavaKernel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "JarvisVoiceEngine"

enum class VoiceLanguage(val tag: String, val label: String, val shortLabel: String) {
    EN_IN("en-IN", "English + Telugu + Tanglish", "EN+TE"),
    TE_IN("te-IN", "Telugu Primary (తెలుగు + EN)", "TE-IN"),
    EN_GB("en-GB", "English (British)", "EN-GB"),
    EN_US("en-US", "English (US)", "EN-US");

    companion object {
        fun fromTag(tag: String): VoiceLanguage =
            entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: EN_IN
    }
}

enum class VoiceProfile(
    val label: String,
    val shortLabel: String,
    val defaultPitch: Float,
    val defaultRate: Float,
    val preferFemale: Boolean,
) {
    ARIA_24F("24F Sweet Neural Voice", "24F SWEET", 1.24f, 1.02f, true),
    TELUGU_WARM("Warm Telugu Female", "TE FEMALE", 1.18f, 0.98f, true),
    JARVIS_CLASSIC("Classic Stark Butler", "CLASSIC M", 0.88f, 1.04f, false);
}

/**
 * Glitch-free bilingual (English + Telugu + Tanglish) voice engine:
 *  - Atomic session state prevents overlapping SpeechRecognizer starts & premature cutoffs.
 *  - Dual-language hints (te-IN + en-IN + en-US) capture Telugu & English seamlessly.
 *  - Partial speech rescue buffer prevents losing half-spoken commands on early STT timeouts.
 *  - Crystal-clear 24-year-old sweet female TTS voice selection with assistant audio attributes.
 */
class JarvisVoiceEngine(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit,
    private val onWakeWordOnly: () -> Unit,
    private val onError: (String) -> Unit,
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var recognizerUsingOnDevice = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _voiceAmplitude = MutableStateFlow(0f)
    val voiceAmplitude: StateFlow<Float> = _voiceAmplitude.asStateFlow()

    private val _awaitingWakeCommand = MutableStateFlow(false)
    val awaitingWakeCommand: StateFlow<Boolean> = _awaitingWakeCommand.asStateFlow()

    private var currentLanguage: VoiceLanguage = VoiceLanguage.EN_IN
    private var currentProfile: VoiceProfile = VoiceProfile.ARIA_24F
    private var currentPitch: Float = VoiceProfile.ARIA_24F.defaultPitch
    private var currentRate: Float = VoiceProfile.ARIA_24F.defaultRate
    private var ttsEnabled: Boolean = true
    private var preferOfflineSpeech: Boolean = false

    private var wakeWordLoopActive = false
    private var skyVoiceLoopActive = false
    private var appInForeground = true
    private var activeConversationUntilMs = 0L
    private var consecutiveErrors = 0

    // Speech rescue & anti-glitch state
    private var isPreparingOrListening = false
    private var lastNonEmptyPartial = ""
    private var lastSpeechStartMs = 0L
    private var activeSessionToken = 0L
    private var resumeAfterSpeechRunnable: Runnable? = null

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            applyTtsSettings()
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    scheduleAutoResumeListening(420L)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    scheduleAutoResumeListening(550L)
                }
            })
        } else {
            Log.w(TAG, "TTS initialization status: $status")
        }
    }

    fun updateSettings(
        language: VoiceLanguage,
        profile: VoiceProfile,
        pitch: Float,
        rate: Float,
        enabled: Boolean,
    ) {
        currentLanguage = language
        currentProfile = profile
        currentPitch = pitch.coerceIn(0.65f, 1.48f)
        currentRate = rate.coerceIn(0.75f, 1.45f)
        ttsEnabled = enabled
        applyTtsSettings()
    }

    fun setPreferOffline(offline: Boolean) {
        if (preferOfflineSpeech != offline) {
            preferOfflineSpeech = offline
            mainHandler.post {
                if (!isPreparingOrListening) destroyRecognizer()
            }
        }
    }

    fun setAppInForeground(inForeground: Boolean) {
        appInForeground = inForeground
        if (inForeground) {
            extendActiveConversation(30_000L)
        }
    }

    fun extendActiveConversation(durationMs: Long = 35_000L) {
        activeConversationUntilMs = System.currentTimeMillis() + durationMs
    }

    fun setWakeWordLoop(active: Boolean) {
        wakeWordLoopActive = active
        if (active && !isPreparingOrListening && !_isSpeaking.value) {
            startListeningInternal(silentAutoRestart = true)
        } else if (!active && !skyVoiceLoopActive) {
            stopListening()
        }
    }

    fun setSkyVoiceLoop(active: Boolean) {
        skyVoiceLoopActive = active
        if (active) {
            extendActiveConversation(90_000L)
            if (!isPreparingOrListening && !_isSpeaking.value) {
                startListeningInternal(silentAutoRestart = false)
            }
        } else if (!wakeWordLoopActive) {
            stopListening()
        }
    }

    private fun scheduleAutoResumeListening(delayMs: Long) {
        if (!wakeWordLoopActive && !skyVoiceLoopActive) return
        resumeAfterSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if ((wakeWordLoopActive || skyVoiceLoopActive) && !_isSpeaking.value && !isPreparingOrListening) {
                startListeningInternal(silentAutoRestart = true)
            }
        }
        resumeAfterSpeechRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun applyTtsSettings() {
        val engine = tts ?: return
        if (!ttsReady) return

        val locale = when {
            currentProfile == VoiceProfile.TELUGU_WARM -> Locale("te", "IN")
            else -> Locale.forLanguageTag(currentLanguage.tag)
        }
        val res = engine.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale("en", "IN"))
        }

        // Actively choose a crystal-clear female voice when profile prefers female
        if (currentProfile.preferFemale) {
            selectBestFemaleVoice(engine, locale)
        } else {
            selectBestMaleVoice(engine, locale)
        }

        engine.setPitch(currentPitch)
        engine.setSpeechRate(currentRate)
    }

    private fun selectBestFemaleVoice(engine: TextToSpeech, targetLocale: Locale) {
        runCatching {
            val allVoices = engine.voices?.toList().orEmpty()
            if (allVoices.isEmpty()) return
            val femaleMarkers = listOf("female", "-f-", "-sfb", "-sfg", "-ef-", "-tpf", "-end", "-enc", "veena", "samantha", "karen", "tessa", "shruti", "swara", "neerja", "aditi")
            val maleMarkers = listOf("-male", "-m-", "-iom", "-tpd", "rishi", "prabhat", "daniel", "arthur", "ryan")

            var bestVoice: Voice? = null
            var bestScore = Int.MIN_VALUE

            for (v in allVoices) {
                val name = v.name.lowercase(Locale.ROOT)
                val vLang = v.locale?.language.orEmpty()
                val vCountry = v.locale?.country.orEmpty()
                var score = 0

                if (vLang.equals(targetLocale.language, ignoreCase = true)) score += 45
                else if (vLang.equals("en", ignoreCase = true)) score += 25
                else continue

                if (vCountry.equals(targetLocale.country, ignoreCase = true)) score += 20
                if (vCountry.equals("IN", ignoreCase = true) || vCountry.equals("US", ignoreCase = true)) score += 10
                if (!v.isNetworkConnectionRequired) score += 12
                if (v.quality >= Voice.QUALITY_HIGH) score += 14

                if (femaleMarkers.any { name.contains(it) }) score += 55
                if (maleMarkers.any { name.contains(it) }) score -= 80

                if (score > bestScore) {
                    bestScore = score
                    bestVoice = v
                }
            }
            bestVoice?.let { engine.voice = it }
        }
    }

    private fun selectBestMaleVoice(engine: TextToSpeech, targetLocale: Locale) {
        runCatching {
            val allVoices = engine.voices?.toList().orEmpty()
            val maleMarkers = listOf("male", "-m-", "-iom", "-tpd", "daniel", "arthur", "rishi", "ryan")
            val candidate = allVoices.firstOrNull { v ->
                v.locale?.language.equals(targetLocale.language, ignoreCase = true) &&
                    maleMarkers.any { m -> v.name.lowercase(Locale.ROOT).contains(m) }
            }
            candidate?.let { engine.voice = it }
        }
    }

    fun speak(text: String, force: Boolean = false) {
        if (!ttsEnabled && !force) {
            scheduleAutoResumeListening(380L)
            return
        }
        val engine = tts ?: run {
            scheduleAutoResumeListening(380L)
            return
        }
        if (!ttsReady) {
            scheduleAutoResumeListening(420L)
            return
        }
        val clean = text
            .replace(Regex("[*_`#]"), "")
            .replace("J.A.R.V.I.S.", "Jarvis")
            .replace("F.R.I.D.A.Y.", "Friday")
            .trim()
        if (clean.isBlank()) {
            scheduleAutoResumeListening(300L)
            return
        }

        stopListeningInternal(clearPendingResume = true)
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun startListening(awaitDirectCommand: Boolean = true) {
        stopSpeaking()
        if (awaitDirectCommand) {
            _awaitingWakeCommand.value = true
            extendActiveConversation(40_000L)
        }
        startListeningInternal(silentAutoRestart = false)
    }

    private fun startListeningInternal(silentAutoRestart: Boolean) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition service unavailable on this device.")
            return
        }
        mainHandler.post {
            if (isPreparingOrListening) return@post
            resumeAfterSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
            isPreparingOrListening = true
            lastNonEmptyPartial = ""
            lastSpeechStartMs = 0L
            val sessionToken = ++activeSessionToken

            ensureRecognizer(preferSilentOnDevice = silentAutoRestart || preferOfflineSpeech)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguage.tag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, currentLanguage.tag)
                putExtra(
                    "android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES",
                    arrayOf("te-IN", "en-IN", "en-US"),
                )
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                if (preferOfflineSpeech && !recognizerUsingOnDevice) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
                // Generous timeouts so bilingual Telugu/English commands never get chopped mid-sentence
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 3500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3400L)
            }
            try {
                speechRecognizer?.startListening(intent)
                // Watchdog: clear stale preparing flag if recognizer never reports ready within 3s
                mainHandler.postDelayed({
                    if (activeSessionToken == sessionToken && isPreparingOrListening && !_isListening.value) {
                        isPreparingOrListening = false
                    }
                }, 3000L)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start listening", e)
                isPreparingOrListening = false
                _isListening.value = false
                destroyRecognizer()
                if (wakeWordLoopActive || skyVoiceLoopActive) {
                    scheduleAutoResumeListening(1400L)
                }
            }
        }
    }

    private fun ensureRecognizer(preferSilentOnDevice: Boolean) {
        if (speechRecognizer != null) return

        val canUseOnDevice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            preferSilentOnDevice &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

        speechRecognizer = if (canUseOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            recognizerUsingOnDevice = true
            runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrElse {
                recognizerUsingOnDevice = false
                SpeechRecognizer.createSpeechRecognizer(context)
            }
        } else {
            recognizerUsingOnDevice = false
            SpeechRecognizer.createSpeechRecognizer(context)
        }

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isPreparingOrListening = true
                _isListening.value = true
                _partialText.value = ""
                lastNonEmptyPartial = ""
                consecutiveErrors = 0
            }

            override fun onBeginningOfSpeech() {
                lastSpeechStartMs = System.currentTimeMillis()
            }

            override fun onRmsChanged(rmsdB: Float) {
                val target = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _voiceAmplitude.value = StarkNeuralJavaKernel.smoothAudioEnvelope(_voiceAmplitude.value, target)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _isListening.value = false
                _voiceAmplitude.value = 0f
            }

            override fun onError(error: Int) {
                isPreparingOrListening = false
                _isListening.value = false
                _voiceAmplitude.value = 0f
                consecutiveErrors++

                // Rescue partial speech if recognizer errored right after user actually spoke!
                val rescued = lastNonEmptyPartial.trim()
                lastNonEmptyPartial = ""
                if (rescued.length >= 3 && (error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_CLIENT)
                ) {
                    _partialText.value = ""
                    handleCompletedTranscript(rescued)
                    return
                }

                if (recognizerUsingOnDevice && (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                        error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
                ) {
                    destroyRecognizer()
                    recognizerUsingOnDevice = false
                    preferOfflineSpeech = false
                    scheduleAutoResumeListening(900L)
                    return
                }

                if (consecutiveErrors >= 3 || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == SpeechRecognizer.ERROR_CLIENT) {
                    destroyRecognizer()
                }

                val silentTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                if ((wakeWordLoopActive || skyVoiceLoopActive) && silentTimeout) {
                    scheduleAutoResumeListening(1150L)
                    return
                }

                if (!silentTimeout && error != SpeechRecognizer.ERROR_CLIENT && error != SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Microphone busy — resetting audio pipeline."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network speech slow — using local speech core."
                        else -> "Voice core refreshed."
                    }
                    onError(message)
                }

                if (wakeWordLoopActive || skyVoiceLoopActive) {
                    val retryDelay = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1500L else 1200L
                    scheduleAutoResumeListening(retryDelay)
                }
            }

            override fun onResults(results: Bundle?) {
                isPreparingOrListening = false
                _isListening.value = false
                _voiceAmplitude.value = 0f
                consecutiveErrors = 0

                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val text = selectBestMatch(matches, lastNonEmptyPartial)
                lastNonEmptyPartial = ""
                _partialText.value = ""

                if (text.isBlank()) {
                    scheduleAutoResumeListening(850L)
                    return
                }
                handleCompletedTranscript(text)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val p = matches?.firstOrNull()?.trim().orEmpty()
                if (p.isNotBlank()) {
                    lastNonEmptyPartial = p
                    _partialText.value = p
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
    }

    private fun selectBestMatch(matches: List<String>, fallbackPartial: String): String {
        if (matches.isEmpty()) return fallbackPartial.trim()
        val withWake = matches.firstOrNull { OfflineCommandEngine.containsWakeWord(it) }
        if (!withWake.isNullOrBlank()) return withWake.trim()
        return matches.maxByOrNull { it.trim().length }?.trim().orEmpty().ifBlank { fallbackPartial.trim() }
    }

    private fun handleCompletedTranscript(text: String) {
        val hasWakeWord = OfflineCommandEngine.containsWakeWord(text)
        val inHotWindow = appInForeground ||
            skyVoiceLoopActive ||
            _awaitingWakeCommand.value ||
            System.currentTimeMillis() < activeConversationUntilMs

        if (wakeWordLoopActive && !inHotWindow && !hasWakeWord) {
            scheduleAutoResumeListening(800L)
            return
        }

        _awaitingWakeCommand.value = false
        extendActiveConversation(40_000L)

        val command = if (hasWakeWord) OfflineCommandEngine.stripWakeWord(text) else text
        if (command.isNotBlank()) {
            onFinalTranscript(command)
        } else {
            _awaitingWakeCommand.value = true
            onWakeWordOnly()
        }
    }

    private fun destroyRecognizer() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    fun stopListening() {
        stopListeningInternal(clearPendingResume = true)
    }

    private fun stopListeningInternal(clearPendingResume: Boolean) {
        if (clearPendingResume) {
            resumeAfterSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
        }
        isPreparingOrListening = false
        runCatching { speechRecognizer?.stopListening() }
        _isListening.value = false
        _voiceAmplitude.value = 0f
    }

    fun release() {
        resumeAfterSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
        destroyRecognizer()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
