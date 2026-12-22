package com.example.ai

import com.example.data.ActivityEventEntity
import com.example.device.DeviceTelemetry
import java.util.Calendar

data class ProactiveSuggestion(
    val title: String,
    val message: String,
    val commandToRun: String,
    val tag: String,
)

object RoutineAdvisorEngine {

    fun currentHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    fun currentTimeBucket(hour: Int = currentHour()): String = when (hour) {
        in 5..11 -> "MORNING"
        in 12..16 -> "AFTERNOON"
        in 17..21 -> "EVENING"
        else -> "NIGHT"
    }

    fun buildRoutineContextSummary(events: List<ActivityEventEntity>): String {
        if (events.isEmpty()) {
            return "TimeBucket=${currentTimeBucket()} | EventsRecorded=0 (just started learning user routine)"
        }
        val topCategory = events.groupingBy { it.category }.eachCount().maxByOrNull { it.value }?.key ?: "ASSISTANT"
        val topLabels = events.groupingBy { it.label }.eachCount()
            .entries.sortedByDescending { it.value }.take(3)
            .joinToString { "${it.key}(${it.value}x)" }
        val peakHour = events.groupingBy { it.hourOfDay }.eachCount().maxByOrNull { it.value }?.key ?: currentHour()
        return "TimeBucket=${currentTimeBucket()} | Events=${events.size} | TopCategory=$topCategory | TopActions=[$topLabels] | PeakHour=${"%02d:00".format(peakHour)}"
    }

    fun generateLocalSuggestions(
        events: List<ActivityEventEntity>,
        telemetry: DeviceTelemetry,
    ): List<ProactiveSuggestion> {
        val hour = currentHour()
        val bucket = currentTimeBucket(hour)
        val suggestions = mutableListOf<ProactiveSuggestion>()

        // 1. Live Battery & Thermal Intelligence
        if (!telemetry.isCharging && telemetry.batteryPercent in 1..25) {
            suggestions += ProactiveSuggestion(
                title = "Low Power Reserve (${telemetry.batteryPercent}%)",
                message = "Battery is running low. Check battery panel or dim display to extend uptime.",
                commandToRun = "Open battery settings",
                tag = "POWER",
            )
        } else if (telemetry.batteryTempC >= 40f) {
            suggestions += ProactiveSuggestion(
                title = "Thermal Alert (${"%.1f".format(telemetry.batteryTempC)}°C)",
                message = "Device temperature is elevated. Pause heavy apps for a few minutes, Sir.",
                commandToRun = "Battery status briefing",
                tag = "THERMAL",
            )
        }

        // 2. Time-of-day Smart Life Circle Suggestion
        when (bucket) {
            "MORNING" -> suggestions += ProactiveSuggestion(
                title = "Morning Kickoff Protocol",
                message = "Good morning, Sir. Ready to brief your phone status and check your day's radar?",
                commandToRun = "Give me my morning status briefing and one productivity tip.",
                tag = "MORNING",
            )
            "AFTERNOON" -> suggestions += ProactiveSuggestion(
                title = "Afternoon Focus Check",
                message = "Peak daylight hours. Quick hydration break and RAM check recommended.",
                commandToRun = "Check my battery, RAM, and suggest a focus tip.",
                tag = "FOCUS",
            )
            "EVENING" -> suggestions += ProactiveSuggestion(
                title = "Evening Wrap-Up",
                message = "Unwind mode available. Want to silence alerts or launch YouTube music?",
                commandToRun = "Open YouTube and search relaxing music",
                tag = "EVENING",
            )
            else -> suggestions += ProactiveSuggestion(
                title = "Night Shield & Rest",
                message = "Late-night activity detected. Consider Night Stealth mode and setting tomorrow's alarm.",
                commandToRun = "Mute audio volume and turn off the flashlight.",
                tag = "NIGHT",
            )
        }

        // 3. Real Learned Habit Insight from Room Activity Events
        val topLabel = events.groupingBy { it.label }.eachCount().maxByOrNull { it.value }
        if (topLabel != null && topLabel.value >= 2) {
            suggestions += ProactiveSuggestion(
                title = "Habit Learned: ${topLabel.key}",
                message = "You use \"${topLabel.key}\" frequently (${topLabel.value} times recently). Tap to run instantly.",
                commandToRun = topLabel.key,
                tag = "HABIT",
            )
        } else {
            suggestions += ProactiveSuggestion(
                title = "Check Overhead Airspace",
                message = "Run a live OpenSky radar scan around your sector or GPS coordinates.",
                commandToRun = "Refresh the flight radar",
                tag = "RADAR",
            )
        }

        return suggestions.take(3)
    }

    fun pickSpokenAdvice(events: List<ActivityEventEntity>, telemetry: DeviceTelemetry): String {
        return generateLocalSuggestions(events, telemetry).firstOrNull()?.message
            ?: "All systems optimal, Sir. Stay focused and hydrated."
    }
}
