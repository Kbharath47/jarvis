package com.example.ai

import com.example.data.ActivityEventEntity
import com.example.data.ChatMessageEntity
import com.example.device.DeviceTelemetry
import com.example.device.InstalledAppInfo
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Self-contained on-device offline neural core bundled inside the APK.
 * Operates completely without internet connectivity using:
 *  1. Bilingual English + Telugu/Tanglish canonical synonym normalization
 *  2. Chained multi-intent decomposition ("torch on, volume 80 and open whatsapp")
 *  3. Hybrid Word-Unigram + Word-Bigram + Char-Trigram cosine intent classifier (30+ prototypes)
 *  4. Fuzzy installed-app matcher + slot extractors (alarms, compound timers, dials, WA, YouTube, maps)
 *  5. Recursive-descent arithmetic expression solver + extended unit converter + habit diagnostics
 */
object LocalNeuralCoreEngine {

    private data class IntentPrototype(
        val type: JarvisActionType,
        val phrases: List<String>,
        val weight: Double = 1.0,
    )

    private val BILINGUAL_CANONICAL_MAP = mapOf(
        "cheyi" to "do",
        "chey" to "do",
        "cheyyi" to "do",
        "pettu" to "on",
        "veyi" to "on",
        "aapu" to "stop",
        "aapeyi" to "stop",
        "bandh" to "off",
        "teeyi" to "open",
        "open cheyi" to "open",
        "penchu" to "increase",
        "ekkuva" to "high",
        "tagginchu" to "decrease",
        "takkuva" to "low",
        "paiki" to "up",
        "kindaki" to "down",
        "vellu" to "go",
        "pampu" to "send",
        "choodu" to "search",
        "samayam" to "time",
        "velugu" to "light",
        "chitikelo" to "fast",
        "mobile" to "phone",
        "torchlight" to "flashlight",
        "display" to "screen",
    )

    private val INTENT_PROTOTYPES = listOf(
        IntentPrototype(
            JarvisActionType.FLASHLIGHT_ON,
            listOf(
                "turn on flashlight", "switch on torch", "enable flash light",
                "light on", "torch on", "illuminate room", "darkness help light",
            ),
            weight = 1.15,
        ),
        IntentPrototype(
            JarvisActionType.FLASHLIGHT_OFF,
            listOf(
                "turn off flashlight", "switch off torch", "disable flash light",
                "light stop", "light off", "torch off", "kill the beam",
            ),
            weight = 1.15,
        ),
        IntentPrototype(
            JarvisActionType.LOCK_SCREEN,
            listOf(
                "lock screen", "lock phone", "secure my device now",
                "turn off display", "put phone to sleep", "screen lock do",
            ),
            weight = 1.1,
        ),
        IntentPrototype(
            JarvisActionType.TAKE_SCREENSHOT,
            listOf(
                "take screenshot", "capture screen", "save screen image",
                "grab screenshot now", "snap this screen",
            ),
            weight = 1.1,
        ),
        IntentPrototype(
            JarvisActionType.GLOBAL_QUICK_SETTINGS,
            listOf(
                "quick settings", "open control center", "show quick toggles",
                "pull down toggles", "expand status panel",
            ),
        ),
        IntentPrototype(
            JarvisActionType.GLOBAL_HOME,
            listOf("go home", "home screen", "minimize app", "return to desktop", "exit to launcher"),
        ),
        IntentPrototype(
            JarvisActionType.GLOBAL_BACK,
            listOf("go back", "previous page", "back go", "press back button", "return previous"),
        ),
        IntentPrototype(
            JarvisActionType.GLOBAL_RECENTS,
            listOf("recent apps", "open app switcher", "show running tasks", "multitask view"),
        ),
        IntentPrototype(
            JarvisActionType.GLOBAL_NOTIFICATIONS,
            listOf("open notifications", "pull down notification shade", "check alerts", "unread notifications"),
        ),
        IntentPrototype(
            JarvisActionType.SCROLL_DOWN,
            listOf("scroll down", "swipe down", "page down", "move down", "read further down"),
        ),
        IntentPrototype(
            JarvisActionType.SCROLL_UP,
            listOf("scroll up", "swipe up", "page up", "move up", "top of page"),
        ),
        IntentPrototype(
            JarvisActionType.SWIPE_LEFT,
            listOf("swipe left", "scroll left", "next slide", "turn page right"),
        ),
        IntentPrototype(
            JarvisActionType.SWIPE_RIGHT,
            listOf("swipe right", "scroll right", "previous slide", "turn page left"),
        ),
        IntentPrototype(
            JarvisActionType.READ_SCREEN,
            listOf("read screen", "what is on screen", "summarize current page", "describe what you see on screen"),
        ),
        IntentPrototype(
            JarvisActionType.VOLUME_UP,
            listOf("volume up", "increase sound", "raise audio", "louder please", "sound increase"),
        ),
        IntentPrototype(
            JarvisActionType.VOLUME_DOWN,
            listOf("volume down", "decrease sound", "lower audio", "quieter please", "sound decrease"),
        ),
        IntentPrototype(
            JarvisActionType.MUTE_AUDIO,
            listOf("mute audio", "silence phone", "zero volume", "sound stop", "mute media"),
        ),
        IntentPrototype(
            JarvisActionType.MEDIA_PLAY_PAUSE,
            listOf("play music", "pause music", "resume playback", "pause video", "song stop"),
        ),
        IntentPrototype(
            JarvisActionType.MEDIA_NEXT,
            listOf("next song", "skip track", "next video", "play next media"),
        ),
        IntentPrototype(
            JarvisActionType.MEDIA_PREVIOUS,
            listOf("previous song", "last track", "go back track", "replay last song"),
        ),
        IntentPrototype(
            JarvisActionType.OPEN_CAMERA,
            listOf("open camera", "take a photo", "launch optics", "start selfie cam"),
        ),
        IntentPrototype(
            JarvisActionType.ACTIVATE_CODE_BLACK,
            listOf("code black", "security lockdown", "anti theft shield", "lockdown alert"),
        ),
        IntentPrototype(
            JarvisActionType.OPEN_SETUP_WIZARD,
            listOf("open permissions", "system permissions", "open setup", "permission wizard", "configure access"),
        ),
        IntentPrototype(
            JarvisActionType.OPEN_VAULT_LOGS,
            listOf("open logs", "system vault", "show history", "open command log", "view vault"),
        ),
        IntentPrototype(
            JarvisActionType.REFRESH_RADAR,
            listOf("open radar", "flight radar", "scan airspace", "nearby planes"),
        ),
        IntentPrototype(
            JarvisActionType.DIAGNOSTICS,
            listOf("system diagnostics", "check battery health", "ram usage report", "device status check", "phone health"),
        ),
    )

