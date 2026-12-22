package com.example

import com.example.ai.JarvisActionType
import com.example.ai.LocalNeuralCoreEngine
import com.example.device.DeviceTelemetry
import com.example.device.InstalledAppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalNeuralCoreEngineTest {

    private val telemetry = DeviceTelemetry(
        batteryPercent = 82,
        isCharging = false,
        batteryTempC = 32.5f,
        ramUsedGb = 4.0f,
        ramTotalGb = 12.0f,
        storageUsedGb = 110f,
        storageTotalGb = 256f,
        compassHeadingDeg = 92f,
        ambientLux = 420f,
    )

    private val apps = listOf(
        InstalledAppInfo("WhatsApp", "com.whatsapp"),
        InstalledAppInfo("YouTube", "com.google.android.youtube"),
        InstalledAppInfo("Spotify", "com.spotify.music"),
        InstalledAppInfo("PhonePe", "com.phonepe.app"),
    )

    @Test
    fun chainedCommandsResolveWithoutInternet() {
        val res = LocalNeuralCoreEngine.infer(
            rawPrompt = "Jarvis torch on and volume 80 and open whatsapp",
            telemetry = telemetry,
            routineSuggestion = "All systems optimal.",
            installedApps = apps,
        )
        assertEquals(JarvisActionType.FLASHLIGHT_ON, res.action.type)
        assertEquals(2, res.followUpActions.size)
        assertEquals(JarvisActionType.SET_VOLUME, res.followUpActions[0].type)
        assertEquals("80", res.followUpActions[0].value)
        assertEquals(JarvisActionType.OPEN_APP, res.followUpActions[1].type)
    }

    @Test
    fun bilingualAndParaphrasedIntentsClassifyOffline() {
        val screenshot = LocalNeuralCoreEngine.infer("Jarvis snap this screen", telemetry, "", installedApps = apps)
        assertEquals(JarvisActionType.TAKE_SCREENSHOT, screenshot.action.type)

        val volUp = LocalNeuralCoreEngine.infer("sound penchu", telemetry, "", installedApps = apps)
        assertEquals(JarvisActionType.VOLUME_UP, volUp.action.type)

        val swipeLeft = LocalNeuralCoreEngine.infer("Jarvis next slide swipe left", telemetry, "", installedApps = apps)
        assertEquals(JarvisActionType.SWIPE_LEFT, swipeLeft.action.type)

        val lock = LocalNeuralCoreEngine.infer("put phone to sleep", telemetry, "", installedApps = apps)
        assertEquals(JarvisActionType.LOCK_SCREEN, lock.action.type)
    }

    @Test
    fun recursiveMathAndExtendedUnitsAndCompoundTimersWorkOffline() {
        val calc = LocalNeuralCoreEngine.infer("what is (15 + 5) * 3 - 8", telemetry, "")
        assertTrue(calc.spokenReply.contains("52"))

        val pct = LocalNeuralCoreEngine.infer("25 percent of 400", telemetry, "")
        assertTrue(pct.spokenReply.contains("100"))

        val timer = LocalNeuralCoreEngine.infer("Jarvis set timer 2 minutes 30 seconds", telemetry, "")
        assertEquals(JarvisActionType.SET_TIMER, timer.action.type)
        assertEquals("150", timer.action.value)

        val appMatch = LocalNeuralCoreEngine.infer("Spotify", telemetry, "", installedApps = apps)
        assertEquals(JarvisActionType.OPEN_APP, appMatch.action.type)
        assertEquals("Spotify", appMatch.action.target)
    }
}
