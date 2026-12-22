package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.device.VoiceLanguage
import com.example.device.VoiceProfile
import com.example.ui.theme.SuitAccent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_prefs")

data class JarvisSettings(
    val suitAccent: SuitAccent = SuitAccent.TERMINAL_CYBER_AMOLED,
    val voiceLanguage: VoiceLanguage = VoiceLanguage.EN_IN,
    val voiceProfile: VoiceProfile = VoiceProfile.ARIA_24F,
    val ttsEnabled: Boolean = true,
    val voicePitch: Float = 1.24f,
    val voiceRate: Float = 1.02f,
    val chargingVoiceCues: Boolean = true,
    val wakeWordEnabled: Boolean = true,
    val skyVoiceLoopEnabled: Boolean = false,
    val backgroundVoiceServiceEnabled: Boolean = true,
    val dynamicIslandEnabled: Boolean = true,
    val setupWizardCompleted: Boolean = false,
    val codeBlackPin: String = "1234",
    val motionAlertEnabled: Boolean = true,
    val radarSectorId: String = "hyd",
    val userDisplayName: String = "Tony Stark",
    val assistantName: String = "JARVIS",
)

class JarvisPreferencesRepository(private val context: Context) {

    private object Keys {
        val SUIT_ACCENT = stringPreferencesKey("suit_accent_v4")
        val VOICE_LANG = stringPreferencesKey("voice_lang")
        val VOICE_PROFILE = stringPreferencesKey("voice_profile_v1")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch_v2")
        val VOICE_RATE = floatPreferencesKey("voice_rate_v2")
        val CHARGING_CUES = booleanPreferencesKey("charging_cues")
        val WAKE_WORD = booleanPreferencesKey("wake_word_enabled_v2")
        val SKY_VOICE_LOOP = booleanPreferencesKey("sky_voice_loop_enabled")
        val BG_VOICE_SERVICE = booleanPreferencesKey("bg_voice_service_enabled")
        val DYNAMIC_ISLAND = booleanPreferencesKey("dynamic_island_enabled")
        val SETUP_COMPLETED = booleanPreferencesKey("setup_wizard_done")
        val CODE_BLACK_PIN = stringPreferencesKey("code_black_pin")
        val MOTION_ALERT = booleanPreferencesKey("motion_alert")
        val RADAR_SECTOR = stringPreferencesKey("radar_sector")
        val USER_DISPLAY_NAME = stringPreferencesKey("user_display_name")
        val ASSISTANT_NAME = stringPreferencesKey("assistant_name")
    }

    val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        val accentName = prefs[Keys.SUIT_ACCENT] ?: SuitAccent.TERMINAL_CYBER_AMOLED.name
        val accent = SuitAccent.entries.firstOrNull { it.name == accentName } ?: SuitAccent.TERMINAL_CYBER_AMOLED
        val langTag = prefs[Keys.VOICE_LANG] ?: VoiceLanguage.EN_IN.tag
        val profileName = prefs[Keys.VOICE_PROFILE] ?: VoiceProfile.ARIA_24F.name
        val profile = VoiceProfile.entries.firstOrNull { it.name == profileName } ?: VoiceProfile.ARIA_24F
        JarvisSettings(
            suitAccent = accent,
            voiceLanguage = VoiceLanguage.fromTag(langTag),
            voiceProfile = profile,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            voicePitch = prefs[Keys.VOICE_PITCH] ?: profile.defaultPitch,
            voiceRate = prefs[Keys.VOICE_RATE] ?: profile.defaultRate,
            chargingVoiceCues = prefs[Keys.CHARGING_CUES] ?: true,
            wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: true,
            skyVoiceLoopEnabled = prefs[Keys.SKY_VOICE_LOOP] ?: false,
            backgroundVoiceServiceEnabled = prefs[Keys.BG_VOICE_SERVICE] ?: true,
            dynamicIslandEnabled = prefs[Keys.DYNAMIC_ISLAND] ?: true,
            setupWizardCompleted = prefs[Keys.SETUP_COMPLETED] ?: false,
            codeBlackPin = prefs[Keys.CODE_BLACK_PIN] ?: "1234",
            motionAlertEnabled = prefs[Keys.MOTION_ALERT] ?: true,
            radarSectorId = prefs[Keys.RADAR_SECTOR] ?: "hyd",
            userDisplayName = prefs[Keys.USER_DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "Tony Stark",
            assistantName = prefs[Keys.ASSISTANT_NAME]?.takeIf { it.isNotBlank() } ?: "JARVIS",
        )
    }

    suspend fun setSuitAccent(accent: SuitAccent) {
        context.jarvisDataStore.edit { it[Keys.SUIT_ACCENT] = accent.name }
    }

    suspend fun setVoiceLanguage(language: VoiceLanguage) {
        context.jarvisDataStore.edit { it[Keys.VOICE_LANG] = language.tag }
    }

    suspend fun setVoiceProfile(profile: VoiceProfile) {
        context.jarvisDataStore.edit {
            it[Keys.VOICE_PROFILE] = profile.name
            it[Keys.VOICE_PITCH] = profile.defaultPitch
            it[Keys.VOICE_RATE] = profile.defaultRate
        }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setVoicePitch(pitch: Float) {
        context.jarvisDataStore.edit { it[Keys.VOICE_PITCH] = pitch.coerceIn(0.6f, 1.5f) }
    }

    suspend fun setVoiceRate(rate: Float) {
        context.jarvisDataStore.edit { it[Keys.VOICE_RATE] = rate.coerceIn(0.75f, 1.5f) }
    }

    suspend fun setChargingVoiceCues(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.CHARGING_CUES] = enabled }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.WAKE_WORD] = enabled }
    }

    suspend fun setSkyVoiceLoopEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.SKY_VOICE_LOOP] = enabled }
    }

    suspend fun setBackgroundVoiceServiceEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.BG_VOICE_SERVICE] = enabled }
    }

    suspend fun setDynamicIslandEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.DYNAMIC_ISLAND] = enabled }
    }

    suspend fun setSetupWizardCompleted(completed: Boolean) {
        context.jarvisDataStore.edit { it[Keys.SETUP_COMPLETED] = completed }
    }

    suspend fun setCodeBlackPin(pin: String) {
        val clean = pin.filter { it.isDigit() }.take(4)
        if (clean.length == 4) {
            context.jarvisDataStore.edit { it[Keys.CODE_BLACK_PIN] = clean }
        }
    }

    suspend fun setMotionAlertEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.MOTION_ALERT] = enabled }
    }

    suspend fun setRadarSectorId(sectorId: String) {
        context.jarvisDataStore.edit { it[Keys.RADAR_SECTOR] = sectorId }
    }

    suspend fun setUserDisplayName(name: String) {
        val clean = name.trim().take(32)
        if (clean.isNotBlank()) {
            context.jarvisDataStore.edit { it[Keys.USER_DISPLAY_NAME] = clean }
        }
    }

    suspend fun setAssistantName(name: String) {
        val clean = name.trim().take(20).uppercase()
        if (clean.isNotBlank()) {
            context.jarvisDataStore.edit { it[Keys.ASSISTANT_NAME] = clean }
        }
    }
}
