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

    @Test
    fun keypadPointerAndTeluguScriptWorkOffline() {
        val typeRes = LocalNeuralCoreEngine.infer("Jarvis type hello bro and send", telemetry, "")
        assertEquals(JarvisActionType.TYPE_TEXT, typeRes.action.type)
        assertEquals("hello bro", typeRes.action.target)
        assertEquals("submit", typeRes.action.value)

        val itemRes = LocalNeuralCoreEngine.infer("open second video", telemetry, "")
        assertEquals(JarvisActionType.TAP_ITEM_INDEX, itemRes.action.type)
        assertEquals("2", itemRes.action.value)

        val ptrRes = LocalNeuralCoreEngine.infer("touch center", telemetry, "")
        assertEquals(JarvisActionType.TAP_COORDINATES, ptrRes.action.type)
        assertEquals("500,500", ptrRes.action.target)

        val teluguRes = LocalNeuralCoreEngine.infer("జార్విస్ లైట్ వెయ్యి", telemetry, "")
        assertEquals(JarvisActionType.FLASHLIGHT_ON, teluguRes.action.type)
    }

    @Test
    fun personaGreetingRenamingAndPolyglotCodeWork() {
        val greet = LocalNeuralCoreEngine.infer(
            rawPrompt = "Jarvis",
            telemetry = telemetry,
            routineSuggestion = "",
            userDisplayName = "Tony Stark",
            assistantName = "JARVIS",
            isFirstGreeting = true,
        )
        assertTrue(greet.spokenReply.contains("Hi Tony Stark!"))

        val renameUser = LocalNeuralCoreEngine.infer("Friday change my name to Bharath", telemetry, "")
        assertEquals(JarvisActionType.SET_USER_NAME, renameUser.action.type)
        assertEquals("Bharath", renameUser.action.target)

        val switchPersona = LocalNeuralCoreEngine.infer("switch your name to Friday", telemetry, "")
        assertEquals(JarvisActionType.SET_ASSISTANT_NAME, switchPersona.action.type)
        assertEquals("FRIDAY", switchPersona.action.target)

        val pyCode = LocalNeuralCoreEngine.infer("Friday write python code", telemetry, "")
        assertEquals(JarvisActionType.GENERATE_CODE, pyCode.action.type)
        assertEquals("PYTHON", pyCode.codeLanguage)
        assertTrue(!pyCode.codeSnippet.isNullOrBlank())

        val teluguApp = LocalNeuralCoreEngine.infer("ఫ్రైడే వాట్సాప్ ఓపెన్ చెయ్యి", telemetry, "", installedApps = apps)
        assertEquals(JarvisActionType.OPEN_APP, teluguApp.action.type)
        assertEquals("WhatsApp", teluguApp.action.target)
    }

    @Test
    fun mobileTasksAndTeluguControlsWorkOffline() {
        val callMom = LocalNeuralCoreEngine.infer("Jarvis call Mom", telemetry, "")
        assertEquals(JarvisActionType.DIAL_NUMBER, callMom.action.type)
        assertEquals("Mom", callMom.action.target)

        val teluguCall = LocalNeuralCoreEngine.infer("జార్విస్ అమ్మ కి కాల్ చెయ్యి", telemetry, "")
        assertEquals(JarvisActionType.DIAL_NUMBER, teluguCall.action.type)
        assertTrue(teluguCall.action.target.equals("mom", ignoreCase = true))

        val silent = LocalNeuralCoreEngine.infer("silent pettu", telemetry, "")
        assertEquals(JarvisActionType.RINGER_MODE, silent.action.type)
        assertEquals("silent", silent.action.target)

        val brightness = LocalNeuralCoreEngine.infer("brightness penchu", telemetry, "")
        assertEquals(JarvisActionType.BRIGHTNESS_CONTROL, brightness.action.type)

        val wifi = LocalNeuralCoreEngine.infer("వైఫై ఆన్ చెయ్యి", telemetry, "")
        assertEquals(JarvisActionType.TOGGLE_SYSTEM_SETTING, wifi.action.type)
        assertEquals("wifi", wifi.action.target)

        val reminder = LocalNeuralCoreEngine.infer("remind me to call client at 5", telemetry, "")
        assertEquals(JarvisActionType.ADD_CALENDAR_EVENT, reminder.action.type)
    }
}

