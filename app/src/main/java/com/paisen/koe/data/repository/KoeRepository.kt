package com.paisen.koe.data.repository

import com.paisen.koe.data.local.db.AppStyleMappingEntity
import com.paisen.koe.data.local.db.DictEntryEntity
import com.paisen.koe.data.local.db.DictationEntity
import com.paisen.koe.data.local.db.KoeDatabase
import com.paisen.koe.data.local.db.SnippetEntity
import com.paisen.koe.data.local.db.StylePresetEntity
import com.paisen.koe.data.local.prefs.KeyVault
import com.paisen.koe.data.local.prefs.SettingsStore
import com.paisen.koe.domain.model.AppStyleMapping
import com.paisen.koe.domain.model.AudioFormat
import com.paisen.koe.domain.model.BubbleVisibilityMode
import com.paisen.koe.domain.model.DictEntry
import com.paisen.koe.domain.model.DictationEntry
import com.paisen.koe.domain.model.HomeStats
import com.paisen.koe.domain.model.LibraryBackupPayload
import com.paisen.koe.domain.model.Snippet
import com.paisen.koe.domain.model.StylePreset
import com.paisen.koe.domain.model.UserSettings
import com.paisen.koe.domain.provider.GroqCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.util.UUID

/** Abstraction over persisted dictations, library entries, user settings, and Groq API key. */
interface KoeRepository {
    val settingsFlow: Flow<UserSettings>
    val apiKeyFlow: Flow<String?>
    val dictationsFlow: Flow<List<DictationEntry>>
    val recentDictationsFlow: Flow<List<DictationEntry>>
    val statsFlow: Flow<HomeStats>
    val dictionaryFlow: Flow<List<DictEntry>>
    val snippetsFlow: Flow<List<Snippet>>
    val stylesFlow: Flow<List<StylePreset>>
    val appMappingsFlow: Flow<List<AppStyleMapping>>

    suspend fun ensureBuiltInStylesSeeded()
    fun getApiKey(): String?
    fun saveApiKey(key: String)
    fun clearApiKey()
    suspend fun saveDictation(entry: DictationEntry): Long
    suspend fun updateDictation(entry: DictationEntry)
    suspend fun deleteDictation(id: Long)
    suspend fun clearHistory()
    suspend fun upsertDictEntry(id: Long = 0L, spoken: String, replacement: String)
    suspend fun deleteDictEntry(id: Long)
    suspend fun upsertSnippet(id: Long = 0L, trigger: String, expansion: String)
    suspend fun deleteSnippet(id: Long)
    suspend fun upsertCustomStyle(id: String? = null, name: String, instructions: String)
    suspend fun deleteCustomStyle(id: String)
    suspend fun upsertAppMapping(packageName: String, appLabel: String, styleId: String)
    suspend fun deleteAppMapping(packageName: String)
    suspend fun setOnboardingCompleted(done: Boolean)
    suspend fun setActiveStyle(styleId: String)
    suspend fun setSttModel(model: String)
    suspend fun setCleanupModel(model: String)
    suspend fun setSelectedLanguages(codes: Set<String>)
    suspend fun setAudioFormat(format: AudioFormat)
    suspend fun setBubbleEnabled(enabled: Boolean)
    suspend fun setBubbleVisibilityMode(mode: BubbleVisibilityMode)
    suspend fun setBubbleShrinkWhenIdle(enabled: Boolean)
    suspend fun setBubbleEdgeSnap(enabled: Boolean)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setBubbleDockPosition(dockLeft: Boolean, yFraction: Float)
    suspend fun currentSettings(): UserSettings
    suspend fun currentDictionary(): List<DictEntry>
    suspend fun currentSnippets(): List<Snippet>
    suspend fun currentStyles(): List<StylePreset>
    suspend fun currentAppMappings(): List<AppStyleMapping>
    suspend fun exportLibraryJson(): String
    suspend fun importLibraryJson(rawJson: String): Result<Int>
}

