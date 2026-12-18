package com.paisen.koe.ui.feature.library

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.paisen.koe.data.repository.KoeRepository
import com.paisen.koe.domain.model.AppStyleMapping
import com.paisen.koe.domain.model.DictEntry
import com.paisen.koe.domain.model.Snippet
import com.paisen.koe.domain.model.StylePreset
import com.paisen.koe.domain.provider.GroqCatalog
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Sub-tabs inside LibraryScreen. */
enum class LibraryTab(val label: String) {
    DICTIONARY("Dictionary"),
    SNIPPETS("Snippets"),
    STYLES("Styles"),
}

/** Immutable UI state for LibraryScreen. */
@Immutable
data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.DICTIONARY,
    val dictionary: ImmutableList<DictEntry> = persistentListOf(),
    val snippets: ImmutableList<Snippet> = persistentListOf(),
    val styles: ImmutableList<StylePreset> = GroqCatalog.builtInStyles.toImmutableList(),
    val appMappings: ImmutableList<AppStyleMapping> = persistentListOf(),
)

/** Manages Dictionary entries, Snippets, custom Styles, and App-Aware Auto-Style mappings. */
class LibraryViewModel(
    private val repository: KoeRepository,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(LibraryTab.DICTIONARY)

    val uiState: StateFlow<LibraryUiState> = combine(
        selectedTab,
        repository.dictionaryFlow,
        repository.snippetsFlow,
        repository.stylesFlow,
        repository.appMappingsFlow,
    ) { tab, dict, snippets, styles, mappings ->
        LibraryUiState(
            selectedTab = tab,
            dictionary = dict.toImmutableList(),
            snippets = snippets.toImmutableList(),
            styles = styles.toImmutableList(),
            appMappings = mappings.toImmutableList(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(),
    )

    fun onSelectTab(tab: LibraryTab) {
        selectedTab.value = tab
    }

    fun saveDictEntry(id: Long = 0L, spoken: String, replacement: String) {
        if (spoken.isBlank() || replacement.isBlank()) return
        viewModelScope.launch { repository.upsertDictEntry(id, spoken, replacement) }
    }

    fun deleteDictEntry(id: Long) {
        viewModelScope.launch { repository.deleteDictEntry(id) }
    }

    fun saveSnippet(id: Long = 0L, trigger: String, expansion: String) {
        if (trigger.isBlank() || expansion.isBlank()) return
        viewModelScope.launch { repository.upsertSnippet(id, trigger, expansion) }
    }

    fun deleteSnippet(id: Long) {
        viewModelScope.launch { repository.deleteSnippet(id) }
    }

    fun saveCustomStyle(id: String? = null, name: String, instructions: String) {
        if (name.isBlank() || instructions.isBlank()) return
        viewModelScope.launch { repository.upsertCustomStyle(id, name, instructions) }
    }

    fun deleteCustomStyle(id: String) {
        viewModelScope.launch { repository.deleteCustomStyle(id) }
    }

    fun saveAppMapping(packageName: String, appLabel: String, styleId: String) {
        if (packageName.isBlank() || appLabel.isBlank()) return
        viewModelScope.launch { repository.upsertAppMapping(packageName, appLabel, styleId) }
    }

    fun deleteAppMapping(packageName: String) {
        viewModelScope.launch { repository.deleteAppMapping(packageName) }
    }

    fun addSuggestedMappings() {
        viewModelScope.launch {
            GroqCatalog.suggestedAppMappings.forEach { mapping ->
                repository.upsertAppMapping(mapping.packageName, mapping.appLabel, mapping.styleId)
            }
        }
    }

    class Factory(private val repository: KoeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(repository) as T
        }
    }
}