    private val CHAIN_SPLIT_REGEX = Regex("\\s+(?:and then|then|and|after that|mariyu|tarvata)\\s+|\\s*[;,]\\s*", RegexOption.IGNORE_CASE)
    private val TIME_REGEX = Regex("(\\d{1,2})(?::|\\s+)(\\d{2})?\\s*(am|pm)?|\\b(\\d{1,2})\\s*(am|pm)\\b", RegexOption.IGNORE_CASE)
    private val RELATIVE_ALARM_REGEX = Regex("(?:in|after)\\s+(\\d+)\\s*(min|minute|minutes|hour|hours|hr|hrs)", RegexOption.IGNORE_CASE)
    private val NUMBER_REGEX = Regex("\\b(\\+?\\d{7,15})\\b")
    private val PERCENT_OF_REGEX = Regex("(-?\\d+(?:\\.\\d+)?)\\s*(?:%|percent)\\s+of\\s+(-?\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)
    private val SQRT_REGEX = Regex("(?:square root|sqrt)\\s+(?:of\\s+)?(\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)
    private val UNIT_REGEX = Regex("(-?\\d+(?:\\.\\d+)?)\\s*(km|kilometers|miles|mi|kg|kilograms|pounds|lbs|celsius|c|fahrenheit|f|cm|centimeters|meters|m|feet|ft|inches|in|gb|gigabytes|mb|megabytes)\\b", RegexOption.IGNORE_CASE)

    fun infer(
        rawPrompt: String,
        telemetry: DeviceTelemetry,
        routineSuggestion: String,
        recentEvents: List<ActivityEventEntity> = emptyList(),
        recentMessages: List<ChatMessageEntity> = emptyList(),
        installedApps: List<InstalledAppInfo> = emptyList(),
        screenSummaryProvider: () -> String = { "" },
    ): JarvisAiResponse {
        val cleaned = OfflineCommandEngine.stripWakeWord(rawPrompt)
        if (cleaned.isBlank()) {
            return JarvisAiResponse(
                spokenReply = "Online and ready, Sir. Tell me what you need.",
                statusTag = "WAKE READY",
            )
        }

        // 1. Multi-step chained execution ("torch on, volume 80 and open whatsapp")
        val lowerRaw = cleaned.lowercase()
        val isSendingCommsBody = (lowerRaw.contains("send") || lowerRaw.contains("say ") || lowerRaw.contains("pampu") || lowerRaw.contains("sms ")) &&
            (lowerRaw.contains("whatsapp") || lowerRaw.contains("message") || lowerRaw.contains("sms"))
        val segments = cleaned.split(CHAIN_SPLIT_REGEX).map { it.trim() }.filter { it.length >= 2 }
        if (segments.size > 1 && !isSendingCommsBody) {
            val resolved = segments.mapNotNull { seg ->
                val sub = inferSingle(seg, telemetry, routineSuggestion, recentEvents, installedApps, screenSummaryProvider)
                if (sub.action.type != JarvisActionType.NONE) sub else null
            }
            if (resolved.size > 1) {
                val actions = resolved.map { it.action }
                return JarvisAiResponse(
                    spokenReply = "Executing ${actions.size} linked commands offline: ${actions.joinToString(", ") { it.type.wireValue.replace('_', ' ') }}, Sir.",
                    action = actions.first(),
                    followUpActions = actions.drop(1),
                    statusTag = "MULTI-EXEC (${actions.size})",
                )
            }
        }

        // 2. Direct slot + deterministic rule match
        val single = inferSingle(cleaned, telemetry, routineSuggestion, recentEvents, installedApps, screenSummaryProvider)
        if (single.action.type != JarvisActionType.NONE || single.statusTag != "OFFLINE AI") {
            return single
        }

        // 3. Offline Math Expression Solver & Unit Converter
        tryEvaluateMathOrUnits(cleaned)?.let { answer ->
            return JarvisAiResponse(
                spokenReply = answer,
                statusTag = "NEURAL CALC",
            )
        }

        // 4. Contextual Conversation & Memory Intelligence
        val canonical = canonicalize(lowerRaw)
        if (canonical.anyContains("who are you", "your name", "nuvvu evaru", "identity")) {
            return JarvisAiResponse(
                spokenReply = "I am J.A.R.V.I.S., your self-contained Stark neural core running natively on ${telemetry.deviceName} (${telemetry.androidVersion}) with full offline execution, Sir.",
                statusTag = "IDENTITY",
            )
        }
        if (canonical.anyContains("how are you", "ela unnav", "bagunnava")) {
            return JarvisAiResponse(
                spokenReply = "All local neural engines are optimal, Sir. Battery is ${telemetry.batteryPercent}% at ${"%.1f".format(telemetry.batteryTempC)}°C and RAM is ${(telemetry.ramRatio * 100).toInt()}% utilized.",
                statusTag = "OFFLINE AI",
            )
        }
        if (canonical.anyContains("what did i ask", "last command", "previous command", "history", "memory")) {
            val prev = recentMessages.lastOrNull { it.role == "user" && it.content != rawPrompt }?.content
            return JarvisAiResponse(
                spokenReply = if (prev != null) {
                    "Your last command in local memory was \"$prev\", Sir."
                } else {
                    "No prior commands recorded in this session yet, Sir."
                },
                statusTag = "MEMORY",
            )
        }
        if (canonical.anyContains("compass", "direction", "facing", "heading", "north", "south")) {
            val cardinal = headingToCardinal(telemetry.compassHeadingDeg)
            return JarvisAiResponse(
                spokenReply = "Magnetic heading is ${telemetry.compassHeadingDeg.toInt()} degrees ($cardinal), Sir.",
                statusTag = "COMPASS",
            )
        }
        if (canonical.anyContains("light level", "lux", "dark here", "bright here")) {
            val luxDesc = when {
                telemetry.ambientLux < 15f -> "very dim"
                telemetry.ambientLux < 150f -> "moderate indoor"
                telemetry.ambientLux < 1200f -> "bright indoor"
                else -> "direct daylight"
            }
            return JarvisAiResponse(
                spokenReply = "Ambient optics read ${telemetry.ambientLux.toInt()} lux ($luxDesc), Sir.",
                statusTag = "OPTICS",
            )
        }

        // 5. Hybrid Bilingual Cosine Classifier (Word + Trigram) over 26 system intents
        val semanticMatch = matchHybridSemanticIntent(canonical)
        if (semanticMatch != null) {
            return buildActionReply(semanticMatch.first, telemetry, semanticMatch.second, screenSummaryProvider)
        }

        // 6. Direct installed-app fuzzy match even without "open" verb ("spotify", "chrome", "phonepe")
        matchInstalledAppFuzzy(canonical, installedApps)?.let { app ->
            return JarvisAiResponse(
                spokenReply = "Launching ${app.label}, Sir.",
                action = JarvisAction(JarvisActionType.OPEN_APP, target = app.label),
                statusTag = "APP MATCH",
            )
        }

        // 7. Intelligent offline fallback with live habit & telemetry awareness
        val topHabit = recentEvents.groupingBy { it.label }.eachCount().maxByOrNull { it.value }?.key
        val habitNote = if (topHabit != null) " Frequent routine: $topHabit." else ""
        return JarvisAiResponse(
            spokenReply = "Offline Neural Core standing by, Sir. Battery ${telemetry.batteryPercent}%, RAM ${(telemetry.ramRatio * 100).toInt()}%, $habitNote Command me to launch apps, control media/volume, take screenshots, swipe/scroll, lock screen, set alarms, or calculate anything.",
            statusTag = "OFFLINE AI",
        )
    }

    private fun inferSingle(
        cleaned: String,
        telemetry: DeviceTelemetry,
        routineSuggestion: String,
        recentEvents: List<ActivityEventEntity>,
        installedApps: List<InstalledAppInfo>,
        screenSummaryProvider: () -> String,
    ): JarvisAiResponse {
        val lower = cleaned.lowercase()
        val canonical = canonicalize(lower)

        // Code Black / Lockout
        if (canonical.anyContains("code black", "lockdown", "anti theft", "security lock")) {
            return JarvisAiResponse(
                spokenReply = "Code Black protocol armed, Sir. Motion shield engaged.",
                action = JarvisAction(JarvisActionType.ACTIVATE_CODE_BLACK),
                statusTag = "CODE BLACK",
            )
        }

        // Screenshot & Quick Settings
        if (canonical.anyContains("screenshot", "capture screen", "snap screen", "screen capture")) {
            return JarvisAiResponse(
                spokenReply = "Capturing screen now, Sir.",
                action = JarvisAction(JarvisActionType.TAKE_SCREENSHOT),
                statusTag = "SCREENSHOT",
            )
        }
        if (canonical.anyContains("quick settings", "control center", "quick toggles")) {
            return JarvisAiResponse(
                spokenReply = "Opening quick settings panel, Sir.",
                action = JarvisAction(JarvisActionType.GLOBAL_QUICK_SETTINGS),
                statusTag = "QUICK PANEL",
            )
        }

        // Instant Device Admin / Accessibility Lock Screen
        if (canonical.anyContains("lock screen", "lock phone", "lock my phone", "screen off", "screen lock")) {
            return JarvisAiResponse(
                spokenReply = "Locking device now, Sir.",
                action = JarvisAction(JarvisActionType.LOCK_SCREEN),
                statusTag = "LOCKED",
            )
        }

        // Accessibility Screen Navigation & Reading
        if (canonical.anyContains("read screen", "read my screen", "what is on screen", "screen lo em undi")) {
            val summary = screenSummaryProvider().ifBlank {
                "Enable Jarvis Accessibility Service once to read screen content across apps, Sir."
            }
            return JarvisAiResponse(summary, JarvisAction(JarvisActionType.READ_SCREEN), statusTag = "SCREEN READ")
        }
        if (canonical.anyContains("scroll down", "swipe down")) {
            return JarvisAiResponse("Scrolling down, Sir.", JarvisAction(JarvisActionType.SCROLL_DOWN), statusTag = "GESTURE")
        }
        if (canonical.anyContains("scroll up", "swipe up")) {
            return JarvisAiResponse("Scrolling up, Sir.", JarvisAction(JarvisActionType.SCROLL_UP), statusTag = "GESTURE")
        }
        if (canonical.anyContains("swipe left", "scroll left", "next reel", "next short")) {
            return JarvisAiResponse("Swiping left, Sir.", JarvisAction(JarvisActionType.SWIPE_LEFT), statusTag = "GESTURE")
        }
        if (canonical.anyContains("swipe right", "scroll right")) {
            return JarvisAiResponse("Swiping right, Sir.", JarvisAction(JarvisActionType.SWIPE_RIGHT), statusTag = "GESTURE")
        }
        if (canonical.anyContains("go home", "home screen", "go to home")) {
            return JarvisAiResponse("Returning to home screen, Sir.", JarvisAction(JarvisActionType.GLOBAL_HOME), statusTag = "HOME")
        }
        if (canonical.anyContains("go back", "press back", "back go")) {
            return JarvisAiResponse("Going back, Sir.", JarvisAction(JarvisActionType.GLOBAL_BACK), statusTag = "BACK")
        }
        if (canonical.anyContains("recent apps", "recents", "app switcher")) {
            return JarvisAiResponse("Opening recent apps, Sir.", JarvisAction(JarvisActionType.GLOBAL_RECENTS), statusTag = "RECENTS")
        }
        if (canonical.anyContains("notifications", "notification bar", "notification shade")) {
            return JarvisAiResponse("Pulling down notifications, Sir.", JarvisAction(JarvisActionType.GLOBAL_NOTIFICATIONS), statusTag = "NOTIFS")
        }

        // Hidden Setup & Radar/Vault Access
        if (canonical.anyContains("open setup", "open permissions", "system permissions", "permission hub")) {
            return JarvisAiResponse("Opening one-time system permissions, Sir.", JarvisAction(JarvisActionType.OPEN_SETUP_WIZARD), statusTag = "SETUP")
        }
        if (canonical.anyContains("radar", "flights", "planes", "airspace")) {
            return JarvisAiResponse("Activating airspace radar, Sir.", JarvisAction(JarvisActionType.REFRESH_RADAR), statusTag = "RADAR")
        }
        if (canonical.anyContains("open vault", "system logs", "open logs", "system vault")) {
            return JarvisAiResponse("Opening Jarvis system vault, Sir.", JarvisAction(JarvisActionType.OPEN_VAULT_LOGS), statusTag = "VAULT")
        }

        // Media Playback Controls
        if (canonical.anyContains("next song", "next track", "skip song", "next video")) {
            return JarvisAiResponse("Skipping to next track, Sir.", JarvisAction(JarvisActionType.MEDIA_NEXT), statusTag = "MEDIA NEXT")
        }
        if (canonical.anyContains("previous song", "previous track", "last song")) {
            return JarvisAiResponse("Playing previous track, Sir.", JarvisAction(JarvisActionType.MEDIA_PREVIOUS), statusTag = "MEDIA PREV")
        }
        if (canonical.anyContains("pause music", "pause song", "stop music", "resume music", "play pause", "play music")) {
            return JarvisAiResponse("Toggling media playback, Sir.", JarvisAction(JarvisActionType.MEDIA_PLAY_PAUSE), statusTag = "MEDIA")
        }

        // Flashlight
        if (canonical.anyContains("torch off", "flashlight off", "flash off", "light off", "light stop")) {
            return JarvisAiResponse("Flashlight deactivated, Sir.", JarvisAction(JarvisActionType.FLASHLIGHT_OFF), statusTag = "TORCH OFF")
        }
        if (canonical.anyContains("torch", "flashlight", "flash on", "light on")) {
            return JarvisAiResponse("Tactical flashlight beam engaged, Sir.", JarvisAction(JarvisActionType.FLASHLIGHT_ON), statusTag = "TORCH ON")
        }

        // Tap text on screen ("click send", "tap play")
        if (lower.startsWith("click ") || lower.startsWith("tap ") || lower.startsWith("press ")) {
            val target = cleaned.replaceFirst(Regex("^(?i)(click|tap|press)\\s+"), "").trim()
            if (target.isNotBlank()) {
                return JarvisAiResponse(
                    spokenReply = "Tapping $target on screen, Sir.",
                    action = JarvisAction(JarvisActionType.CLICK_ON_SCREEN, target = target),
                    statusTag = "A11Y TAP",
                )
            }
        }

        // WhatsApp
        if (lower.anyContains("whatsapp", "whats app")) {
            val phone = NUMBER_REGEX.find(cleaned)?.value.orEmpty()
            val msg = extractMessageBody(cleaned, phone)
            if (phone.isNotBlank() || canonical.anyContains("send", "message", "msg")) {
                return JarvisAiResponse(
                    spokenReply = if (phone.isNotBlank()) "Sending WhatsApp message to $phone, Sir." else "Opening WhatsApp composer, Sir.",
                    action = JarvisAction(JarvisActionType.SEND_WHATSAPP, target = phone, value = msg),
                    statusTag = "WHATSAPP",
                )
            }
            return JarvisAiResponse("Opening WhatsApp, Sir.", JarvisAction(JarvisActionType.OPEN_APP, target = "whatsapp"), statusTag = "WHATSAPP")
        }

        // SMS
        if (lower.anyContains("sms", "text message")) {
            val phone = NUMBER_REGEX.find(cleaned)?.value.orEmpty()
            val body = extractMessageBody(cleaned, phone)
            return JarvisAiResponse("Opening SMS composer, Sir.", JarvisAction(JarvisActionType.SEND_SMS, target = phone, value = body), statusTag = "SMS")
        }

        // Call / Dial
        if (canonical.anyContains("call ", "dial ", "phone do")) {
            val phone = NUMBER_REGEX.find(cleaned)?.value.orEmpty()
            if (phone.isNotBlank()) {
                return JarvisAiResponse("Dialing $phone, Sir.", JarvisAction(JarvisActionType.DIAL_NUMBER, target = phone), statusTag = "DIALER")
            }
        }

        // YouTube
        if (lower.contains("youtube")) {
            val query = cleaned
                .replace(Regex("(?i)(on youtube|in youtube|youtube lo|youtube|play|search|pettu|choodu|open|cheyi|song|video)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            return if (query.isNotBlank()) {
                JarvisAiResponse("Searching YouTube for $query, Sir.", JarvisAction(JarvisActionType.SEARCH_YOUTUBE, target = query), statusTag = "YOUTUBE")
            } else {
                JarvisAiResponse("Opening YouTube, Sir.", JarvisAction(JarvisActionType.OPEN_APP, target = "youtube"), statusTag = "YOUTUBE")
            }
        }

        // Volume (percentage OR incremental up/down OR mute)
        if (canonical.anyContains("mute", "silent", "sound off", "sound stop")) {
            return JarvisAiResponse("Audio silenced, Sir.", JarvisAction(JarvisActionType.MUTE_AUDIO), statusTag = "MUTED")
        }
        if (canonical.anyContains("volume", "sound", "audio")) {
            val explicitPct = Regex("(\\d{1,3})").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 100)
            if (explicitPct != null) {
                return JarvisAiResponse("Media volume set to $explicitPct percent, Sir.", JarvisAction(JarvisActionType.SET_VOLUME, value = explicitPct.toString()), statusTag = "VOL $explicitPct%")
            }
            if (canonical.anyContains("up", "increase", "louder", "raise", "high", "max", "full")) {
                return if (canonical.anyContains("max", "full")) {
                    JarvisAiResponse("Volume at 100 percent, Sir.", JarvisAction(JarvisActionType.SET_VOLUME, value = "100"), statusTag = "VOL 100%")
                } else {
                    JarvisAiResponse("Increasing media volume, Sir.", JarvisAction(JarvisActionType.VOLUME_UP), statusTag = "VOL+")
                }
            }
            if (canonical.anyContains("down", "decrease", "lower", "quieter", "low")) {
                return JarvisAiResponse("Decreasing media volume, Sir.", JarvisAction(JarvisActionType.VOLUME_DOWN), statusTag = "VOL-")
            }
            val pct = if (canonical.anyContains("half", "medium")) 50 else 75
            return JarvisAiResponse("Media volume set to $pct percent, Sir.", JarvisAction(JarvisActionType.SET_VOLUME, value = pct.toString()), statusTag = "VOL $pct%")
        }

        // Alarm (absolute or relative "in 20 minutes")
        if (lower.anyContains("alarm", "wake me")) {
            RELATIVE_ALARM_REGEX.find(lower)?.let { rm ->
                val amount = rm.groupValues[1].toIntOrNull() ?: 15
                val unit = rm.groupValues[2].lowercase()
                val addMinutes = if (unit.startsWith("h")) amount * 60 else amount
                val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, addMinutes) }
                val hr = cal.get(Calendar.HOUR_OF_DAY)
                val min = cal.get(Calendar.MINUTE)
                return JarvisAiResponse(
                    spokenReply = "Setting alarm for %02d:%02d, Sir.".format(hr, min),
                    action = JarvisAction(JarvisActionType.SET_ALARM, target = "J.A.R.V.I.S. Alarm", hour = hr, minute = min),
                    statusTag = "ALARM",
                )
            }
            val m = TIME_REGEX.find(lower)
            var hour = (m?.groupValues?.getOrNull(1)?.takeIf { it.isNotEmpty() } ?: m?.groupValues?.getOrNull(4))?.toIntOrNull() ?: 7
            val min = m?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
            val amPm = (m?.groupValues?.getOrNull(3)?.takeIf { it.isNotEmpty() } ?: m?.groupValues?.getOrNull(5))?.lowercase().orEmpty()
            if (amPm == "pm" && hour in 1..11) hour += 12
            if (amPm == "am" && hour == 12) hour = 0
            hour = hour.coerceIn(0, 23)
            return JarvisAiResponse(
                spokenReply = "Setting alarm for %02d:%02d, Sir.".format(hour, min),
                action = JarvisAction(JarvisActionType.SET_ALARM, target = "J.A.R.V.I.S. Alarm", hour = hour, minute = min),
                statusTag = "ALARM",
            )
        }

        // Compound & Natural-Language Timers ("2 minutes 30 seconds", "half hour timer")
        if (lower.contains("timer")) {
            val seconds = parseTimerSeconds(lower)
            return JarvisAiResponse(
                spokenReply = "Timer initialized for $seconds seconds, Sir.",
                action = JarvisAction(JarvisActionType.SET_TIMER, target = "J.A.R.V.I.S. Timer", value = seconds.toString()),
                statusTag = "TIMER",
            )
        }

        // Maps
        if (lower.anyContains("maps", "directions", "navigate", "route to", "daggara")) {
            val dest = cleaned
                .replace(Regex("(?i)(open maps|directions to|navigate to|route to|maps to|maps|location)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (dest.isNotBlank()) {
                return JarvisAiResponse("Plotting route to $dest, Sir.", JarvisAction(JarvisActionType.OPEN_MAPS, target = dest), statusTag = "MAPS")
            }
        }

        // Settings Panels & Camera
        if (lower.anyContains("wifi", "wi-fi")) return JarvisAiResponse("Opening Wi-Fi settings, Sir.", JarvisAction(JarvisActionType.OPEN_SETTINGS, target = "wifi"), statusTag = "WIFI")
        if (lower.contains("bluetooth")) return JarvisAiResponse("Opening Bluetooth settings, Sir.", JarvisAction(JarvisActionType.OPEN_SETTINGS, target = "bluetooth"), statusTag = "BT")
        if (lower.anyContains("brightness", "display settings")) return JarvisAiResponse("Opening Display settings, Sir.", JarvisAction(JarvisActionType.OPEN_SETTINGS, target = "display"), statusTag = "DISPLAY")
        if (lower.anyContains("battery settings", "power settings")) return JarvisAiResponse("Opening Battery settings, Sir.", JarvisAction(JarvisActionType.OPEN_SETTINGS, target = "battery"), statusTag = "POWER")
        if (lower.contains("camera") || lower.contains("selfie")) return JarvisAiResponse("Optics online. Launching camera, Sir.", JarvisAction(JarvisActionType.OPEN_CAMERA), statusTag = "CAMERA")

        // Time / Date / Diagnostics / Habit Suggestions
        if (canonical.anyContains("what time", "current time", "time now", "tell me time") || canonical == "time") {
            val now = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            return JarvisAiResponse("It is $now, Sir.", statusTag = "CLOCK")
        }
        if (canonical.anyContains("date", "today", "what day")) {
            val today = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())
            return JarvisAiResponse("Today is $today, Sir.", statusTag = "DATE")
        }
        if (canonical.anyContains("battery", "ram", "storage", "temp", "diagnostics", "charge", "briefing")) {
            val ramPct = (telemetry.ramRatio * 100).toInt()
            val storePct = (telemetry.storageRatio * 100).toInt()
            val summary = "System health: Battery ${telemetry.batteryPercent}% (${if (telemetry.isCharging) "charging" else "discharging"}, ${"%.1f".format(telemetry.batteryTempC)}°C), RAM $ramPct%, Storage $storePct% used."
            return JarvisAiResponse("$summary $routineSuggestion", JarvisAction(JarvisActionType.DIAGNOSTICS), statusTag = "TELEMETRY")
        }
        if (canonical.anyContains("suggest", "routine", "habit", "advice", "idea", "day plan")) {
            val count = recentEvents.size
            val prefix = if (count > 0) "Analyzing $count recorded daily activities: " else ""
            return JarvisAiResponse("$prefix$routineSuggestion", statusTag = "ADVISOR")
        }

        // Open Any Installed App (supports fuzzy match against live installed app list!)
        if (canonical.anyContains("open", "launch", "start")) {
            val rawTarget = cleaned
                .replace(Regex("(?i)\\b(open|launch|start|cheyi|chey|teeyi|app|please|sir|jarvis)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (rawTarget.isNotBlank()) {
                val matched = matchInstalledAppFuzzy(rawTarget, installedApps)
                val targetName = matched?.label ?: rawTarget
                return JarvisAiResponse("Opening $targetName, Sir.", JarvisAction(JarvisActionType.OPEN_APP, target = targetName), statusTag = "LAUNCH")
            }
        }

        return JarvisAiResponse(spokenReply = "", statusTag = "OFFLINE AI")
    }

    private fun parseTimerSeconds(lower: String): Int {
        if (lower.contains("half an hour") || lower.contains("half hour")) return 1800
        var total = 0
        Regex("(\\d+)\\s*(h|hr|hrs|hour|hours)").findAll(lower).forEach {
            total += (it.groupValues[1].toIntOrNull() ?: 0) * 3600
        }
        Regex("(\\d+)\\s*(m|min|mins|minute|minutes)").findAll(lower).forEach {
            total += (it.groupValues[1].toIntOrNull() ?: 0) * 60
        }
        Regex("(\\d+)\\s*(s|sec|secs|second|seconds)").findAll(lower).forEach {
            total += (it.groupValues[1].toIntOrNull() ?: 0)
        }
        if (total > 0) return total.coerceAtLeast(1)
        val fallbackNum = Regex("(\\d+)").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 5
        return fallbackNum * 60
    }

    private fun matchInstalledAppFuzzy(query: String, apps: List<InstalledAppInfo>): InstalledAppInfo? {
        if (apps.isEmpty()) return null
        val q = query.trim().lowercase()
        if (q.length < 2) return null
        apps.firstOrNull { it.label.equals(q, ignoreCase = true) }?.let { return it }
        apps.firstOrNull { it.label.lowercase().contains(q) && q.length >= 4 }?.let { return it }
        val qVec = charTrigramVector(q)
        var best: InstalledAppInfo? = null
        var bestScore = 0.0
        for (app in apps) {
            val score = cosine(qVec, charTrigramVector(app.label.lowercase()))
            if (score > bestScore) {
                bestScore = score
                best = app
            }
        }
        return if (bestScore >= 0.56) best else null
    }

    private fun buildActionReply(
        type: JarvisActionType,
        telemetry: DeviceTelemetry,
        confidence: Double,
        screenSummaryProvider: () -> String,
    ): JarvisAiResponse {
        val reply = when (type) {
            JarvisActionType.FLASHLIGHT_ON -> "Flashlight enabled, Sir."
            JarvisActionType.FLASHLIGHT_OFF -> "Flashlight off, Sir."
            JarvisActionType.LOCK_SCREEN -> "Locking device, Sir."
            JarvisActionType.TAKE_SCREENSHOT -> "Capturing screenshot, Sir."
            JarvisActionType.GLOBAL_QUICK_SETTINGS -> "Opening quick settings, Sir."
            JarvisActionType.GLOBAL_HOME -> "Going home, Sir."
            JarvisActionType.GLOBAL_BACK -> "Going back, Sir."
            JarvisActionType.GLOBAL_RECENTS -> "Opening recent apps, Sir."
            JarvisActionType.GLOBAL_NOTIFICATIONS -> "Opening notifications, Sir."
            JarvisActionType.SCROLL_DOWN -> "Scrolling down, Sir."
            JarvisActionType.SCROLL_UP -> "Scrolling up, Sir."
            JarvisActionType.SWIPE_LEFT -> "Swiping left, Sir."
            JarvisActionType.SWIPE_RIGHT -> "Swiping right, Sir."
            JarvisActionType.READ_SCREEN -> screenSummaryProvider().ifBlank { "Screen read ready once Accessibility is enabled, Sir." }
            JarvisActionType.VOLUME_UP -> "Increasing volume, Sir."
            JarvisActionType.VOLUME_DOWN -> "Decreasing volume, Sir."
            JarvisActionType.MUTE_AUDIO -> "Audio muted, Sir."
            JarvisActionType.MEDIA_PLAY_PAUSE -> "Toggling playback, Sir."
            JarvisActionType.MEDIA_NEXT -> "Skipping track, Sir."
            JarvisActionType.MEDIA_PREVIOUS -> "Previous track, Sir."
            JarvisActionType.OPEN_CAMERA -> "Launching camera, Sir."
            JarvisActionType.ACTIVATE_CODE_BLACK -> "Code Black armed, Sir."
            JarvisActionType.OPEN_SETUP_WIZARD -> "Opening system permissions, Sir."
            JarvisActionType.OPEN_VAULT_LOGS -> "Opening system vault, Sir."
            JarvisActionType.REFRESH_RADAR -> "Refreshing airspace radar, Sir."
            else -> "Battery ${telemetry.batteryPercent}%, RAM ${(telemetry.ramRatio * 100).toInt()}%, Sir."
        }
        val pct = (confidence * 100).toInt().coerceIn(50, 99)
        return JarvisAiResponse(spokenReply = reply, action = JarvisAction(type), statusTag = "NEURAL $pct%")
    }

    private fun canonicalize(rawLower: String): String {
        var text = rawLower.replace(Regex("[^a-z0-9 %+\\-*/.=]"), " ").replace(Regex("\\s+"), " ").trim()
        for ((src, dst) in BILINGUAL_CANONICAL_MAP) {
            text = text.replace(Regex("\\b${Regex.escape(src)}\\b"), dst)
        }
        return text
    }

    /**
     * Hybrid Weighted Cosine Similarity over Word-Unigrams, Word-Bigrams, and Character-Trigrams.
     */
    private fun matchHybridSemanticIntent(canonicalQuery: String): Pair<JarvisActionType, Double>? {
        val qVec = hybridFeatureVector(canonicalQuery)
        if (qVec.isEmpty()) return null
        var bestType: JarvisActionType? = null
        var bestScore = 0.0
        for (proto in INTENT_PROTOTYPES) {
            for (phrase in proto.phrases) {
                val sim = cosine(qVec, hybridFeatureVector(phrase)) * proto.weight
                if (sim > bestScore) {
                    bestScore = sim
                    bestType = proto.type
                }
            }
        }
        return if (bestType != null && bestScore >= 0.40) bestType to bestScore else null
    }

    private fun hybridFeatureVector(text: String): Map<String, Double> {
        val vec = HashMap<String, Double>()
        charTrigramVector(text).forEach { (k, v) -> vec["c:$k"] = v * 0.55 }
        val words = text.split(" ").filter { it.length >= 2 }
        words.forEach { w -> vec["w:$w"] = (vec["w:$w"] ?: 0.0) + 1.35 }
        for (i in 0 until words.size - 1) {
            val bg = "b:${words[i]}_${words[i + 1]}"
            vec[bg] = (vec[bg] ?: 0.0) + 1.85
        }
        return vec
    }

    private fun charTrigramVector(text: String): Map<String, Double> {
        val norm = " ${text.lowercase().replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()} "
        if (norm.length < 3) return emptyMap()
        val counts = HashMap<String, Double>()
        for (i in 0..norm.length - 3) {
            val gram = norm.substring(i, i + 3)
            counts[gram] = (counts[gram] ?: 0.0) + 1.0
        }
        return counts
    }

    private fun cosine(a: Map<String, Double>, b: Map<String, Double>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for ((k, v) in a) {
            normA += v * v
            b[k]?.let { dot += v * it }
        }
        for (v in b.values) normB += v * v
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom == 0.0) 0.0 else dot / denom
    }

