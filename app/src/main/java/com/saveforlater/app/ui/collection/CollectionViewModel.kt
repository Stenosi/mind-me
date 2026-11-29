package com.saveforlater.app.ui.collection

import androidx.annotation.StringRes

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saveforlater.app.data.AppPreferences
import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.data.CollectionWithCount
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.Repository
import com.saveforlater.app.data.TagEntity
import com.saveforlater.app.ui.home.SaveLinkResult
import com.saveforlater.app.util.hostOf
import com.saveforlater.app.util.normalizeUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [label] is the short value shown in the menu; [title] is the row in the "Sort saves" sheet. */
enum class ItemSort(@StringRes private val labelRes: Int, @StringRes private val titleRes: Int) {
    NEWEST(R.string.sort_newest, R.string.sort_newest_first),
    OLDEST(R.string.sort_oldest, R.string.sort_oldest_first),
    TITLE(R.string.sort_title, R.string.sort_title_az),
    WEBSITE(R.string.sort_website, R.string.sort_website_az);

    val label: String get() = s(labelRes)
    val title: String get() = s(titleRes)
}

data class CollectionUiState(
    val collection: CollectionWithCount? = null,
    val subCollections: Int = 0,
    val items: List<ItemEntity> = emptyList(),
    val sort: ItemSort = ItemSort.NEWEST,
    /** Every other collection, offered as destinations when moving saves. */
    val otherCollections: List<CollectionEntity> = emptyList(),
    val selecting: Boolean = false,
    val selected: Set<String> = emptySet(),
    val loaded: Boolean = false,
)

class CollectionViewModel(
    private val repository: Repository,
    private val preferences: AppPreferences,
    savedState: SavedStateHandle,
) : ViewModel() {

    val collectionId: String = checkNotNull(savedState["id"])

    /** Each collection remembers its own sort order. */
    private val sort = MutableStateFlow(
        runCatching { ItemSort.valueOf(preferences.collectionSort(collectionId) ?: "") }.getOrDefault(ItemSort.NEWEST),
    )

    /** Null when not selecting; otherwise the ids of the selected saves. */
    private val selection = MutableStateFlow<Set<String>?>(null)

    private fun build(
        collection: CollectionWithCount?,
        subs: Int,
        items: List<ItemEntity>,
        sortMode: ItemSort,
        all: List<CollectionEntity>,
    ): CollectionUiState {
        // Pinned items always lead; the chosen sort orders the rest.
        val ordered = items.sortedWith(
            compareByDescending<ItemEntity> { it.isPinned }.then(
                when (sortMode) {
                    ItemSort.NEWEST -> compareByDescending { it.createdAt }
                    ItemSort.OLDEST -> compareBy { it.createdAt }
                    ItemSort.TITLE -> compareBy { it.title.lowercase() }
                    ItemSort.WEBSITE -> compareBy { (it.siteName ?: hostOf(it.url) ?: "~").lowercase() }
                },
            ),
        )
        return CollectionUiState(
            collection = collection,
            subCollections = subs,
            items = ordered,
            sort = sortMode,
            otherCollections = all.filter { it.id != collectionId },
            loaded = true,
        )
    }

    /** What the screen shows in its very first frame: built at once from the data the repository already holds. */
    private val first: CollectionUiState = run {
        val items = repository.itemsSnapshot
        val tops = repository.topLevelSnapshot
        val all = repository.collectionsSnapshot
        if (items == null || tops == null || all == null) {
            CollectionUiState(sort = sort.value)
        } else {
            build(tops.firstOrNull { it.collection.id == collectionId }, 0, items.filter { it.collectionId == collectionId }, sort.value, all)
        }
    }

    private val base: StateFlow<CollectionUiState> = combine(
        repository.collection(collectionId),
        repository.subCollectionCount(collectionId),
        repository.itemsIn(collectionId),
        sort,
        repository.collectionsByRecentChange,
        ::build,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), first)

    val uiState: StateFlow<CollectionUiState> = combine(base, selection) { state, picked ->
        val ids = state.items.map { it.id }.toSet()
        state.copy(selecting = picked != null, selected = picked.orEmpty().intersect(ids))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), first)

    fun setSort(mode: ItemSort) {
        preferences.setCollectionSort(collectionId, mode.name)
        sort.update { mode }
    }

    fun addLink(raw: String): SaveLinkResult {
        val url = normalizeUrl(raw) ?: return SaveLinkResult.InvalidUrl
        viewModelScope.launch { repository.addLink(url, collectionId) }
        return SaveLinkResult.Saved
    }

    fun rename(name: String) {
        viewModelScope.launch { repository.renameCollection(collectionId, name) }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteCollection(collectionId)
            onDone()
        }
    }

    // --- selection mode ---

    fun startSelecting() {
        selection.value = emptySet()
    }

    fun cancelSelecting() {
        selection.value = null
    }

    fun toggle(itemId: String) {
        selection.update { current -> current?.let { if (itemId in it) it - itemId else it + itemId } }
    }

    fun selectAll() {
        selection.value = base.value.items.map { it.id }.toSet()
    }

    fun deleteSelected() {
        val ids = uiState.value.selected
        viewModelScope.launch {
            ids.forEach { repository.deleteItem(it) }
            selection.value = null
        }
    }

    fun moveSelected(targetCollectionId: String) {
        val ids = uiState.value.selected
        viewModelScope.launch {
            ids.forEach { repository.moveItem(it, targetCollectionId) }
            selection.value = null
        }
    }

    // --- tags of the selected saves ---

    val tags: StateFlow<List<TagEntity>> = repository.allTags.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Which tags each save has (save id to tag ids). */
    val tagLinks: StateFlow<Map<String, Set<String>>> = repository.itemTagNames
        .map { links -> links.groupBy({ it.itemId }, { it.tagId }).mapValues { it.value.toSet() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Applies the tag choices to the selected saves, then leaves selection mode. */
    fun tagSelected(add: List<String>, removeIds: List<String>) {
        val ids = uiState.value.selected
        viewModelScope.launch {
            repository.applyTags(ids, add, removeIds)
            selection.value = null
        }
    }

    fun moveItem(itemId: String, targetCollectionId: String) {
        viewModelScope.launch { repository.moveItem(itemId, targetCollectionId) }
    }

    fun togglePin(item: ItemEntity) {
        viewModelScope.launch { repository.setPinned(item.id, !item.isPinned) }
    }

    fun deleteItem(id: String) {
        viewModelScope.launch { repository.deleteItem(id) }
    }

    fun fileUri(path: String) = repository.fileUri(path)
}
