package com.saveforlater.app.ui.item

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.Repository
import com.saveforlater.app.data.TagEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ItemUiState(
    val item: ItemEntity? = null,
    val collection: CollectionEntity? = null,
    val tags: List<TagEntity> = emptyList(),
    /** Existing tags not yet attached to this item, offered when adding. */
    val suggestions: List<TagEntity> = emptyList(),
    val collections: List<CollectionEntity> = emptyList(),
    val loaded: Boolean = false,
)

class ItemViewModel(
    private val repository: Repository,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val itemId: String = checkNotNull(savedState["id"])

    /** The first frame already has the save and its collection, taken from the data the repository holds. */
    private fun firstState(): ItemUiState {
        val item = repository.itemsSnapshot?.firstOrNull { it.id == itemId } ?: return ItemUiState()
        val collections = repository.collectionsSnapshot.orEmpty()
        return ItemUiState(
            item = item,
            collection = collections.firstOrNull { it.id == item.collectionId },
            collections = collections,
            loaded = true,
        )
    }

    val uiState: StateFlow<ItemUiState> = combine(
        repository.item(itemId),
        repository.tagsFor(itemId),
        repository.allTags,
        repository.collectionsByRecentChange,
    ) { item, tags, allTags, collections ->
        val attached = tags.map { it.id }.toSet()
        ItemUiState(
            item = item,
            collection = collections.firstOrNull { it.id == item?.collectionId },
            tags = tags,
            suggestions = allTags.filter { it.id !in attached },
            collections = collections,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), firstState())

    init {
        // Opening a save counts as reviewing it, which clears the NEW badge.
        viewModelScope.launch { repository.markReviewed(itemId) }
    }

    /** Re-reads title, description and preview from the page, replacing the stored title. */
    fun refresh() {
        viewModelScope.launch { repository.refreshMetadata(itemId, force = true) }
    }

    fun fileUri(path: String) = repository.fileUri(path)

    fun togglePin() {
        val current = uiState.value.item ?: return
        viewModelScope.launch { repository.setPinned(itemId, !current.isPinned) }
    }

    fun setTitle(title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { repository.setTitle(itemId, title) }
    }

    fun setNotes(notes: String) {
        viewModelScope.launch { repository.setNotes(itemId, notes) }
    }

    fun addTag(name: String) {
        viewModelScope.launch { repository.addTag(itemId, name) }
    }

    fun removeTag(tagId: String) {
        viewModelScope.launch { repository.removeTag(itemId, tagId) }
    }

    suspend fun tagUsage(tagId: String): Int = repository.tagUsage(tagId)

    fun deleteTag(tagId: String) {
        viewModelScope.launch { repository.deleteTag(tagId) }
    }

    fun move(collectionId: String) {
        viewModelScope.launch { repository.moveItem(itemId, collectionId) }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteItem(itemId)
            onDone()
        }
    }
}
