package com.example.device

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import com.example.ai.JarvisAction
import com.example.ai.JarvisActionType
import com.example.system.JarvisAccessibilityService
import com.example.system.JarvisDeviceAdminReceiver

private const val TAG = "DeviceActionExecutor"

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
)

data class ActionResult(
    val success: Boolean,
    val badge: String,
    val detail: String,
)

class DeviceActionExecutor(private val context: Context) {

    private val cameraManager: CameraManager? =
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var cachedTorchCameraId: String? = null
    private var torchEnabledState: Boolean = false

    val isTorchOn: Boolean get() = torchEnabledState

    private fun resolveTorchCameraId(): String? {
        cachedTorchCameraId?.let { return it }
        val mgr = cameraManager ?: return null
        return try {
            val id = mgr.cameraIdList.firstOrNull { camId ->
                val chars = mgr.getCameraCharacteristics(camId)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            }
            cachedTorchCameraId = id
            id
        } catch (e: Exception) {
            Log.e(TAG, "Unable to query camera flash ID", e)
            null
        }
    }

    fun setFlashlight(enabled: Boolean): Boolean {
        val mgr = cameraManager ?: return false
        val camId = resolveTorchCameraId() ?: return false
        return try {
            mgr.setTorchMode(camId, enabled)
            torchEnabledState = enabled
            true
        } catch (e: Exception) {
            Log.e(TAG, "Flashlight toggle failed", e)
            false
        }
    }

    fun toggleFlashlight(): Boolean = setFlashlight(!torchEnabledState)

    fun setStreamVolumePercent(streamType: Int, percent: Int): Int {
        val mgr = audioManager ?: return 0
        val clamped = percent.coerceIn(0, 100)
        val max = mgr.getStreamMaxVolume(streamType).coerceAtLeast(1)
        val targetVol = ((clamped / 100f) * max).toInt().coerceIn(0, max)
        return try {
            mgr.setStreamVolume(streamType, targetVol, 0)
            ((targetVol.toFloat() / max) * 100f).toInt()
        } catch (e: Exception) {
            Log.e(TAG, "Unable to adjust stream volume", e)
            getStreamVolumePercent(streamType)
        }
    }

    fun getStreamVolumePercent(streamType: Int): Int {
        val mgr = audioManager ?: return 0
        val max = mgr.getStreamMaxVolume(streamType).coerceAtLeast(1)
        val current = mgr.getStreamVolume(streamType)
        return ((current.toFloat() / max) * 100f).toInt()
    }

    fun dispatchMediaKey(keyCode: Int): Boolean {
        val mgr = audioManager ?: return false
        return try {
            mgr.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            mgr.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            true
        } catch (e: Exception) {
            Log.e(TAG, "Media key dispatch failed", e)
            false
        }
    }

