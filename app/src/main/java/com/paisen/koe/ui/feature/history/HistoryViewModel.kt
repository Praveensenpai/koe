package com.paisen.koe.ui.feature.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.paisen.koe.data.repository.KoeRepository
import com.paisen.koe.domain.model.DictationEntry
import com.paisen.koe.domain.model.StylePreset
import com.paisen.koe.domain.pipeline.DictationPipeline
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.domain.provider.KoeFailure
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Immutable UI state for HistoryScreen. */
@Immutable
data class HistoryUiState(
    val searchQuery: String = "",
    val entries: ImmutableList<DictationEntry> = persistentListOf(),
    val styles: ImmutableList<StylePreset> = GroqCatalog.builtInStyles.toImmutableList(),
    val expandedEntryId: Long? = null,
    val restylingEntryId: Long? = null,
)

/** One-shot events from HistoryViewModel. */
sealed interface HistoryEffect {
    data class CopyText(val text: String) : HistoryEffect
    data class ShowMessage(val message: String) : HistoryEffect
}

/** Manages searchable dictation logs, Raw vs Cleaned diff expansion, and Re-style execution. */
class HistoryViewModel(
    private val repository: KoeRepository,
    private val pipeline: DictationPipeline,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val expandedId = MutableStateFlow<Long?>(null)
    private val restylingId = MutableStateFlow<Long?>(null)
    private val _effects = Channel<HistoryEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val uiState: StateFlow<HistoryUiState> = combine(
        query,
        repository.dictationsFlow,
        repository.stylesFlow,
        expandedId,
        restylingId,
    ) { search, allEntries, styles, expanded, restyling ->
        val trimmed = search.trim()
        val filtered = if (trimmed.isEmpty()) {
            allEntries
        } else {
            allEntries.filter { entry ->
                entry.finalText.contains(trimmed, ignoreCase = true) ||
                    entry.rawText.contains(trimmed, ignoreCase = true) ||
                    entry.styleName.contains(trimmed, ignoreCase = true) ||
                    (entry.appLabel?.contains(trimmed, ignoreCase = true) == true)
            }
        }
        HistoryUiState(
            searchQuery = search,
            entries = filtered.toImmutableList(),
            styles = styles.toImmutableList(),
            expandedEntryId = expanded,
            restylingEntryId = restyling,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState(),
    )

    fun onQueryChanged(value: String) {
        query.value = value
    }

    fun onToggleExpand(id: Long) {
        expandedId.value = if (expandedId.value == id) null else id
    }

    fun onCopy(text: String) {
        viewModelScope.launch {
            _effects.send(HistoryEffect.CopyText(text))
            _effects.send(HistoryEffect.ShowMessage("Copied to clipboard"))
        }
    }

    fun onDelete(id: Long) {
        viewModelScope.launch { repository.deleteDictation(id) }
    }

    fun onClearAll() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun onRestyle(entry: DictationEntry, targetStyle: StylePreset) {
        if (restylingId.value != null) return
        viewModelScope.launch {
            restylingId.value = entry.id
            val settings = repository.currentSettings()
            val result = pipeline.restyle(
                entry = entry,
                targetStyle = targetStyle,
                cleanupModel = settings.cleanupModel,
                dictionary = repository.currentDictionary(),
                snippets = repository.currentSnippets(),
                selectedLanguages = settings.selectedLanguages,
            )
            restylingId.value = null
            result.onSuccess { updated ->
                repository.updateDictation(updated)
                _effects.send(HistoryEffect.ShowMessage("Re-styled as ${targetStyle.name}"))
            }.onFailure { err ->
                val msg = (err as? KoeFailure)?.userMessage ?: (err.message ?: "Re-style failed")
                _effects.send(HistoryEffect.ShowMessage(msg))
            }
        }
    }

    class Factory(
        private val repository: KoeRepository,
        private val pipeline: DictationPipeline,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HistoryViewModel(repository, pipeline) as T
        }
    }
}
