package com.example.ai

enum class JarvisActionType(val wireValue: String) {
    NONE("none"),
    OPEN_APP("open_app"),
    FLASHLIGHT_ON("flashlight_on"),
    FLASHLIGHT_OFF("flashlight_off"),
    SET_VOLUME("set_volume"),
    MUTE_AUDIO("mute_audio"),
    SET_ALARM("set_alarm"),
    SET_TIMER("set_timer"),
    DIAL_NUMBER("dial_number"),
    SEND_SMS("send_sms"),
    SEND_WHATSAPP("send_whatsapp"),
    OPEN_URL("open_url"),
    SEARCH_YOUTUBE("search_youtube"),
    OPEN_MAPS("open_maps"),
    OPEN_CAMERA("open_camera"),
    OPEN_SETTINGS("open_settings"),
    ACTIVATE_CODE_BLACK("activate_code_black"),
    DIAGNOSTICS("diagnostics"),
    REFRESH_RADAR("refresh_radar"),
    GLOBAL_HOME("global_home"),
    GLOBAL_BACK("global_back"),
    GLOBAL_RECENTS("global_recents"),
    GLOBAL_NOTIFICATIONS("global_notifications"),
    LOCK_SCREEN("lock_screen"),
    SCROLL_DOWN("scroll_down"),
    SCROLL_UP("scroll_up"),
    READ_SCREEN("read_screen"),
    CLICK_ON_SCREEN("click_on_screen"),
    MEDIA_PLAY_PAUSE("media_play_pause"),
    MEDIA_NEXT("media_next"),
    MEDIA_PREVIOUS("media_previous"),
    OPEN_SETUP_WIZARD("open_setup_wizard"),
    OPEN_VAULT_LOGS("open_vault_logs"),
    VOLUME_UP("volume_up"),
    VOLUME_DOWN("volume_down"),
    SWIPE_LEFT("swipe_left"),
    SWIPE_RIGHT("swipe_right"),
    GLOBAL_QUICK_SETTINGS("global_quick_settings"),
    TAKE_SCREENSHOT("take_screenshot");

    companion object {
        fun fromWire(value: String?): JarvisActionType =
            entries.firstOrNull { it.wireValue.equals(value?.trim(), ignoreCase = true) } ?: NONE
    }
}

data class JarvisAction(
    val type: JarvisActionType = JarvisActionType.NONE,
    val target: String = "",
    val value: String = "",
    val hour: Int = -1,
    val minute: Int = -1,
)

data class JarvisAiResponse(
    val spokenReply: String,
    val action: JarvisAction = JarvisAction(),
    val followUpActions: List<JarvisAction> = emptyList(),
    val statusTag: String = "ONLINE",
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Thinking : AiUiState
    data class Streaming(val partialText: String) : AiUiState
    data class Ready(val text: String, val actionBadge: String? = null) : AiUiState
    data class Error(val message: String) : AiUiState
}