/** Room + DataStore + EncryptedKeyVault implementation of KoeRepository. */
class DefaultKoeRepository(
    private val db: KoeDatabase,
    private val settingsStore: SettingsStore,
    private val keyVault: KeyVault,
) : KoeRepository {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val settingsFlow: Flow<UserSettings> = settingsStore.settingsFlow
    override val apiKeyFlow: Flow<String?> = keyVault.apiKeyFlow

    override val dictationsFlow: Flow<List<DictationEntry>> =
        db.dictationDao().observeAll().map { list -> list.map { it.toDomain() } }

    override val recentDictationsFlow: Flow<List<DictationEntry>> =
        db.dictationDao().observeRecent(5).map { list -> list.map { it.toDomain() } }

    override val statsFlow: Flow<HomeStats> = dictationsFlow.map { entries ->
        val totalWords = entries.sumOf { it.wordCount }
        val avgLatency = if (entries.isEmpty()) 0L else {
            entries.sumOf { it.sttMs + it.llmMs } / entries.size
        }
        val timeSavedSeconds = (totalWords * 1.05).toLong()
        HomeStats(
            totalWords = totalWords,
            timeSavedSeconds = timeSavedSeconds,
            avgLatencyMs = avgLatency,
            totalDictations = entries.size,
        )
    }

    override val dictionaryFlow: Flow<List<DictEntry>> =
        db.dictEntryDao().observeAll().map { list -> list.map { it.toDomain() } }

    override val snippetsFlow: Flow<List<Snippet>> =
        db.snippetDao().observeAll().map { list -> list.map { it.toDomain() } }

    override val stylesFlow: Flow<List<StylePreset>> =
        db.stylePresetDao().observeAll().map { list ->
            val order = mapOf("clean" to 0, "casual" to 1, "email" to 2, "code" to 3, "raw" to 4)
            val resolved = if (list.isEmpty()) GroqCatalog.builtInStyles else list.map { it.toDomain() }
            resolved.sortedWith(compareBy<StylePreset> { order[it.id] ?: 100 }.thenBy { it.name })
        }

    override val appMappingsFlow: Flow<List<AppStyleMapping>> =
        db.appMappingDao().observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun ensureBuiltInStylesSeeded() {
        val entities = GroqCatalog.builtInStyles.map { StylePresetEntity.fromDomain(it) }
        db.stylePresetDao().insertIgnore(entities)
    }

    override fun getApiKey(): String? = keyVault.getApiKey()
    override fun saveApiKey(key: String) = keyVault.saveApiKey(key)
    override fun clearApiKey() = keyVault.clearApiKey()

    override suspend fun saveDictation(entry: DictationEntry): Long =
        db.dictationDao().insert(DictationEntity.fromDomain(entry))

    override suspend fun updateDictation(entry: DictationEntry) =
        db.dictationDao().update(DictationEntity.fromDomain(entry))

    override suspend fun deleteDictation(id: Long) = db.dictationDao().deleteById(id)
    override suspend fun clearHistory() = db.dictationDao().clearAll()

    override suspend fun upsertDictEntry(id: Long, spoken: String, replacement: String) {
        db.dictEntryDao().upsert(
            DictEntryEntity(
                id = id,
                spoken = spoken.trim(),
                replacement = replacement.trim(),
                createdAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun deleteDictEntry(id: Long) = db.dictEntryDao().deleteById(id)

    override suspend fun upsertSnippet(id: Long, trigger: String, expansion: String) {
        db.snippetDao().upsert(
            SnippetEntity(
                id = id,
                trigger = trigger.trim(),
                expansion = expansion.trim(),
                createdAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun deleteSnippet(id: Long) = db.snippetDao().deleteById(id)

    override suspend fun upsertCustomStyle(id: String?, name: String, instructions: String) {
        val resolvedId = id ?: "custom_${UUID.randomUUID().toString().take(8)}"
        db.stylePresetDao().upsert(
            StylePresetEntity(
                id = resolvedId,
                name = name.trim(),
                instructions = instructions.trim(),
                isBuiltIn = false,
                isEditable = true,
            ),
        )
    }

    override suspend fun deleteCustomStyle(id: String) = db.stylePresetDao().deleteCustomById(id)

    override suspend fun upsertAppMapping(packageName: String, appLabel: String, styleId: String) {
        db.appMappingDao().upsert(
            AppStyleMappingEntity(
                packageName = packageName.trim(),
                appLabel = appLabel.trim(),
                styleId = styleId,
            ),
        )
    }

    override suspend fun deleteAppMapping(packageName: String) =
        db.appMappingDao().deleteByPackage(packageName)

    override suspend fun setOnboardingCompleted(done: Boolean) =
        settingsStore.setOnboardingCompleted(done)

    override suspend fun setActiveStyle(styleId: String) = settingsStore.setActiveStyle(styleId)
    override suspend fun setSttModel(model: String) = settingsStore.setSttModel(model)
    override suspend fun setCleanupModel(model: String) = settingsStore.setCleanupModel(model)
    override suspend fun setSelectedLanguages(codes: Set<String>) =
        settingsStore.setSelectedLanguages(codes)
    override suspend fun setAudioFormat(format: AudioFormat) = settingsStore.setAudioFormat(format)
    override suspend fun setBubbleEnabled(enabled: Boolean) =
        settingsStore.setBubbleEnabled(enabled)

    override suspend fun setBubbleVisibilityMode(mode: BubbleVisibilityMode) =
        settingsStore.setBubbleVisibilityMode(mode)

    override suspend fun setBubbleShrinkWhenIdle(enabled: Boolean) =
        settingsStore.setBubbleShrinkWhenIdle(enabled)

    override suspend fun setBubbleEdgeSnap(enabled: Boolean) =
        settingsStore.setBubbleEdgeSnap(enabled)

    override suspend fun setHapticsEnabled(enabled: Boolean) =
        settingsStore.setHapticsEnabled(enabled)

    override suspend fun setBubbleDockPosition(dockLeft: Boolean, yFraction: Float) =
        settingsStore.setBubbleDockPosition(dockLeft, yFraction)

    override suspend fun currentSettings(): UserSettings = settingsFlow.first()
    override suspend fun currentDictionary(): List<DictEntry> =
        db.dictEntryDao().getAll().map { it.toDomain() }

    override suspend fun currentSnippets(): List<Snippet> =
        db.snippetDao().getAll().map { it.toDomain() }

    override suspend fun currentStyles(): List<StylePreset> {
        ensureBuiltInStylesSeeded()
        return db.stylePresetDao().getAll().map { it.toDomain() }
    }

    override suspend fun currentAppMappings(): List<AppStyleMapping> =
        db.appMappingDao().getAll().map { it.toDomain() }

    override suspend fun exportLibraryJson(): String {
        val payload = LibraryBackupPayload(
            exportedAtEpochMs = System.currentTimeMillis(),
            dictionary = currentDictionary(),
            snippets = currentSnippets(),
            customStyles = currentStyles().filter { !it.isBuiltIn },
            appMappings = currentAppMappings(),
        )
        return json.encodeToString(LibraryBackupPayload.serializer(), payload)
    }

    override suspend fun importLibraryJson(rawJson: String): Result<Int> {
        return runCatching {
            val payload = json.decodeFromString(LibraryBackupPayload.serializer(), rawJson)
            var count = 0
            payload.dictionary.forEach {
                if (it.spoken.isNotBlank() && it.replacement.isNotBlank()) {
                    upsertDictEntry(spoken = it.spoken, replacement = it.replacement)
                    count++
                }
            }
            payload.snippets.forEach {
                if (it.trigger.isNotBlank() && it.expansion.isNotBlank()) {
                    upsertSnippet(trigger = it.trigger, expansion = it.expansion)
                    count++
                }
            }
            payload.customStyles.forEach {
                if (!it.isBuiltIn && it.name.isNotBlank()) {
                    upsertCustomStyle(id = it.id, name = it.name, instructions = it.instructions)
                    count++
                }
            }
            payload.appMappings.forEach {
                if (it.packageName.isNotBlank()) {
                    upsertAppMapping(it.packageName, it.appLabel, it.styleId)
                    count++
                }
            }
            count
        }
    }
}