    private fun tryEvaluateMathOrUnits(input: String): String? {
        PERCENT_OF_REGEX.find(input)?.let { m ->
            val pct = m.groupValues[1].toDoubleOrNull() ?: return@let
            val base = m.groupValues[2].toDoubleOrNull() ?: return@let
            val res = (pct / 100.0) * base
            return "${formatNum(pct)}% of ${formatNum(base)} is ${formatNum(res)}, Sir."
        }
        SQRT_REGEX.find(input)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let
            if (v >= 0.0) {
                return "Square root of ${formatNum(v)} is ${formatNum(sqrt(v))}, Sir."
            }
        }

        // Convert English math words to operators and solve full multi-operator arithmetic expression
        val exprCandidate = input.lowercase()
            .replace(Regex("^(?:what is|calculate|solve|compute|evaluate)\\s+"), "")
            .replace("plus", "+")
            .replace("minus", "-")
            .replace("multiplied by", "*")
            .replace("times", "*")
            .replace("into", "*")
            .replace("divided by", "/")
            .replace("x", "*")
            .replace("×", "*")
            .replace("÷", "/")
            .trim()
        if (exprCandidate.any { it in charArrayOf('+', '-', '*', '/', '^') } && exprCandidate.any { it.isDigit() }) {
            evaluateExpression(exprCandidate)?.let { value ->
                return "The answer is ${formatNum(value)}, Sir."
            }
        }

