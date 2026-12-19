package com.paisen.koe

import com.paisen.koe.data.repository.KoeRepository
import com.paisen.koe.domain.model.AppStyleMapping
import com.paisen.koe.domain.model.AudioFormat
import com.paisen.koe.domain.model.BubbleVisibilityMode
import com.paisen.koe.domain.model.DictEntry
import com.paisen.koe.domain.model.DictationEntry
import com.paisen.koe.domain.model.HomeStats
import com.paisen.koe.domain.model.Snippet
import com.paisen.koe.domain.model.StylePreset
import com.paisen.koe.domain.model.UserSettings
import com.paisen.koe.domain.provider.CleanupProvider
import com.paisen.koe.domain.provider.CleanupRequest
import com.paisen.koe.domain.provider.CleanupResult
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.domain.provider.KoeFailure
import com.paisen.koe.domain.provider.SttProvider
import com.paisen.koe.domain.provider.SttResult
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeKoeRepository : KoeRepository {
    private val _settings = MutableStateFlow(UserSettings())
    private val _apiKey = MutableStateFlow<String?>(null)
    private val _dictations = MutableStateFlow<List<DictationEntry>>(emptyList())
    private val _dictionary = MutableStateFlow<List<DictEntry>>(emptyList())
    private val _snippets = MutableStateFlow<List<Snippet>>(emptyList())
    private val _styles = MutableStateFlow(GroqCatalog.builtInStyles)
    private val _mappings = MutableStateFlow<List<AppStyleMapping>>(emptyList())
    private var nextId = 1L

    override val settingsFlow: Flow<UserSettings> = _settings
    override val apiKeyFlow: Flow<String?> = _apiKey
    override val dictationsFlow: Flow<List<DictationEntry>> = _dictations
    override val recentDictationsFlow: Flow<List<DictationEntry>> =
        _dictations.map { it.take(5) }
    override val statsFlow: Flow<HomeStats> = _dictations.map { list ->
        HomeStats(
            totalWords = list.sumOf { it.wordCount },
            timeSavedSeconds = list.sumOf { it.wordCount }.toLong(),
            avgLatencyMs = if (list.isEmpty()) 0L else list.sumOf { it.sttMs + it.llmMs } / list.size,
            totalDictations = list.size,
        )
    }
    override val dictionaryFlow: Flow<List<DictEntry>> = _dictionary
    override val snippetsFlow: Flow<List<Snippet>> = _snippets
    override val stylesFlow: Flow<List<StylePreset>> = _styles
    override val appMappingsFlow: Flow<List<AppStyleMapping>> = _mappings

    override suspend fun ensureBuiltInStylesSeeded() = Unit
    override fun getApiKey(): String? = _apiKey.value
    override fun saveApiKey(key: String) { _apiKey.value = key.trim() }
    override fun clearApiKey() { _apiKey.value = null }

    override suspend fun saveDictation(entry: DictationEntry): Long {
        val assigned = if (entry.id == 0L) entry.copy(id = nextId++) else entry
        _dictations.value = listOf(assigned) + _dictations.value
        return assigned.id
    }

    override suspend fun updateDictation(entry: DictationEntry) {
        _dictations.value = _dictations.value.map { if (it.id == entry.id) entry else it }
    }

    override suspend fun deleteDictation(id: Long) {
        _dictations.value = _dictations.value.filterNot { it.id == id }
    }

    override suspend fun clearHistory() { _dictations.value = emptyList() }

    override suspend fun upsertDictEntry(id: Long, spoken: String, replacement: String) {
        val assignedId = if (id == 0L) nextId++ else id
        val item = DictEntry(assignedId, spoken, replacement, 1L)
        _dictionary.value = listOf(item) + _dictionary.value.filterNot { it.id == assignedId }
    }

    override suspend fun deleteDictEntry(id: Long) {
        _dictionary.value = _dictionary.value.filterNot { it.id == id }
    }

    override suspend fun upsertSnippet(id: Long, trigger: String, expansion: String) {
        val assignedId = if (id == 0L) nextId++ else id
        val item = Snippet(assignedId, trigger, expansion, 1L)
        _snippets.value = listOf(item) + _snippets.value.filterNot { it.id == assignedId }
    }

    override suspend fun deleteSnippet(id: Long) {
        _snippets.value = _snippets.value.filterNot { it.id == id }
    }

    override suspend fun upsertCustomStyle(id: String?, name: String, instructions: String) {
        val resolved = id ?: "custom_${nextId++}"
        val style = StylePreset(resolved, name, instructions, isBuiltIn = false, isEditable = true)
        _styles.value = _styles.value.filterNot { it.id == resolved } + style
    }

    override suspend fun deleteCustomStyle(id: String) {
        _styles.value = _styles.value.filterNot { it.id == id && !it.isBuiltIn }
    }

    override suspend fun upsertAppMapping(packageName: String, appLabel: String, styleId: String) {
        val mapping = AppStyleMapping(packageName, appLabel, styleId)
        _mappings.value = _mappings.value.filterNot { it.packageName == packageName } + mapping
    }

    override suspend fun deleteAppMapping(packageName: String) {
        _mappings.value = _mappings.value.filterNot { it.packageName == packageName }
    }

    override suspend fun setOnboardingCompleted(done: Boolean) {
        _settings.value = _settings.value.copy(onboardingCompleted = done)
    }

    override suspend fun setActiveStyle(styleId: String) {
        _settings.value = _settings.value.copy(activeStyleId = styleId)
    }

    override suspend fun setSttModel(model: String) {
        _settings.value = _settings.value.copy(sttModel = model)
    }

    override suspend fun setCleanupModel(model: String) {
        _settings.value = _settings.value.copy(cleanupModel = model)
    }

    override suspend fun setSelectedLanguages(codes: Set<String>) {
        _settings.value = _settings.value.copy(selectedLanguages = codes.toImmutableSet())
    }

    override suspend fun setAudioFormat(format: AudioFormat) {
        _settings.value = _settings.value.copy(audioFormat = format)
    }

    override suspend fun setBubbleEnabled(enabled: Boolean) {
        _settings.value = _settings.value.copy(bubbleEnabled = enabled)
    }

    override suspend fun setBubbleVisibilityMode(mode: BubbleVisibilityMode) {
        _settings.value = _settings.value.copy(bubbleVisibilityMode = mode)
    }

    override suspend fun setBubbleShrinkWhenIdle(enabled: Boolean) {
        _settings.value = _settings.value.copy(bubbleShrinkWhenIdle = enabled)
    }

    override suspend fun setBubbleEdgeSnap(enabled: Boolean) {
        _settings.value = _settings.value.copy(bubbleEdgeSnap = enabled)
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        _settings.value = _settings.value.copy(hapticsEnabled = enabled)
    }

    override suspend fun setBubbleDockPosition(dockLeft: Boolean, yFraction: Float) {
        _settings.value = _settings.value.copy(
            bubbleDockLeft = dockLeft,
            bubbleDockYFraction = yFraction,
        )
    }

    override suspend fun currentSettings(): UserSettings = _settings.value
    override suspend fun currentDictionary(): List<DictEntry> = _dictionary.value
    override suspend fun currentSnippets(): List<Snippet> = _snippets.value
    override suspend fun currentStyles(): List<StylePreset> = _styles.value
    override suspend fun currentAppMappings(): List<AppStyleMapping> = _mappings.value
    override suspend fun exportLibraryJson(): String = """{"version":1}"""
    override suspend fun importLibraryJson(rawJson: String): Result<Int> = Result.success(1)
}

class FakeSttProvider(
    var nextText: String = "hello world",
    var shouldFail: Boolean = false,
) : SttProvider {
    var lastDictionaryTerms: List<String> = emptyList()
    var lastSelectedLanguages: Set<String> = emptySet()
    override suspend fun transcribe(
        audioBytes: ByteArray,
        fileName: String,
        mimeType: String,
        model: String,
        selectedLanguages: Set<String>,
        dictionaryTerms: List<String>,
    ): Result<SttResult> {
        lastDictionaryTerms = dictionaryTerms
        lastSelectedLanguages = selectedLanguages
        if (shouldFail) return Result.failure(KoeFailure.NetworkUnavailable)
        return Result.success(SttResult(nextText, 120L))
    }
}

class FakeCleanupProvider(
    var verifyResult: Result<Unit> = Result.success(Unit),
    var cleanupTransform: (CleanupRequest) -> String = { "Polished: ${it.text}" },
) : CleanupProvider {
    var cleanupCalls = 0
    override suspend fun verifyApiKey(apiKey: String): Result<Unit> = verifyResult
    override suspend fun cleanup(request: CleanupRequest): Result<CleanupResult> {
        cleanupCalls++
        return Result.success(CleanupResult(cleanupTransform(request), 85L))
    }
}
