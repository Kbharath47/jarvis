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
import org.json.JSONArray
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
You are Stark's ultra-capable autonomous AI Phone & Internet Agent (J.A.R.V.I.S. / F.R.I.D.A.Y.), inspired by real-time SkyDive control on Android 17.

PERSONA & NAME RULE:
- Read [USER_NAME] and [ASSISTANT_NAME] from context. By default, address the user warmly as Tony Stark (or their custom name).

LANGUAGE RULE:
- Understand English, pure Telugu (తెలుగు), and Tanglish fluently!
- Reply naturally in the same language/vibe the user uses so voice TTS sounds natural and clear.

INTERNET & MOBILE TASK RULE:
- When [LIVE INTERNET DATA] is provided (live weather, live news headlines, market/currency rates, Wikipedia/web answers), synthesize a crisp, accurate spoken answer directly from that live data.
- When user wants to search Google or open any website, use search_web or open_url.
- For mobile controls: use dial_number (accepts contact names OR phone numbers), send_whatsapp, send_sms, send_email, ringer_mode (silent/vibrate/normal), brightness_control, toggle_system_setting (wifi, bluetooth, hotspot, dark mode, mobile data, airplane, dnd, battery saver, location), add_calendar_event, set_alarm, set_timer, flashlight_on/off, lock_screen, take_screenshot, etc.

SKYDIVE AUTONOMOUS MULTI-STEP AGENT RULE:
- If the user asks for a multi-step phone goal inside external apps (e.g., "open YouTube and play...", "open Amazon and search...", "open WhatsApp, find ... and message...", "open Settings and turn on Dark theme", "click ... and type ..."), set:
  1) actionType to the best starting step (e.g. open_app / open_settings / search_youtube / click_on_screen)
  2) requiresAgentLoop = true
  3) agentGoal = concise description of the complete end goal.
