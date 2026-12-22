package com.example.device

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.ai.OfflineCommandEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "JarvisVoiceEngine"

enum class VoiceLanguage(val tag: String, val label: String, val shortLabel: String) {
    EN_IN("en-IN", "English (India / Tanglish)", "EN-IN"),
    TE_IN("te-IN", "Telugu (తెలుగు)", "TE-IN"),
    EN_GB("en-GB", "English (British J.A.R.V.I.S.)", "EN-GB"),
    EN_US("en-US", "English (US)", "EN-US");

    companion object {
        fun fromTag(tag: String): VoiceLanguage =
            entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: EN_IN
    }
}

class JarvisVoiceEngine(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit,
    private val onError: (String) -> Unit,
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var toneGenerator: ToneGenerator? = null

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
    private var currentPitch: Float = 0.88f
    private var currentRate: Float = 1.03f
    private var ttsEnabled: Boolean = true
    private var preferOfflineSpeech: Boolean = false

    private var wakeWordLoopActive = false
    private var skyVoiceLoopActive = false
    private var resumeAfterSpeechRunnable: Runnable? = null

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            applyTtsSettings()
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    scheduleAutoResumeListening(320L)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    scheduleAutoResumeListening(480L)
                }
            })
        } else {
            Log.w(TAG, "TTS initialization status: $status")
        }
    }

    fun updateSettings(language: VoiceLanguage, pitch: Float, rate: Float, enabled: Boolean) {
        currentLanguage = language
        currentPitch = pitch.coerceIn(0.6f, 1.4f)
        currentRate = rate.coerceIn(0.75f, 1.5f)
        ttsEnabled = enabled
        applyTtsSettings()
    }

    fun setPreferOffline(offline: Boolean) {
        preferOfflineSpeech = offline
    }

    fun setWakeWordLoop(active: Boolean) {
        wakeWordLoopActive = active
        if (active && !_isListening.value && !_isSpeaking.value) {
            startListeningInternal()
        } else if (!active && !skyVoiceLoopActive) {
            stopListening()
        }
    }

    fun setSkyVoiceLoop(active: Boolean) {
        skyVoiceLoopActive = active
        if (active) {
            playChime()
            if (!_isListening.value && !_isSpeaking.value) {
                startListeningInternal()
            }
        } else if (!wakeWordLoopActive) {
            stopListening()
        }
    }

    private fun scheduleAutoResumeListening(delayMs: Long) {
        if (!wakeWordLoopActive && !skyVoiceLoopActive) return
        resumeAfterSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if ((wakeWordLoopActive || skyVoiceLoopActive) && !_isSpeaking.value && !_isListening.value) {
                startListeningInternal()
            }
        }
        resumeAfterSpeechRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun applyTtsSettings() {
        val engine = tts ?: return
        if (!ttsReady) return
        engine.setPitch(currentPitch)
        engine.setSpeechRate(currentRate)
        val locale = Locale.forLanguageTag(currentLanguage.tag)
        val res = engine.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.UK)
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
            scheduleAutoResumeListening(380L)
            return
        }
        val clean = text
            .replace(Regex("[*_`#]"), "")
            .replace("J.A.R.V.I.S.", "Jarvis")
            .trim()
        if (clean.isBlank()) {
            scheduleAutoResumeListening(300L)
            return
        }
        if (_isListening.value) {
            stopListening()
        }
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun startListening(awaitDirectCommand: Boolean = true) {
        stopSpeaking()
        if (awaitDirectCommand) {
            _awaitingWakeCommand.value = true
            playChime()
        }
        startListeningInternal()
    }

    private fun startListeningInternal() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition service unavailable on this device.")
            return
        }
        mainHandler.post {
            ensureRecognizer()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguage.tag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOfflineSpeech)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            }
            try {
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start listening", e)
                _isListening.value = false
                if (wakeWordLoopActive || skyVoiceLoopActive) {
                    scheduleAutoResumeListening(1200L)
                }
            }
        }
    }

    private fun ensureRecognizer() {
        if (speechRecognizer != null) return
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _partialText.value = ""
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _voiceAmplitude.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _isListening.value = false
                    _voiceAmplitude.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _voiceAmplitude.value = 0f
                    val silentLoopError = error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    if ((wakeWordLoopActive || skyVoiceLoopActive) && silentLoopError) {
                        scheduleAutoResumeListening(320L)
                        return
                    }
                    if (!silentLoopError && error != SpeechRecognizer.ERROR_CLIENT && error != SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                        val message = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Microphone busy — retrying voice link."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Offline speech mode engaged — install device offline speech pack if prompted."
                            else -> "Voice link reset (code $error)."
                        }
                        onError(message)
                    }
                    if (wakeWordLoopActive || skyVoiceLoopActive) {
                        val retryDelay = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 950L else 650L
                        scheduleAutoResumeListening(retryDelay)
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _voiceAmplitude.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    _partialText.value = ""
                    if (text.isBlank()) {
                        scheduleAutoResumeListening(300L)
                        return
                    }

                    // Wake-word gating when passive Alexa-style Wake Mode is active
                    if (wakeWordLoopActive && !skyVoiceLoopActive && !_awaitingWakeCommand.value) {
                        if (OfflineCommandEngine.containsWakeWord(text)) {
                            playChime()
                            val remainder = OfflineCommandEngine.stripWakeWord(text)
                            if (remainder.isNotBlank()) {
                                onFinalTranscript(remainder)
                            } else {
                                _awaitingWakeCommand.value = true
                                speak("Yes, Sir?", force = true)
                            }
                        } else {
                            // Keep waiting silently for "Jarvis"
                            scheduleAutoResumeListening(250L)
                        }
                        return
                    }

                    _awaitingWakeCommand.value = false
                    onFinalTranscript(text)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    _partialText.value = matches?.firstOrNull().orEmpty()
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }
    }

    private fun playChime() {
        try {
            if (toneGenerator == null) {
                toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
            }
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 110)
        } catch (_: Exception) {
        }
    }

    fun stopListening() {
        resumeAfterSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        _isListening.value = false
        _voiceAmplitude.value = 0f
    }

    fun release() {
        resumeAfterSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        toneGenerator?.release()
        toneGenerator = null
    }
}
