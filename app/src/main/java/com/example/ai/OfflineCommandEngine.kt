package com.example.ai

import com.example.data.ActivityEventEntity
import com.example.data.ChatMessageEntity
import com.example.device.DeviceTelemetry
import com.example.device.InstalledAppInfo

object OfflineCommandEngine {

    private val WAKE_PREFIX_REGEX = Regex(
        "^(?:hey\\s+|ok\\s+|hi\\s+|hello\\s+|bro\\s+|yo\\s+)?(?:jarvis|jarves|j\\.a\\.r\\.v\\.i\\.s\\.?|జార్విస్)[\\s,.:;!?-]*",
        RegexOption.IGNORE_CASE,
    )

    fun containsWakeWord(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("jarvis") || lower.contains("jarves") || lower.contains("జార్విస్")
    }

    fun stripWakeWord(text: String): String {
        return text.trim().replace(WAKE_PREFIX_REGEX, "").trim()
    }

    fun interpretOffline(
        rawPrompt: String,
        telemetry: DeviceTelemetry,
        routineSuggestion: String,
        recentEvents: List<ActivityEventEntity> = emptyList(),
        recentMessages: List<ChatMessageEntity> = emptyList(),
        installedApps: List<InstalledAppInfo> = emptyList(),
        screenSummaryProvider: () -> String = { "" },
    ): JarvisAiResponse = LocalNeuralCoreEngine.infer(
        rawPrompt = rawPrompt,
        telemetry = telemetry,
        routineSuggestion = routineSuggestion,
        recentEvents = recentEvents,
        recentMessages = recentMessages,
        installedApps = installedApps,
        screenSummaryProvider = screenSummaryProvider,
    )
}
