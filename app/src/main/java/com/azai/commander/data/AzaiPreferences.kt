package com.azai.commander.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.azai.commander.security.AzaiCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "azai_settings")

data class AzaiConfig(
    val geminiApiKey: String = "",
    val githubToken: String = "",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "",
    val youtubeApiKey: String = "",
    val modelName: String = "gemini-live-1",
    val voiceName: String = "Fenrir",
    val userName: String = "Raj",
    val visualStyle: String = "NAGI", // "NAGI" | "ORB"
    val wakeWordEnabled: Boolean = true,
    val floatingOverlayEnabled: Boolean = true,
    val safetyGateEnabled: Boolean = false,
    val focusGuardEnabled: Boolean = true,
    val googleSearchEnabled: Boolean = false,
    val focusGuardLimitMinutes: Int = 15,
    val callMode: String = "NORMAL",
    val busyReplySms: String = "Abhi thoda busy hoon bhai, thodi der mein call karta hoon. - AZAI",
    val customBootAudioUri: String = "",
    val customShutdownAudioUri: String = "",
    // v14.0 Luxury Commander: Custom API Base, Smart Home, Control Tools, Battery Saver
    val customApiBaseUrl: String = "",
    val smartHomeBaseUrl: String = "",
    val smartHomeToken: String = "",
    val callAnnounceEnabled: Boolean = true,
    val aiCallSecretaryEnabled: Boolean = false,
    val antiTheftGuardEnabled: Boolean = false,
    val batterySaverMode: Boolean = true,
    // v14.1 Owner Voice Lock
    val ownerVoiceLockEnabled: Boolean = false,
    val ownerVoiceStrictMode: Boolean = false,
    val ownerVoiceProfile: String = "",
    // v15.0 Ultimate Commander: Onboarding, Multi-Provider, Deep Reasoning, PTT & Visual Memory
    val assistantName: String = "AZAI",
    val onboardingCompleted: Boolean = false,
    val aiProvider: String = "GEMINI",
    val openRouterApiKey: String = "",
    val openRouterModel: String = "google/gemini-2.5-pro",
    val thinkDeeperEnabled: Boolean = false,
    val pushToTalkEnabled: Boolean = false,
    val visualMemoriesJson: String = "[]"
)

class AzaiPreferences(private val context: Context) {

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GITHUB_TOKEN = stringPreferencesKey("github_token")
        val EL_API_KEY = stringPreferencesKey("elevenlabs_api_key")
        val EL_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
        val YT_API_KEY = stringPreferencesKey("youtube_api_key")
        val MODEL_NAME = stringPreferencesKey("model_name")
        val VOICE_NAME = stringPreferencesKey("voice_name")
        val USER_NAME = stringPreferencesKey("user_name")
        val VISUAL_STYLE = stringPreferencesKey("visual_style")
        val WAKE_WORD = booleanPreferencesKey("wake_word_enabled")
        val FLOATING_OVERLAY = booleanPreferencesKey("floating_overlay_enabled")
        val SAFETY_GATE = booleanPreferencesKey("safety_gate_enabled")
        val FOCUS_GUARD = booleanPreferencesKey("focus_guard_enabled")
        val GOOGLE_SEARCH = booleanPreferencesKey("google_search_enabled")
        val FOCUS_LIMIT = intPreferencesKey("focus_guard_limit")
        val CALL_MODE = stringPreferencesKey("call_mode")
        val BUSY_SMS = stringPreferencesKey("busy_reply_sms")
        val CUSTOM_BOOT_AUDIO = stringPreferencesKey("custom_boot_audio_uri")
        val CUSTOM_SHUTDOWN_AUDIO = stringPreferencesKey("custom_shutdown_audio_uri")
        val CUSTOM_API_BASE_URL = stringPreferencesKey("custom_api_base_url")
        val SMART_HOME_BASE_URL = stringPreferencesKey("smart_home_base_url")
        val SMART_HOME_TOKEN = stringPreferencesKey("smart_home_token")
        val CALL_ANNOUNCE = booleanPreferencesKey("call_announce_enabled")
        val AI_CALL_SECRETARY = booleanPreferencesKey("ai_call_secretary_enabled")
        val ANTI_THEFT_GUARD = booleanPreferencesKey("anti_theft_guard_enabled")
        val BATTERY_SAVER_MODE = booleanPreferencesKey("battery_saver_mode")
        val OWNER_VOICE_LOCK = booleanPreferencesKey("owner_voice_lock_enabled")
        val OWNER_VOICE_STRICT = booleanPreferencesKey("owner_voice_strict_mode")
        val OWNER_VOICE_PROFILE = stringPreferencesKey("owner_voice_profile")
        val ASSISTANT_NAME = stringPreferencesKey("assistant_name")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val OPENROUTER_API_KEY = stringPreferencesKey("openrouter_api_key")
        val OPENROUTER_MODEL = stringPreferencesKey("openrouter_model")
        val THINK_DEEPER = booleanPreferencesKey("think_deeper_enabled")
        val PUSH_TO_TALK = booleanPreferencesKey("push_to_talk_enabled")
        val VISUAL_MEMORIES_JSON = stringPreferencesKey("visual_memories_json")