        UNIT_REGEX.find(input)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return null
            return when (m.groupValues[2].lowercase()) {
                "km", "kilometers" -> "${formatNum(v)} km equals ${formatNum(v * 0.621371)} miles, Sir."
                "miles", "mi" -> "${formatNum(v)} miles equals ${formatNum(v * 1.60934)} km, Sir."
                "kg", "kilograms" -> "${formatNum(v)} kg equals ${formatNum(v * 2.20462)} pounds, Sir."
                "lbs", "pounds" -> "${formatNum(v)} pounds equals ${formatNum(v * 0.453592)} kg, Sir."
                "c", "celsius" -> "${formatNum(v)}°C equals ${formatNum(v * 9.0 / 5.0 + 32.0)}°F, Sir."
                "f", "fahrenheit" -> "${formatNum(v)}°F equals ${formatNum((v - 32.0) * 5.0 / 9.0)}°C, Sir."
                "cm", "centimeters" -> "${formatNum(v)} cm equals ${formatNum(v * 0.393701)} inches, Sir."
                "in", "inches" -> "${formatNum(v)} inches equals ${formatNum(v * 2.54)} cm, Sir."
                "m", "meters" -> "${formatNum(v)} meters equals ${formatNum(v * 3.28084)} feet, Sir."
                "ft", "feet" -> "${formatNum(v)} feet equals ${formatNum(v * 0.3048)} meters, Sir."
                "gb", "gigabytes" -> "${formatNum(v)} GB equals ${formatNum(v * 1024.0)} MB, Sir."
                "mb", "megabytes" -> "${formatNum(v)} MB equals ${formatNum(v / 1024.0)} GB, Sir."
                else -> null
            }
        }
        return null
    }

    /**
     * Pure Kotlin recursive-descent arithmetic expression evaluator (+, -, *, /, ^, parentheses).
     */
    private fun evaluateExpression(str: String): Double? {
        val clean = str.filter { it.isDigit() || it in charArrayOf('.', '+', '-', '*', '/', '^', '(', ')') }
        if (clean.isBlank()) return null
        return runCatching {
            object {
                var pos = -1
                var ch = 0
                fun nextChar() { ch = if (++pos < clean.length) clean[pos].code else -1 }
                fun eat(charToEat: Int): Boolean {
                    if (ch == charToEat) { nextChar(); return true }
                    return false
                }
                fun parse(): Double {
                    nextChar()
                    val x = parseExpression()
                    if (pos < clean.length) throw IllegalArgumentException("Unexpected char")
                    return x
                }
                fun parseExpression(): Double {
                    var x = parseTerm()
                    while (true) {
                        x = when {
                            eat('+'.code) -> x + parseTerm()
                            eat('-'.code) -> x - parseTerm()
                            else -> return x
                        }
                    }
                }
                fun parseTerm(): Double {
                    var x = parseFactor()
                    while (true) {
                        x = when {
                            eat('*'.code) -> x * parseFactor()
                            eat('/'.code) -> {
                                val d = parseFactor()
                                if (d == 0.0) Double.NaN else x / d
                            }
                            else -> return x
                        }
                    }
                }
                fun parseFactor(): Double {
                    if (eat('+'.code)) return parseFactor()
                    if (eat('-'.code)) return -parseFactor()
                    var x: Double
                    val startPos = pos
                    if (eat('('.code)) {
                        x = parseExpression()
                        if (!eat(')'.code)) throw IllegalArgumentException("Missing )")
                    } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                        while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                        x = clean.substring(startPos, pos).toDouble()
                    } else {
                        throw IllegalArgumentException("Unexpected")
                    }
                    if (eat('^'.code)) x = x.pow(parseFactor())
                    return x
                }
            }.parse().takeIf { !it.isNaN() && !it.isInfinite() }
        }.getOrNull()
    }

    private fun formatNum(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else "%.2f".format(Locale.US, value)

    private fun headingToCardinal(deg: Float): String {
        val dirs = arrayOf("North", "Northeast", "East", "Southeast", "South", "Southwest", "West", "Northwest")
        val idx = (((deg + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
        return dirs[idx]
    }

    private fun extractMessageBody(raw: String, phone: String): String {
        var text = raw
        if (phone.isNotBlank()) text = text.replace(phone, " ")
        return text
            .replace(Regex("(?i)\\b(send|whatsapp|whats app|sms|message|msg|saying|that|to|cheyi|pampu|text)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun String.anyContains(vararg needles: String): Boolean =
        needles.any { this.contains(it, ignoreCase = true) }
}
