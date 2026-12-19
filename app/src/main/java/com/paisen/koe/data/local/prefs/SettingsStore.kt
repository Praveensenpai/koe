package com.paisen.koe.data.local.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.paisen.koe.domain.model.AudioFormat
import com.paisen.koe.domain.model.BubbleVisibilityMode
import com.paisen.koe.domain.model.UserSettings
import com.paisen.koe.domain.provider.GroqCatalog
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

private val Context.koeDataStore: DataStore<Preferences> by preferencesDataStore(name = "koe_settings")

/** Secure storage interface for the user's Groq API key. */
interface KeyVault {
    val apiKeyFlow: Flow<String?>
    fun getApiKey(): String?
    fun saveApiKey(key: String)
    fun clearApiKey()
}

/** EncryptedSharedPreferences implementation backed by Android Keystore. */
class EncryptedKeyVault(context: Context) : KeyVault {
    private val prefs: SharedPreferences = createEncryptedPrefs(context)
    private val _apiKeyFlow = MutableStateFlow(prefs.getString(KEY_GROQ_API, null))
    override val apiKeyFlow: Flow<String?> = _apiKeyFlow.asStateFlow()

    override fun getApiKey(): String? = prefs.getString(KEY_GROQ_API, null)

    override fun saveApiKey(key: String) {
        val cleaned = key.trim()
        prefs.edit().putString(KEY_GROQ_API, cleaned).apply()
        _apiKeyFlow.value = cleaned
    }

    override fun clearApiKey() {
        prefs.edit().remove(KEY_GROQ_API).apply()
        _apiKeyFlow.value = null
    }

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            "koe_secure_vault",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private companion object {
        const val KEY_GROQ_API = "groq_api_key"
    }
}

/** DataStore-backed user preferences for models, audio, and floating bubble behavior. */
class SettingsStore(private val context: Context) {
    val settingsFlow: Flow<UserSettings> = context.koeDataStore.data.map { prefs ->
        val savedStt = prefs[KEY_STT_MODEL]
        val savedCleanup = prefs[KEY_CLEANUP_MODEL]
        val savedLangSet = prefs[KEY_SELECTED_LANGUAGES]
        val legacyLang = prefs[KEY_LANGUAGE]
        val resolvedLanguages = when {
            !savedLangSet.isNullOrEmpty() -> savedLangSet.toImmutableSet()
            !legacyLang.isNullOrBlank() -> persistentSetOf(legacyLang)
            else -> persistentSetOf("auto")
        }
        UserSettings(
            onboardingCompleted = prefs[KEY_ONBOARDING_DONE] ?: false,
            activeStyleId = prefs[KEY_ACTIVE_STYLE] ?: "clean",
            sttModel = savedStt?.takeIf { it in GroqCatalog.validSttModelIds }
                ?: GroqCatalog.DEFAULT_STT_MODEL,
            cleanupModel = savedCleanup?.takeIf { it in GroqCatalog.validCleanupModelIds }
                ?: GroqCatalog.DEFAULT_CLEANUP_MODEL,
            selectedLanguages = resolvedLanguages,
            audioFormat = parseEnum(prefs[KEY_AUDIO_FORMAT], AudioFormat.WAV),
            bubbleEnabled = prefs[KEY_BUBBLE_ENABLED] ?: false,
            bubbleVisibilityMode = parseEnum(
                prefs[KEY_BUBBLE_MODE],
                BubbleVisibilityMode.ONLY_WHEN_TYPING,
            ),
            bubbleShrinkWhenIdle = prefs[KEY_SHRINK_IDLE] ?: true,
            bubbleEdgeSnap = prefs[KEY_BUBBLE_EDGE_SNAP] ?: true,
            hapticsEnabled = prefs[KEY_HAPTICS] ?: true,
            bubbleDockLeft = prefs[KEY_DOCK_LEFT] ?: false,
            bubbleDockYFraction = prefs[KEY_DOCK_Y] ?: 0.45f,
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.koeDataStore.edit { it[KEY_ONBOARDING_DONE] = completed }
    }

    suspend fun setActiveStyle(styleId: String) {
        context.koeDataStore.edit { it[KEY_ACTIVE_STYLE] = styleId }
    }

    suspend fun setSttModel(model: String) {
        context.koeDataStore.edit { it[KEY_STT_MODEL] = model }
    }

    suspend fun setCleanupModel(model: String) {
        context.koeDataStore.edit { it[KEY_CLEANUP_MODEL] = model }
    }

    suspend fun setSelectedLanguages(codes: Set<String>) {
        val cleaned = codes.ifEmpty { setOf("auto") }
        context.koeDataStore.edit { it[KEY_SELECTED_LANGUAGES] = cleaned }
    }

    suspend fun setAudioFormat(format: AudioFormat) {
        context.koeDataStore.edit { it[KEY_AUDIO_FORMAT] = format.name }
    }

    suspend fun setBubbleEnabled(enabled: Boolean) {
        context.koeDataStore.edit { it[KEY_BUBBLE_ENABLED] = enabled }
    }

    suspend fun setBubbleVisibilityMode(mode: BubbleVisibilityMode) {
        context.koeDataStore.edit { it[KEY_BUBBLE_MODE] = mode.name }
    }

    suspend fun setBubbleShrinkWhenIdle(enabled: Boolean) {
        context.koeDataStore.edit { it[KEY_SHRINK_IDLE] = enabled }
    }

    suspend fun setBubbleEdgeSnap(enabled: Boolean) {
        context.koeDataStore.edit { it[KEY_BUBBLE_EDGE_SNAP] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.koeDataStore.edit { it[KEY_HAPTICS] = enabled }
    }

    suspend fun setBubbleDockPosition(dockLeft: Boolean, yFraction: Float) {
        context.koeDataStore.edit {
            it[KEY_DOCK_LEFT] = dockLeft
            it[KEY_DOCK_Y] = yFraction.coerceIn(0.1f, 0.85f)
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        return raw?.let { value -> runCatching { enumValueOf<T>(value) }.getOrNull() } ?: fallback
    }

    private companion object {
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
        val KEY_ACTIVE_STYLE = stringPreferencesKey("active_style_id")
        val KEY_STT_MODEL = stringPreferencesKey("stt_model")
        val KEY_CLEANUP_MODEL = stringPreferencesKey("cleanup_model")
        val KEY_LANGUAGE = stringPreferencesKey("language_code")
        val KEY_SELECTED_LANGUAGES = stringSetPreferencesKey("selected_languages")
        val KEY_AUDIO_FORMAT = stringPreferencesKey("audio_format")
        val KEY_BUBBLE_ENABLED = booleanPreferencesKey("bubble_enabled")
        val KEY_BUBBLE_MODE = stringPreferencesKey("bubble_visibility_mode")
        val KEY_SHRINK_IDLE = booleanPreferencesKey("bubble_shrink_when_idle")
        val KEY_BUBBLE_EDGE_SNAP = booleanPreferencesKey("bubble_edge_snap")
        val KEY_HAPTICS = booleanPreferencesKey("haptics_enabled")
        val KEY_DOCK_LEFT = booleanPreferencesKey("bubble_dock_left")
        val KEY_DOCK_Y = floatPreferencesKey("bubble_dock_y")
    }
}