- If AccessibilityActive=false and cross-app tapping is impossible, still perform the primary Intent action and note clearly if needed.
- If user asks for code (Python, Java, Kotlin, C++, JS, SQL), place source code in codeSnippet + codeLanguage and set actionType='generate_code'.
"""

class JarvisAiRepository {

    private val subActionSchema = Schema.obj(
        properties = mapOf(
            "actionType" to Schema.enumeration(
                values = JarvisActionType.entries.map { it.wireValue },
                description = "Follow-up action type."
            ),
            "target" to Schema.string(description = "Target text, package, coordinates 'x,y', or code language."),
            "value" to Schema.string(description = "Value, text to type, or item index."),
        )
    )

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(description = "Concise spoken AI response (1-2 sentences) tailored for TTS."),
            "actionType" to Schema.enumeration(
                values = JarvisActionType.entries.map { it.wireValue },
                description = "Primary device/system/internet/accessibility control action to execute, or 'none'."
            ),
            "target" to Schema.string(
                description = "Target app name, contact name/number, URL, search query, maps destination, setting name, UI text to click, text to type, 'x,y' coordinates, custom name, or code language."
            ),
            "value" to Schema.string(
                description = "Numeric value (volume 0-100, timer seconds, item index), SMS/WhatsApp/Email text, ringer mode, or 'submit' after typing."
            ),
            "hour" to Schema.integer(description = "Alarm hour 0-23, or -1 if unused."),
            "minute" to Schema.integer(description = "Alarm minute 0-59, or -1 if unused."),
            "requiresAgentLoop" to Schema.boolean(description = "True when SkyDive must inspect the opened screen and continue clicking/typing/scrolling until the multi-step goal completes."),
            "agentGoal" to Schema.string(description = "Complete end-goal for SkyDive autonomous UI loop when requiresAgentLoop=true, else empty string."),
            "followUpActions" to Schema.array(
                items = subActionSchema,
                description = "Optional sequential immediate follow-up actions."
            ),
            "codeSnippet" to Schema.string(description = "Source code when user asks to write/generate code, else empty string."),
            "codeLanguage" to Schema.string(description = "Programming language (PYTHON, JAVA, KOTLIN, CPP, JS, SQL), else empty string."),
            "statusTag" to Schema.string(description = "Short 1-2 word HUD status tag like ONLINE, EXECUTED, SKYDIVE."),
        ),
        optionalProperties = listOf("followUpActions", "requiresAgentLoop", "agentGoal", "codeSnippet", "codeLanguage"),
    )

    private val skyDiveStepSchema = Schema.obj(
        properties = mapOf(
            "done" to Schema.boolean(description = "True ONLY when the user's end goal is visibly completed or no further UI interaction is needed."),
            "actionType" to Schema.enumeration(
                values = JarvisActionType.entries.map { it.wireValue },
                description = "Next physical UI/device action to execute right now on [ACTIVE SCREEN UI NODES], or 'none' if done."
            ),
            "target" to Schema.string(description = "Exact visible text/label for click_on_screen, text to type for type_text, 'x,y' normalized coordinates (0..1000) for tap_coordinates, app name for open_app, or setting label for toggle_system_setting."),
            "value" to Schema.string(description = "'submit' if typing into a search/chat box and want Enter/Search pressed, or 1-based index for tap_item_index, or pointer tag."),
            "waitMs" to Schema.integer(description = "Milliseconds to wait after this step for UI transition (700 to 2000)."),
            "stepNarration" to Schema.string(description = "Ultra-short 2-4 word HUD badge describing this step, e.g. 'Tapping Search'."),
            "finalReply" to Schema.string(description = "Friendly spoken confirmation if done=true, else empty string."),
        ),
        optionalProperties = listOf("waitMs", "finalReply"),
    )

    private fun buildCommandConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = commandSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildSkyDiveConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = skyDiveStepSchema
        maxOutputTokens = 2048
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
                - toggle/change system setting (wifi, bluetooth, dark theme, hotspot, mobile data, airplane, dnd, location, battery saver) -> toggle_system_setting (target = setting)
                - phone silent / vibrate / ring -> ringer_mode (target = silent/vibrate/normal)
                - screen brightness -> brightness_control (target = up/down/max/min/percent)
                - web search in browser / google search -> search_web (target = query)
                - play/search youtube -> search_youtube (target = query)
                - torch on/off -> flashlight_on / flashlight_off
                - volume / mute -> set_volume / volume_up / volume_down / mute_audio
                - set alarm / timer / calendar reminder -> set_alarm / set_timer / add_calendar_event
                - call contact or number / sms / whatsapp / email -> dial_number / send_sms / send_whatsapp / send_email
                - maps / website -> open_maps / open_url
                - home / back / recents / notifications / quick settings / screenshot -> global_home / global_back / global_recents / global_notifications / global_quick_settings / take_screenshot
                - lock screen / scroll down / scroll up / swipe left / swipe right / read screen -> lock_screen / scroll_down / scroll_up / swipe_left / swipe_right / read_screen
                - click label / tap coordinates / tap Nth item -> click_on_screen / tap_coordinates / tap_item_index
                - voice keypad type/clear/enter -> type_text / clear_text / press_enter
                - rename user / switch assistant -> set_user_name / set_assistant_name
                - code generation / code studio -> generate_code / open_code_studio
                - play/pause/next/previous music -> media_play_pause / media_next / media_previous
                - radar / vault / code black / battery -> refresh_radar / open_vault_logs / activate_code_black / diagnostics
                - Otherwise -> none
                """.trimIndent()
            )
        }
    }

    private val skyDiveSystemContent: Content by lazy {
        content("system") {
            text(
                """
                You are the autonomous SkyDive Screen Control Agent inside an Android Accessibility Engine.
                On each turn you inspect [ACTIVE SCREEN UI NODES] showing [BTN/INPUT/SWITCH:ON/SWITCH:OFF/TXT "label" @(nx,ny)] in normalized 0..1000 screen coordinates.
                Rules:
                - Pick the single cleanest NEXT action to progress toward [AGENT GOAL].
                - Prefer click_on_screen (exact visible label) or tap_coordinates ("nx,ny") or type_text (with value='submit' when searching/sending) or scroll_down or toggle_system_setting or press_enter or global_back.
                - Do NOT repeat the exact same failed click more than twice; try scroll_down or tap_coordinates instead.
                - Once the goal is accomplished on screen (e.g., video started playing, search results shown & opened, setting switched ON, message sent), set done=true, actionType='none', and write a concise spoken finalReply.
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

    private val primarySkyDiveModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = buildSkyDiveConfig(ThinkingLevel.LOW),
            systemInstruction = skyDiveSystemContent,
        )
    }

    private val fallbackSkyDiveModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = buildSkyDiveConfig(ThinkingLevel.MINIMAL),
            systemInstruction = skyDiveSystemContent,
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
        val reply = json.optString("reply").ifBlank { "Executed, Tony Stark." }
        val actionType = JarvisActionType.fromWire(json.optString("actionType"))
        val target = json.optString("target", "").trim()
        val value = json.optString("value", "").trim()
        val hour = json.optInt("hour", -1)
        val minute = json.optInt("minute", -1)
        val requiresAgentLoop = json.optBoolean("requiresAgentLoop", false)
        val agentGoal = json.optString("agentGoal", "").trim()
        val statusTag = json.optString("statusTag", "ONLINE").ifBlank { "ONLINE" }.uppercase()
        val codeSnippet = json.optString("codeSnippet", "").trim().takeIf { it.isNotBlank() }
        val codeLanguage = json.optString("codeLanguage", "").trim().uppercase().takeIf { it.isNotBlank() }
        val followUps = parseFollowUps(json.optJSONArray("followUpActions"))

        return JarvisAiResponse(
            spokenReply = reply,
            action = JarvisAction(
                type = actionType,
                target = target,
                value = value,
                hour = hour,
                minute = minute,
            ),
            followUpActions = followUps,
            statusTag = statusTag,
            codeSnippet = codeSnippet,
            codeLanguage = codeLanguage,
            requiresAgentLoop = requiresAgentLoop,
            agentGoal = agentGoal,
        )
    }

    suspend fun planNextAgentStep(
        goal: String,
        stepNumber: Int,
        maxSteps: Int,
        stepHistory: List<String>,
        liveUiTree: String,
        userDisplayName: String,
    ): SkyDiveStepDecision {
        val prompt = buildString {
            appendLine("[USER_NAME]=$userDisplayName")
            appendLine("[AGENT GOAL]=$goal")
            appendLine("[STEP]=$stepNumber of $maxSteps")
            if (stepHistory.isNotEmpty()) {
                appendLine("[PREVIOUS STEPS]")
                stepHistory.forEachIndexed { i, s -> appendLine("${i + 1}. $s") }
            }
            appendLine("[ACTIVE SCREEN UI NODES]")
            appendLine(liveUiTree.ifBlank { "No UI nodes visible on screen right now." })
        }

        val jsonText = runWithFallback(primarySkyDiveModel, fallbackSkyDiveModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            return SkyDiveStepDecision(
                done = true,
                action = JarvisAction(JarvisActionType.NONE),
                stepNarration = "SKYDIVE COMPLETE",
                finalReply = "Screen task completed, $userDisplayName.",
            )
        }

        val json = JSONObject(jsonText)
        val done = json.optBoolean("done", false)
        val actionType = JarvisActionType.fromWire(json.optString("actionType"))
        val target = json.optString("target", "").trim()
        val value = json.optString("value", "").trim()
        val waitMs = json.optLong("waitMs", 950L).coerceIn(550L, 2500L)
        val narration = json.optString("stepNarration", "Operating UI").trim().ifBlank { "Operating UI" }
        val finalReply = json.optString("finalReply", "").trim()

        return SkyDiveStepDecision(
            done = done || actionType == JarvisActionType.NONE,
            action = JarvisAction(type = actionType, target = target, value = value),
            stepNarration = narration,
            finalReply = finalReply,
            waitMs = waitMs,
        )
    }

    private fun parseFollowUps(arr: JSONArray?): List<JarvisAction> {
        if (arr == null || arr.length() == 0) return emptyList()
        val list = ArrayList<JarvisAction>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val t = JarvisActionType.fromWire(obj.optString("actionType"))
            if (t != JarvisActionType.NONE) {
                list.add(
                    JarvisAction(
                        type = t,
                        target = obj.optString("target", "").trim(),
                        value = obj.optString("value", "").trim(),
                    )
                )
            }
        }
        return list
    }

    suspend fun streamVisionAnalysis(
        bitmap: Bitmap,
        prompt: String,
        telemetryContext: String,
        onChunk: (String) -> Unit,
    ): String {
        val safePrompt = prompt.ifBlank {
            "Scan this image and identify the key objects, text, or technical details concisely."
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