        // v13.1 Atomic Encryption Migration Metadata
        val CRYPTO_MIGRATION_STATUS = stringPreferencesKey("crypto_migration_status")
        val CRYPTO_MIGRATION_TS = longPreferencesKey("crypto_migration_ts")
    }

    // Secrets are transparently decrypted via Android Keystore AES-256-GCM (AzaiCrypto)
    val configFlow: Flow<AzaiConfig> = context.dataStore.data.map { p ->
        AzaiConfig(
            geminiApiKey = AzaiCrypto.decrypt(p[Keys.GEMINI_API_KEY] ?: ""),
            githubToken = AzaiCrypto.decrypt(p[Keys.GITHUB_TOKEN] ?: ""),
            elevenLabsApiKey = AzaiCrypto.decrypt(p[Keys.EL_API_KEY] ?: ""),
            elevenLabsVoiceId = p[Keys.EL_VOICE_ID] ?: "",
            youtubeApiKey = AzaiCrypto.decrypt(p[Keys.YT_API_KEY] ?: ""),
            modelName = p[Keys.MODEL_NAME] ?: "gemini-live-1",
            voiceName = p[Keys.VOICE_NAME] ?: "Fenrir",
            userName = p[Keys.USER_NAME] ?: "Raj",
            visualStyle = p[Keys.VISUAL_STYLE] ?: "NAGI",
            wakeWordEnabled = p[Keys.WAKE_WORD] ?: true,
            floatingOverlayEnabled = p[Keys.FLOATING_OVERLAY] ?: true,
            safetyGateEnabled = p[Keys.SAFETY_GATE] ?: false,
            focusGuardEnabled = p[Keys.FOCUS_GUARD] ?: true,
            googleSearchEnabled = p[Keys.GOOGLE_SEARCH] ?: false,
            focusGuardLimitMinutes = p[Keys.FOCUS_LIMIT] ?: 15,
            callMode = p[Keys.CALL_MODE] ?: "NORMAL",
            busyReplySms = p[Keys.BUSY_SMS] ?: "Abhi thoda busy hoon bhai, thodi der mein call karta hoon. - AZAI",
            customBootAudioUri = p[Keys.CUSTOM_BOOT_AUDIO] ?: "",
            customShutdownAudioUri = p[Keys.CUSTOM_SHUTDOWN_AUDIO] ?: "",
            customApiBaseUrl = p[Keys.CUSTOM_API_BASE_URL] ?: "",
            smartHomeBaseUrl = p[Keys.SMART_HOME_BASE_URL] ?: "",
            smartHomeToken = AzaiCrypto.decrypt(p[Keys.SMART_HOME_TOKEN] ?: ""),
            callAnnounceEnabled = p[Keys.CALL_ANNOUNCE] ?: true,
            aiCallSecretaryEnabled = p[Keys.AI_CALL_SECRETARY] ?: false,
            antiTheftGuardEnabled = p[Keys.ANTI_THEFT_GUARD] ?: false,
            batterySaverMode = p[Keys.BATTERY_SAVER_MODE] ?: true,
            ownerVoiceLockEnabled = p[Keys.OWNER_VOICE_LOCK] ?: false,
            ownerVoiceStrictMode = p[Keys.OWNER_VOICE_STRICT] ?: false,
            ownerVoiceProfile = p[Keys.OWNER_VOICE_PROFILE] ?: "",
            assistantName = p[Keys.ASSISTANT_NAME] ?: "AZAI",
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
            aiProvider = p[Keys.AI_PROVIDER] ?: "GEMINI",
            openRouterApiKey = AzaiCrypto.decrypt(p[Keys.OPENROUTER_API_KEY] ?: ""),
            openRouterModel = p[Keys.OPENROUTER_MODEL] ?: "google/gemini-2.5-pro",
            thinkDeeperEnabled = p[Keys.THINK_DEEPER] ?: false,
            pushToTalkEnabled = p[Keys.PUSH_TO_TALK] ?: false,
            visualMemoriesJson = p[Keys.VISUAL_MEMORIES_JSON] ?: "[]"
        )
    }

    suspend fun getConfig(): AzaiConfig = configFlow.first()

    suspend fun getMigrationStatus(): String {
        val prefs = context.dataStore.data.first()
        return prefs[Keys.CRYPTO_MIGRATION_STATUS] ?: "UNKNOWN"
    }

    /**
     * Atomically migrates any legacy plaintext secrets to AndroidKeyStore AES-256-GCM.
     * Never overwrites a secret if encryption fails; records explicit status for diagnostics.
     */
    suspend fun migrateSecretsAtomically(): String {
        var status = "ALREADY_ENCRYPTED"
        var migratedCount = 0
        var failedCount = 0

        val secretKeys: List<Preferences.Key<String>> = listOf(
            Keys.GEMINI_API_KEY,
            Keys.GITHUB_TOKEN,
            Keys.EL_API_KEY,
            Keys.YT_API_KEY
        )

        context.dataStore.edit { p ->
            val pendingUpdates = mutableMapOf<Preferences.Key<String>, String>()
            for (key in secretKeys) {
                val raw = p[key] ?: continue
                if (raw.isBlank() || AzaiCrypto.isDeviceEncrypted(raw)) continue

                val res = AzaiCrypto.encryptStrict(raw)
                val encrypted = res.getOrNull()
                if (encrypted != null && AzaiCrypto.isDeviceEncrypted(encrypted)) {
                    pendingUpdates[key] = encrypted
                    migratedCount++
                } else {
                    failedCount++
                }
            }

            if (failedCount == 0 && pendingUpdates.isNotEmpty()) {
                pendingUpdates.forEach { (k, v) -> p[k] = v }
                status = "MIGRATED ($migratedCount keys)"
            } else if (failedCount > 0) {
                // Keep original values untouched so nothing is lost on partial failure
                status = "FAILED ($failedCount errors, rollback preserved)"
            } else {
                status = "ALREADY_ENCRYPTED"
            }
            p[Keys.CRYPTO_MIGRATION_STATUS] = status
            p[Keys.CRYPTO_MIGRATION_TS] = System.currentTimeMillis()
        }
        return status
    }

    suspend fun update(block: (AzaiConfig) -> AzaiConfig) {
        val current = getConfig()
        val next = block(current)
        context.dataStore.edit { p ->
            p[Keys.GEMINI_API_KEY] = AzaiCrypto.encrypt(next.geminiApiKey.trim())
            p[Keys.GITHUB_TOKEN] = AzaiCrypto.encrypt(next.githubToken.trim())
            p[Keys.EL_API_KEY] = AzaiCrypto.encrypt(next.elevenLabsApiKey.trim())
            p[Keys.EL_VOICE_ID] = next.elevenLabsVoiceId.trim()
            p[Keys.YT_API_KEY] = AzaiCrypto.encrypt(next.youtubeApiKey.trim())
            p[Keys.MODEL_NAME] = next.modelName
            p[Keys.VOICE_NAME] = next.voiceName
            p[Keys.USER_NAME] = next.userName.ifBlank { "Raj" }
            p[Keys.VISUAL_STYLE] = next.visualStyle
            p[Keys.WAKE_WORD] = next.wakeWordEnabled
            p[Keys.FLOATING_OVERLAY] = next.floatingOverlayEnabled
            p[Keys.SAFETY_GATE] = next.safetyGateEnabled
            p[Keys.FOCUS_GUARD] = next.focusGuardEnabled
            p[Keys.GOOGLE_SEARCH] = next.googleSearchEnabled
            p[Keys.FOCUS_LIMIT] = next.focusGuardLimitMinutes.coerceIn(5, 120)
            p[Keys.CALL_MODE] = next.callMode
            p[Keys.BUSY_SMS] = next.busyReplySms
            p[Keys.CUSTOM_BOOT_AUDIO] = next.customBootAudioUri
            p[Keys.CUSTOM_SHUTDOWN_AUDIO] = next.customShutdownAudioUri
            p[Keys.CUSTOM_API_BASE_URL] = next.customApiBaseUrl.trim().trimEnd('/')
            p[Keys.SMART_HOME_BASE_URL] = next.smartHomeBaseUrl.trim().trimEnd('/')
            p[Keys.SMART_HOME_TOKEN] = AzaiCrypto.encrypt(next.smartHomeToken.trim())
            p[Keys.CALL_ANNOUNCE] = next.callAnnounceEnabled
            p[Keys.AI_CALL_SECRETARY] = next.aiCallSecretaryEnabled
            p[Keys.ANTI_THEFT_GUARD] = next.antiTheftGuardEnabled
            p[Keys.BATTERY_SAVER_MODE] = next.batterySaverMode
            p[Keys.OWNER_VOICE_LOCK] = next.ownerVoiceLockEnabled
            p[Keys.OWNER_VOICE_STRICT] = next.ownerVoiceStrictMode
            p[Keys.OWNER_VOICE_PROFILE] = next.ownerVoiceProfile
            p[Keys.ASSISTANT_NAME] = next.assistantName.ifBlank { "AZAI" }
            p[Keys.ONBOARDING_COMPLETED] = next.onboardingCompleted
            p[Keys.AI_PROVIDER] = next.aiProvider.ifBlank { "GEMINI" }
            p[Keys.OPENROUTER_API_KEY] = AzaiCrypto.encrypt(next.openRouterApiKey.trim())
            p[Keys.OPENROUTER_MODEL] = next.openRouterModel.ifBlank { "google/gemini-2.5-pro" }
            p[Keys.THINK_DEEPER] = next.thinkDeeperEnabled
            p[Keys.PUSH_TO_TALK] = next.pushToTalkEnabled
            p[Keys.VISUAL_MEMORIES_JSON] = next.visualMemoriesJson.ifBlank { "[]" }
        }
    }
}
