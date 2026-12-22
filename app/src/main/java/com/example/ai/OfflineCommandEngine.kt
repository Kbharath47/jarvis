package com.example.ai

import com.example.data.ActivityEventEntity
import com.example.data.ChatMessageEntity
import com.example.device.DeviceTelemetry
import com.example.device.InstalledAppInfo

object OfflineCommandEngine {

    private val WAKE_WORDS = listOf(
        "jarvis", "jarves", "javis", "jarbis", "jar wish", "jar was",
        "darvis", "charvis", "travis", "javed", "j.a.r.v.i.s", "జార్విస్",
        "friday", "fryday", "freeday", "fri day", "f.r.i.d.a.y", "ఫ్రైడే",
    )

    private val WAKE_PREFIX_REGEX = Regex(
        "^(?:hey\\s+|ok\\s+|hi\\s+|hello\\s+|bro\\s+|yo\\s+|హాయ్\\s+|హలో\\s+)?(?:jarvis|jarves|javis|jarbis|jar\\s+wish|jar\\s+was|darvis|charvis|travis|javed|j\\.a\\.r\\.v\\.i\\.s\\.?|జార్విస్|friday|fryday|freeday|fri\\s+day|f\\.r\\.i\\.d\\.a\\.y\\.?|ఫ్రైడే)[\\s,.:;!?-]*",
        RegexOption.IGNORE_CASE,
    )

    private val TELUGU_SCRIPT_TO_TANGLISH = listOf(
        "జార్విస్" to "jarvis",
        "ఫ్రైడే" to "friday",
        "టోనీ స్టార్క్" to "tony stark",
        "వాట్సాప్" to "whatsapp",
        "యూట్యూబ్" to "youtube",
        "ఇన్‌స్టాగ్రామ్" to "instagram",
        "ఇన్స్టాగ్రామ్" to "instagram",
        "ఫోన్‌పే" to "phonepe",
        "గూగుల్ పే" to "gpay",
        "గూగుల్" to "google",
        "క్రోమ్" to "chrome",
        "మ్యాప్స్" to "maps",
        "కెమెరా" to "camera",
        "సెట్టింగ్స్" to "settings",
        "గ్యాలరీ" to "gallery",
        "మ్యూజిక్" to "music",
        "కాల్" to "call",
        "ఫోన్" to "phone",
        "లైట్" to "light",
        "టార్చ్" to "torch",
        "వెయ్యి" to "on",
        "వెలిగించు" to "on",
        "ఆర్పెయ్యి" to "off",
        "ఆన్ చెయ్యి" to "on",
        "ఆన్" to "on",
        "ఆఫ్ చెయ్యి" to "off",
        "ఆఫ్" to "off",
        "బంద్" to "off",
        "ఆపు" to "stop",
        "కిందకి" to "down",
        "పైకి" to "up",
        "స్క్రోల్" to "scroll",
        "వెనక్కి" to "back",
        "హోమ్" to "home",
        "లాక్" to "lock",
        "ఓపెన్ చెయ్యి" to "open",
        "ఓపెన్" to "open",
        "తెరువు" to "open",
        "టైప్ చెయ్యి" to "type",
        "టైప్" to "type",
        "రాయి" to "type",
        "నొక్కు" to "click",
        "క్లిక్" to "click",
        "సెర్చ్" to "search",
        "వెతుకు" to "search",
        "సెండ్" to "send",
        "పంపు" to "send",
        "వాల్యూమ్" to "volume",
        "సౌండ్" to "sound",
        "పెంచు" to "increase",
        "తగ్గించు" to "decrease",
        "స్క్రీన్ షాట్" to "screenshot",
        "స్క్రీన్ చదువు" to "read screen",
        "సమయం" to "time",
        "టైం ఎంత" to "what time",
        "బ్యాటరీ ఎంత" to "battery status",
        "నా పేరు" to "my name is",
        "నీ పేరు" to "your name is",
        "హలో" to "hello",
        "హాయ్" to "hi",
        "ధన్యవాదాలు" to "thank you",
        "అమ్మ" to "mom",
        "నాన్న" to "dad",
        "సైలెంట్" to "silent",
        "వైబ్రేట్" to "vibrate",
        "రింగ్" to "ring",
        "బ్రైట్‌నెస్" to "brightness",
        "బ్రైట్నెస్" to "brightness",
        "వైఫై" to "wifi",
        "బ్లూటూత్" to "bluetooth",
        "హాట్‌స్పాట్" to "hotspot",
        "హాట్స్పాట్" to "hotspot",
        "డార్క్ మోడ్" to "dark mode",
        "రిమైండర్" to "reminder",
        "క్యాలెండర్" to "calendar",
        "మెయిల్" to "email",
        "వాతావరణం" to "weather",
        "వార్తలు" to "news",
        "కనిపెట్టు" to "find",
        "చెప్పు" to "tell me",
        "చెయ్యి" to "cheyi",
        "కి" to "to",
    )

    fun containsWakeWord(text: String): Boolean {
        val lower = text.lowercase()
        return WAKE_WORDS.any { lower.contains(it) }
    }

    fun normalizeTeluguToTanglish(text: String): String {
        var normalized = text.trim()
        for ((te, en) in TELUGU_SCRIPT_TO_TANGLISH) {
            if (normalized.contains(te)) {
                normalized = normalized.replace(te, " $en ")
            }
        }
        return normalized.replace(Regex("\\s+"), " ").trim()
    }

    fun stripWakeWord(text: String): String {
        val normalized = normalizeTeluguToTanglish(text)
        return normalized.replace(WAKE_PREFIX_REGEX, "").replace(Regex("\\s+"), " ").trim()
    }

    fun interpretOffline(
        rawPrompt: String,
        telemetry: DeviceTelemetry,
        routineSuggestion: String,
        recentEvents: List<ActivityEventEntity> = emptyList(),
        recentMessages: List<ChatMessageEntity> = emptyList(),
        installedApps: List<InstalledAppInfo> = emptyList(),
        userDisplayName: String = "Tony Stark",
        assistantName: String = "JARVIS",
        isFirstGreeting: Boolean = false,
        screenSummaryProvider: () -> String = { "" },
    ): JarvisAiResponse = LocalNeuralCoreEngine.infer(
        rawPrompt = rawPrompt,
        telemetry = telemetry,
        routineSuggestion = routineSuggestion,
        recentEvents = recentEvents,
        recentMessages = recentMessages,
        installedApps = installedApps,
        userDisplayName = userDisplayName,
        assistantName = assistantName,
        isFirstGreeting = isFirstGreeting,
        screenSummaryProvider = screenSummaryProvider,
    )
}
