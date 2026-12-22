package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "JarvisAiRepository"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val JARVIS_SYSTEM_INSTRUCTION = """
You are J.A.R.V.I.S., Tony Stark's ultra-capable, calm, sharp AI operating system core integrated into the user's Android 17 smartphone.

LANGUAGE RULE:
- Reply naturally in the same language style the user uses:
  - English -> crisp British-butler J.A.R.V.I.S. English addressing them respectfully as "Sir".
  - Telugu or Tanglish -> crisp friendly Tanglish/Telugu matching their tone.

BEHAVIOR:
- Keep answers concise (1 to 2 short sentences) so they speak quickly and cleanly via TTS.
- Trigger real system & cross-app actions via actionType whenever requested.
"""

class JarvisAiRepository {

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(description = "Concise spoken J.A.R.V.I.S. response (1-2 sentences)."),
            "actionType" to Schema.enumeration(
                values = JarvisActionType.entries.map { it.wireValue },
                description = "Exact device/system/accessibility control action to execute, or 'none'."
            ),
            "target" to Schema.string(
                description = "Target app name, phone number, URL, search query, maps destination, UI text to click, or settings panel. Empty string if unused."
            ),
            "value" to Schema.string(
                description = "Numeric value (volume 0-100, timer seconds) or SMS/WhatsApp text. Empty string if unused."
            ),
            "hour" to Schema.integer(description = "Alarm hour 0-23, or -1 if unused."),
            "minute" to Schema.integer(description = "Alarm minute 0-59, or -1 if unused."),
            "statusTag" to Schema.string(description = "Short 1-2 word HUD status tag like ONLINE, EXECUTED, ALERT."),
        )
    )

    private fun buildCommandConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = commandSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildChatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val commandSystemContent: Content by lazy {
        content("system") {
            text(
                """
                $JARVIS_SYSTEM_INSTRUCTION
                Map user commands accurately into actionType:
                - open app -> open_app (target = app name) or open_camera / open_settings
                - play/search youtube -> search_youtube (target = query)
                - torch on/off -> flashlight_on / flashlight_off
                - volume / mute -> set_volume (value 0-100) / mute_audio
                - set alarm / timer -> set_alarm / set_timer
                - call / sms / whatsapp -> dial_number / send_sms / send_whatsapp
                - maps / website -> open_maps / open_url
                - home / back / recents / notifications -> global_home / global_back / global_recents / global_notifications
                - lock screen / scroll down / scroll up / read screen / click <label> -> lock_screen / scroll_down / scroll_up / read_screen / click_on_screen
                - play/pause/next/previous music -> media_play_pause / media_next / media_previous
                - open permissions / open setup -> open_setup_wizard
                - open radar / flights -> refresh_radar
                - open vault / logs -> open_vault_logs
                - code black / lockdown -> activate_code_black
                - battery / ram / status -> diagnostics
                - Otherwise -> none
                """.trimIndent()
            )
        }
    }

    private val chatSystemContent: Content by lazy {
        content("system") { text(JARVIS_SYSTEM_INSTRUCTION) }
    }

    private val primaryCommandModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = buildCommandConfig(ThinkingLevel.LOW),
            systemInstruction = commandSystemContent,
        )
    }

    private val fallbackCommandModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = buildCommandConfig(ThinkingLevel.MINIMAL),
            systemInstruction = commandSystemContent,
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = buildChatConfig(ThinkingLevel.LOW),
            systemInstruction = chatSystemContent,
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = buildChatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = chatSystemContent,
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to $FALLBACK_MODEL_NAME", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun interpretCommand(
        userPrompt: String,
        telemetryContext: String,
        conversationHistory: List<Content> = emptyList(),
    ): JarvisAiResponse {
        val enrichedPrompt = buildString {
            appendLine("[DEVICE TELEMETRY CONTEXT]")
            appendLine(telemetryContext)
            appendLine("[USER COMMAND]")
            append(userPrompt)
        }

        val jsonText = runWithFallback(primaryCommandModel, fallbackCommandModel) { model ->
            val chat = if (conversationHistory.isNotEmpty()) {
                model.startChat(history = conversationHistory.takeLast(6))
            } else {
                null
            }
            val buffer = StringBuilder()
            val flow = chat?.sendMessageStream(enrichedPrompt) ?: model.generateContentStream(enrichedPrompt)
            flow.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Model returned an empty command response.")
        }

        val json = JSONObject(jsonText)
        val reply = json.optString("reply").ifBlank { "Acknowledged, Sir." }
        val actionType = JarvisActionType.fromWire(json.optString("actionType"))
        val target = json.optString("target", "").trim()
        val value = json.optString("value", "").trim()
        val hour = json.optInt("hour", -1)
        val minute = json.optInt("minute", -1)
        val statusTag = json.optString("statusTag", "ONLINE").ifBlank { "ONLINE" }.uppercase()

        return JarvisAiResponse(
            spokenReply = reply,
            action = JarvisAction(
                type = actionType,
                target = target,
                value = value,
                hour = hour,
                minute = minute,
            ),
            statusTag = statusTag,
        )
    }

    suspend fun streamVisionAnalysis(
        bitmap: Bitmap,
        prompt: String,
        telemetryContext: String,
        onChunk: (String) -> Unit,
    ): String {
        val safePrompt = prompt.ifBlank {
            "Scan this image like J.A.R.V.I.S. Identify the key objects, text, or technical details concisely."
        }
        val inputContent = content {
            image(bitmap)
            text("[CONTEXT] $telemetryContext\n[SCAN REQUEST] $safePrompt")
        }

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }
}
