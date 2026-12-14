package com.example.data.local.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.SoulPersona
import com.example.domain.model.VexaraSettings
import com.example.domain.model.VoiceLanguageMode
import com.example.security.SensitiveDataFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.vexaraDataStore: DataStore<Preferences> by preferencesDataStore(name = "vexara_settings")

class SettingsRepository(
    context: Context,
) {
    private val dataStore = context.applicationContext.vexaraDataStore

    val settings: Flow<VexaraSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val langStr = prefs[KEY_VOICE_LANGUAGE]
            val langMode = runCatching {
                if (langStr != null) VoiceLanguageMode.valueOf(langStr) else VoiceLanguageMode.BANGLA_PRIMARY
            }.getOrDefault(VoiceLanguageMode.BANGLA_PRIMARY)

            val soulStr = prefs[KEY_SOUL_PERSONA]
            val soulPersona = runCatching {
                if (soulStr != null) SoulPersona.valueOf(soulStr) else SoulPersona.STRATEGIST
            }.getOrDefault(SoulPersona.STRATEGIST)

            VexaraSettings(
                selectedModelId = (prefs[KEY_SELECTED_MODEL] ?: DEFAULT_MODEL_ID).let {
                    if (it in RETIRED_MODELS) DEFAULT_MODEL_ID else it
                },
                voiceLanguageMode = langMode,
                speechRate = (prefs[KEY_SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.6f),
                speechPitch = (prefs[KEY_SPEECH_PITCH] ?: 1.0f).coerceIn(0.7f, 1.4f),
                continuousConversation = prefs[KEY_CONTINUOUS_MODE] ?: false,
                autoSpeakReplies = prefs[KEY_AUTO_SPEAK] ?: true,
                ownerPreferredName = prefs[KEY_OWNER_NAME]?.takeIf { it.isNotBlank() } ?: "Numan boss",
                soulPersona = soulPersona,
                responseCreativity = (prefs[KEY_CREATIVITY] ?: 0.65f).coerceIn(0.2f, 1.0f),
                customSoulDirective = prefs[KEY_CUSTOM_SOUL_DIRECTIVE].orEmpty(),
            )
        }

    suspend fun setSelectedModel(modelId: String) {
        dataStore.edit { it[KEY_SELECTED_MODEL] = modelId.trim() }
    }

    suspend fun setVoiceLanguageMode(mode: VoiceLanguageMode) {
        dataStore.edit { it[KEY_VOICE_LANGUAGE] = mode.name }
    }

    suspend fun setSpeechRate(rate: Float) {
        dataStore.edit { it[KEY_SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        dataStore.edit { it[KEY_SPEECH_PITCH] = pitch.coerceIn(0.7f, 1.4f) }
    }

    suspend fun setContinuousConversation(enabled: Boolean) {
        dataStore.edit { it[KEY_CONTINUOUS_MODE] = enabled }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_SPEAK] = enabled }
    }

    suspend fun setOwnerPreferredName(name: String) {
        val clean = name.trim().ifBlank { "Numan boss" }
        dataStore.edit { it[KEY_OWNER_NAME] = clean }
    }

    suspend fun setSoulPersona(persona: SoulPersona) {
        dataStore.edit { it[KEY_SOUL_PERSONA] = persona.name }
    }

    suspend fun setResponseCreativity(value: Float) {
        dataStore.edit { it[KEY_CREATIVITY] = value.coerceIn(0.2f, 1.0f) }
    }

    suspend fun setCustomSoulDirective(directive: String): Result<Unit> {
        val clean = directive.trim()
        if (clean.isNotEmpty() && SensitiveDataFilter.containsSensitiveSecret(clean)) {
            return Result.failure(IllegalArgumentException("Sensitive credentials or API keys cannot be stored in Soul directives."))
        }
        dataStore.edit { it[KEY_CUSTOM_SOUL_DIRECTIVE] = clean.take(400) }
        return Result.success(Unit)
    }

    companion object {
        const val DEFAULT_MODEL_ID = "gemini-3.5-flash-lite"
        private val RETIRED_MODELS = setOf(
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            "gemini-2.5-flash-lite",
        )

        private val KEY_SELECTED_MODEL = stringPreferencesKey("selected_model_id")
        private val KEY_VOICE_LANGUAGE = stringPreferencesKey("voice_language_mode")
        private val KEY_SPEECH_RATE = floatPreferencesKey("speech_rate")
        private val KEY_SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        private val KEY_CONTINUOUS_MODE = booleanPreferencesKey("continuous_conversation")
        private val KEY_AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        private val KEY_OWNER_NAME = stringPreferencesKey("owner_preferred_name")
        private val KEY_SOUL_PERSONA = stringPreferencesKey("soul_persona")
        private val KEY_CREATIVITY = floatPreferencesKey("response_creativity")
        private val KEY_CUSTOM_SOUL_DIRECTIVE = stringPreferencesKey("custom_soul_directive")
    }
}
