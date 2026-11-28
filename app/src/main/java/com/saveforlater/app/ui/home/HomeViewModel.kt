package com.saveforlater.app.ui.home

import androidx.annotation.StringRes

import com.saveforlater.app.util.s

import com.saveforlater.app.R

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saveforlater.app.data.CollectionWithCount
import com.saveforlater.app.data.Repository
import com.saveforlater.app.util.normalizeUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [label] is the short form next to "My Collections"; [title] is the row in the sort sheet. */
enum class CollectionSort(@StringRes private val labelRes: Int, @StringRes private val titleRes: Int) {
    OLDEST(R.string.csort_oldest, R.string.csort_oldest_first),
    NEWEST(R.string.csort_newest, R.string.csort_newest_first),
    NAME(R.string.csort_az, R.string.csort_name_az),
    RECENT(R.string.csort_recent, R.string.csort_recent_title);

    val label: String get() = s(labelRes)
    val title: String get() = s(titleRes)
}

data class HomeUiState(
    val collections: List<CollectionWithCount> = emptyList(),
    val sort: CollectionSort = CollectionSort.NEWEST,
    val loaded: Boolean = false,
)

sealed interface SaveLinkResult {
    data object Saved : SaveLinkResult
    data object InvalidUrl : SaveLinkResult
}

class HomeViewModel(private val repository: Repository, private val preferences: com.saveforlater.app.data.AppPreferences) : ViewModel() {

    /** The chosen order is remembered between launches. */
    private val sort = MutableStateFlow(
        runCatching { CollectionSort.valueOf(preferences.homeSort ?: "") }.getOrDefault(CollectionSort.NEWEST),
    )

    val uiState: StateFlow<HomeUiState> = combine(repository.topLevelCollections, sort) { list, sortMode ->
        // The system "Unsorted" collection only appears once it holds something.
        val visible = list.filter { !it.collection.isSystem || it.itemCount > 0 }
        val ordered = when (sortMode) {
            CollectionSort.NEWEST -> visible.sortedByDescending { it.collection.createdAt }
            CollectionSort.OLDEST -> visible.sortedBy { it.collection.createdAt }
            CollectionSort.NAME -> visible.sortedBy { it.collection.name.lowercase() }
            CollectionSort.RECENT -> visible.sortedByDescending { it.lastSavedAt ?: it.collection.createdAt }
        }
        // Pinned collections first; inside each group the chosen order stays (the sort is stable).
        HomeUiState(collections = ordered.sortedByDescending { it.collection.isPinned }, sort = sortMode, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState(sort = sort.value))

    fun toggleCollectionPin(collection: com.saveforlater.app.data.CollectionEntity) {
        viewModelScope.launch { repository.setCollectionPinned(collection.id, !collection.isPinned) }
    }

    fun setSort(mode: CollectionSort) {
        preferences.homeSort = mode.name
        sort.update { mode }
    }

    fun createCollection(name: String, color: Int, icon: String) {
        viewModelScope.launch { repository.createCollection(name, color, icon) }
    }

    fun updateCollection(id: String, name: String, color: Int, icon: String, isPrivate: Boolean) {
        viewModelScope.launch { repository.updateCollection(id, name, color, icon, isPrivate) }
    }

    suspend fun itemsIn(collectionId: String) = repository.itemsOnce(collectionId)

    fun deleteCollection(id: String) {
        viewModelScope.launch { repository.deleteCollection(id) }
    }

    /** Validates and saves the pasted link into Unsorted. Returns the outcome synchronously for the UI. */
    fun saveLink(raw: String): SaveLinkResult {
        val url = normalizeUrl(raw) ?: return SaveLinkResult.InvalidUrl
        viewModelScope.launch { repository.addLink(url) }
        return SaveLinkResult.Saved
    }
}