    fun queryInstalledApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        return try {
            val resolved = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
            resolved
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                    if (label.isBlank()) null else InstalledAppInfo(label = label, packageName = pkg)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to query installed apps", e)
            emptyList()
        }
    }

    fun launchAppByPackage(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return startSafe(intent)
    }

    fun launchAppByName(name: String): InstalledAppInfo? {
        val raw = name.trim().lowercase()
        if (raw.isBlank()) return null
        val aliasMap = mapOf(
            "yt" to "youtube",
            "insta" to "instagram",
            "ig" to "instagram",
            "wa" to "whatsapp",
            "fb" to "facebook",
            "gpay" to "google pay",
            "calci" to "calculator",
            "calc" to "calculator",
            "cam" to "camera",
            "gal" to "gallery",
            "msg" to "messages",
        )
        val query = aliasMap[raw] ?: raw
        val apps = queryInstalledApps()
        val match = apps.firstOrNull { it.label.lowercase() == query }
            ?: apps.firstOrNull { it.label.lowercase().startsWith(query) }
            ?: apps.firstOrNull { it.label.lowercase().contains(query) }
            ?: apps.firstOrNull { it.packageName.lowercase().contains(query) }
            ?: return null
        return if (launchAppByPackage(match.packageName)) match else null
    }

    fun openSettingsPanel(panel: String): Boolean {
        val action = when (panel.lowercase()) {
            "wifi", "wi-fi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth", "bt" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "brightness", "screen" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound", "volume", "audio" -> Settings.ACTION_SOUND_SETTINGS
            "battery", "power" -> Intent.ACTION_POWER_USAGE_SUMMARY
            "overlay" -> Settings.ACTION_MANAGE_OVERLAY_PERMISSION
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (action == Settings.ACTION_MANAGE_OVERLAY_PERMISSION) {
                data = Uri.parse("package:${context.packageName}")
            }
        }
        return startSafe(intent) || startSafe(
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openCamera(): Boolean {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    fun setAlarm(hour: Int, minute: Int, label: String): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "J.A.R.V.I.S. Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    fun setTimer(seconds: Int, label: String): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "J.A.R.V.I.S. Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    fun dialNumber(rawNumber: String): Boolean {
        val digits = rawNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (digits.isBlank()) return false
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    fun sendSms(rawNumber: String, message: String): Boolean {
        val digits = rawNumber.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    fun openUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return false
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    fun searchYouTube(query: String): Boolean {
        val encoded = Uri.encode(query.trim())
        val webUri = Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        val ytIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
            setPackage("com.google.android.youtube")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafe(ytIntent)) return true
        val fallback = Intent(Intent.ACTION_VIEW, webUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(fallback)
    }

    fun sendWhatsAppMessage(rawNumber: String, message: String): Boolean {
        val digits = rawNumber.filter { it.isDigit() }
        if (digits.isNotBlank()) {
            val encodedText = Uri.encode(message)
            val waUri = Uri.parse("https://api.whatsapp.com/send?phone=$digits&text=$encodedText")
            val waIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafe(waIntent)) {
                if (message.isNotBlank()) {
                    JarvisAccessibilityService.instance?.scheduleWhatsAppSendIfReady()
                }
                return true
            }
            val fallbackWeb = Intent(Intent.ACTION_VIEW, waUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafe(fallbackWeb)) return true
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(shareIntent) || launchAppByName("whatsapp") != null
    }

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun openAccessibilitySettings(): Boolean {
        return startSafe(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun isNetworkOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun openMaps(destination: String): Boolean {
        val encoded = Uri.encode(destination.trim())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent) || openUrl("https://maps.google.com/?q=$encoded")
    }

    fun executeAction(
        action: JarvisAction,
        onCodeBlackRequested: () -> Unit,
        onRadarRefreshRequested: () -> Unit,
        onOpenSetupRequested: () -> Unit = {},
        onOpenVaultRequested: () -> Unit = {},
    ): ActionResult? {
        val a11y = JarvisAccessibilityService.instance
        return when (action.type) {
            JarvisActionType.NONE -> null
            JarvisActionType.FLASHLIGHT_ON -> {
                val ok = setFlashlight(true)
                ActionResult(ok, if (ok) "TORCH: ON" else "TORCH UNAVAILABLE", "Flashlight enabled")
            }
            JarvisActionType.FLASHLIGHT_OFF -> {
                val ok = setFlashlight(false)
                ActionResult(ok, if (ok) "TORCH: OFF" else "TORCH UNAVAILABLE", "Flashlight disabled")
            }
            JarvisActionType.SET_VOLUME -> {
                val pct = action.value.filter { it.isDigit() }.toIntOrNull() ?: 75
                val actual = setStreamVolumePercent(AudioManager.STREAM_MUSIC, pct)
                ActionResult(true, "MEDIA VOL: $actual%", "Volume adjusted")
            }
            JarvisActionType.MUTE_AUDIO -> {
                setStreamVolumePercent(AudioManager.STREAM_MUSIC, 0)
                ActionResult(true, "AUDIO: MUTED", "Media stream silenced")
            }
            JarvisActionType.OPEN_APP -> {
                val target = action.target.ifBlank { action.value }
                val launched = launchAppByName(target)
                if (launched != null) {
                    ActionResult(true, "LAUNCHED: ${launched.label.uppercase()}", launched.packageName)
                } else {
                    ActionResult(false, "APP NOT FOUND", "Could not locate \"$target\"")
                }
            }
            JarvisActionType.SET_ALARM -> {
                val hr = if (action.hour in 0..23) action.hour else 7
                val min = if (action.minute in 0..59) action.minute else 0
                val ok = setAlarm(hr, min, action.target)
                ActionResult(ok, "ALARM %02d:%02d".format(hr, min), action.target)
            }
            JarvisActionType.SET_TIMER -> {
                val seconds = action.value.filter { it.isDigit() }.toIntOrNull() ?: 60
                val ok = setTimer(seconds, action.target)
                ActionResult(ok, "TIMER: ${seconds}s", action.target)
            }
            JarvisActionType.DIAL_NUMBER -> {
                val ok = dialNumber(action.target)
                ActionResult(ok, if (ok) "DIALER READY" else "INVALID NUMBER", action.target)
            }
            JarvisActionType.SEND_SMS -> {
                val ok = sendSms(action.target, action.value)
                ActionResult(ok, if (ok) "SMS COMPOSER" else "SMS FAILED", action.target)
            }
            JarvisActionType.SEND_WHATSAPP -> {
                val ok = sendWhatsAppMessage(action.target, action.value)
                ActionResult(ok, if (ok) "WHATSAPP READY" else "WHATSAPP MISSING", action.target.ifBlank { "Select contact" })
            }
            JarvisActionType.OPEN_URL -> {
                val ok = openUrl(action.target)
                ActionResult(ok, if (ok) "WEB UPLINK" else "URL FAILED", action.target)
            }
            JarvisActionType.SEARCH_YOUTUBE -> {
                val ok = searchYouTube(action.target)
                ActionResult(ok, if (ok) "YOUTUBE LINK" else "YOUTUBE FAILED", action.target)
            }
            JarvisActionType.OPEN_MAPS -> {
                val ok = openMaps(action.target)
                ActionResult(ok, if (ok) "MAPS VECTOR" else "MAPS FAILED", action.target)
            }
            JarvisActionType.OPEN_CAMERA -> {
                val ok = openCamera()
                ActionResult(ok, if (ok) "OPTICS ONLINE" else "CAMERA FAILED", "Camera launched")
            }
            JarvisActionType.OPEN_SETTINGS -> {
                val ok = openSettingsPanel(action.target)
                ActionResult(ok, "SETTINGS: ${action.target.uppercase().ifBlank { "SYSTEM" }}", "Panel opened")
            }
            JarvisActionType.ACTIVATE_CODE_BLACK -> {
                onCodeBlackRequested()
                ActionResult(true, "CODE BLACK ENGAGED", "Security lockout active")
            }
            JarvisActionType.DIAGNOSTICS -> {
                ActionResult(true, "DIAGNOSTICS OK", "Live telemetry queried")
            }
            JarvisActionType.REFRESH_RADAR -> {
                onRadarRefreshRequested()
                ActionResult(true, "RADAR SWEEP", "Refreshing OpenSky sector")
            }
            JarvisActionType.GLOBAL_HOME -> {
                val ok = a11y?.performHome() ?: false
                ActionResult(ok, if (ok) "HOME" else "ENABLE ACCESSIBILITY", "System Home")
            }
            JarvisActionType.GLOBAL_BACK -> {
                val ok = a11y?.performBack() ?: false
                ActionResult(ok, if (ok) "BACK" else "ENABLE ACCESSIBILITY", "System Back")
            }
            JarvisActionType.GLOBAL_RECENTS -> {
                val ok = a11y?.performRecents() ?: false
                ActionResult(ok, if (ok) "RECENTS" else "ENABLE ACCESSIBILITY", "App Switcher")
            }
            JarvisActionType.GLOBAL_NOTIFICATIONS -> {
                val ok = a11y?.performNotifications() ?: false
                ActionResult(ok, if (ok) "NOTIFICATIONS" else "ENABLE ACCESSIBILITY", "Notification Shade")
            }
            JarvisActionType.LOCK_SCREEN -> {
                val ok = JarvisDeviceAdminReceiver.lockDeviceNow(context) || (a11y?.performLockScreen() == true)
                ActionResult(ok, if (ok) "SCREEN LOCKED" else "ENABLE ADMIN/A11Y", "Device security lock")
            }
            JarvisActionType.SCROLL_DOWN -> {
                val ok = a11y?.scrollVertical(forward = true) ?: false
                ActionResult(ok, if (ok) "SCROLL DOWN" else "ENABLE ACCESSIBILITY", "Gesture scroll")
            }
            JarvisActionType.SCROLL_UP -> {
                val ok = a11y?.scrollVertical(forward = false) ?: false
                ActionResult(ok, if (ok) "SCROLL UP" else "ENABLE ACCESSIBILITY", "Gesture scroll")
            }
            JarvisActionType.READ_SCREEN -> {
                val summary = a11y?.readVisibleScreenSummary()
                ActionResult(summary != null, if (summary != null) "SCREEN READ" else "ENABLE ACCESSIBILITY", summary ?: "Enable Accessibility")
            }
            JarvisActionType.CLICK_ON_SCREEN -> {
                val ok = a11y?.clickVisibleText(action.target) ?: false
                ActionResult(ok, if (ok) "TAPPED: ${action.target.uppercase()}" else "TARGET NOT FOUND", action.target)
            }
            JarvisActionType.MEDIA_PLAY_PAUSE -> {
                val ok = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                ActionResult(ok, "MEDIA PLAY/PAUSE", "Playback toggled")
            }
            JarvisActionType.MEDIA_NEXT -> {
                val ok = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                ActionResult(ok, "NEXT TRACK", "Skipped forward")
            }
            JarvisActionType.MEDIA_PREVIOUS -> {
                val ok = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                ActionResult(ok, "PREVIOUS TRACK", "Skipped back")
            }
            JarvisActionType.OPEN_SETUP_WIZARD -> {
                onOpenSetupRequested()
                ActionResult(true, "SYSTEM SETUP", "Opening activation wizard")
            }
            JarvisActionType.OPEN_VAULT_LOGS -> {
                onOpenVaultRequested()
                ActionResult(true, "SYSTEM VAULT", "Opening diagnostics & logs")
            }
            JarvisActionType.VOLUME_UP -> {
                val cur = getStreamVolumePercent(AudioManager.STREAM_MUSIC)
                val next = setStreamVolumePercent(AudioManager.STREAM_MUSIC, (cur + 15).coerceAtMost(100))
                ActionResult(true, "VOLUME UP: $next%", "Increased media volume")
            }
            JarvisActionType.VOLUME_DOWN -> {
                val cur = getStreamVolumePercent(AudioManager.STREAM_MUSIC)
                val next = setStreamVolumePercent(AudioManager.STREAM_MUSIC, (cur - 15).coerceAtLeast(0))
                ActionResult(true, "VOLUME DOWN: $next%", "Decreased media volume")
            }
            JarvisActionType.SWIPE_LEFT -> {
                val ok = a11y?.scrollHorizontal(swipeLeft = true) ?: false
                ActionResult(ok, if (ok) "SWIPE LEFT" else "ENABLE ACCESSIBILITY", "Horizontal gesture left")
            }
            JarvisActionType.SWIPE_RIGHT -> {
                val ok = a11y?.scrollHorizontal(swipeLeft = false) ?: false
                ActionResult(ok, if (ok) "SWIPE RIGHT" else "ENABLE ACCESSIBILITY", "Horizontal gesture right")
            }
            JarvisActionType.GLOBAL_QUICK_SETTINGS -> {
                val ok = a11y?.performQuickSettings() ?: false
                ActionResult(ok, if (ok) "QUICK SETTINGS" else "ENABLE ACCESSIBILITY", "Opened quick settings panel")
            }
            JarvisActionType.TAKE_SCREENSHOT -> {
                val ok = a11y?.performTakeScreenshot() ?: false
                ActionResult(ok, if (ok) "SCREENSHOT SAVED" else "ENABLE ACCESSIBILITY", "System screen capture")
            }
        }
    }

    private fun startSafe(intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Unable to launch intent: ${intent.action}", e)
            false
        }
    }
}
