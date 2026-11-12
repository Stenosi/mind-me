package com.saveforlater.app.ui.search

import com.saveforlater.app.ui.FileGroup
import com.saveforlater.app.ui.fileGroup
import com.saveforlater.app.util.hostOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saveforlater.app.data.CollectionWithCount
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.ItemKind
import com.saveforlater.app.data.Repository
import com.saveforlater.app.data.TagWithCount
import com.saveforlater.app.ui.isVideo
import java.text.Normalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the library card at the top of the search shows below it. */
enum class SearchView { OVERVIEW, COLLECTIONS, SAVES, PINNED, TAGS }

/** Pills above the list of all saves. */
enum class SaveFilter { ALL, PHOTOS, VIDEOS, MUSIC, SOCIAL, WEB, DOCUMENTS, OTHER }

private val DOCUMENT_GROUPS = setOf(FileGroup.DOCUMENTS, FileGroup.SPREADSHEETS, FileGroup.PRESENTATIONS, FileGroup.EBOOKS)

private val SOCIAL_HOSTS = listOf(
    "instagram.com", "threads.net", "threads.com", "tiktok.com", "x.com", "twitter.com", "facebook.com", "fb.com", "fb.watch",
    "reddit.com", "pinterest.com", "pin.it", "linkedin.com", "snapchat.com", "bsky.app", "tumblr.com", "mastodon.social", "t.me", "discord.com",
)

private val MUSIC_HOSTS = listOf(
    "spotify.com", "spoti.fi", "music.youtube.com", "soundcloud.com", "music.apple.com", "deezer.com", "deezer.page.link", "tidal.com",
    "bandcamp.com", "last.fm", "audiomack.com", "mixcloud.com", "pandora.com", "napster.com", "qobuz.com", "shazam.com", "genius.com",
)

/** A link to a music service (a streaming platform, a music store or a music community). */
internal fun isMusicLink(url: String?): Boolean {
    val host = hostOf(url)?.lowercase() ?: return false
    return host.startsWith("music.amazon.") || MUSIC_HOSTS.any { host == it || host.endsWith(".$it") }
}

/** A link to a social network (the host is one of SOCIAL_HOSTS or a subdomain of one). */
internal fun isSocialLink(url: String?): Boolean {
    val host = hostOf(url)?.lowercase() ?: return false
    return SOCIAL_HOSTS.any { host == it || host.endsWith(".$it") }
}

/** A save together with the name and colour of the collection it is in (shown as a badge on its card). */
data class SearchItem(
    val item: ItemEntity,
    val collectionName: String,
    val collectionColor: Int,
)

data class SearchUiState(
    val query: String = "",
    val view: SearchView = SearchView.OVERVIEW,
    val filter: SaveFilter = SaveFilter.ALL,
    val selectedTagId: String? = null,
    // Library figures.
    val collectionCount: Int = 0,
    val saveCount: Int = 0,
    val pinnedCount: Int = 0,
    val tagCount: Int = 0,
    // Lists. Each one already follows the query, the view and the filter that apply to it.
    val recent: List<SearchItem> = emptyList(),
    val collections: List<CollectionWithCount> = emptyList(),
    val tags: List<TagWithCount> = emptyList(),
    val saves: List<SearchItem> = emptyList(),
    val pinned: List<SearchItem> = emptyList(),
    /** Per filter, how many saves it would show (for the numbers on the pills). */
    val filterCounts: Map<SaveFilter, Int> = emptyMap(),
    val loaded: Boolean = false,
) {
    val searching: Boolean get() = query.isNotBlank()
}

/**
 * Search over the whole library. A save matches when every word typed is found in its title, address, description,
 * notes, site, author or one of its tags; a collection when every word is found in its name; a tag when every word is
 * found in its name. Capital letters and accents are ignored.
 */
class SearchViewModel(private val repository: Repository, privateClosed: kotlinx.coroutines.flow.Flow<Boolean>) : ViewModel() {

    private val query = MutableStateFlow("")
    private val view = MutableStateFlow(SearchView.OVERVIEW)
    private val filter = MutableStateFlow(SaveFilter.ALL)
    private val selectedTag = MutableStateFlow<String?>(null)

    private val inputs = combine(
        repository.allItems,
        repository.topLevelCollections,
        repository.tagsWithCount,
        repository.itemTagNames,
        privateClosed,
    ) { items, collections, tags, itemTags, closed ->
        // While the private collections are closed, their saves do not show anywhere in the search.
        val hidden = if (closed) collections.filter { it.collection.isPrivate }.map { it.collection.id }.toSet() else emptySet()
        if (hidden.isEmpty()) {
            Data(items, collections, tags, itemTags)
        } else {
            // The saves of closed private collections do not count anywhere: not in the lists, not in the tag numbers, and a
            // tag used only by them is not shown at all.
            val hiddenIds = items.filter { it.collectionId in hidden }.map { it.id }.toSet()
            val shownTags = tags.mapNotNull { t ->
                val inHidden = itemTags.count { it.tagId == t.tag.id && it.itemId in hiddenIds }
                if (inHidden == 0) t else if (t.count - inHidden <= 0) null else t.copy(count = t.count - inHidden)
            }
            Data(items.filter { it.id !in hiddenIds }, collections, shownTags, itemTags.filter { it.itemId !in hiddenIds })
        }
    }

    private data class Data(
        val items: List<ItemEntity>,
        val collections: List<CollectionWithCount>,
        val tags: List<TagWithCount>,
        val itemTags: List<com.saveforlater.app.data.ItemTagName>,
    )

    val uiState: StateFlow<SearchUiState> = combine(inputs, query, view, filter, selectedTag) { data, q, v, f, tagId ->
        // "Unsorted" only counts once it holds something, like on the home screen.
        val collections = data.collections.filter { !it.collection.isSystem || it.itemCount > 0 }
        val byId = data.collections.associate { it.collection.id to it.collection }
        fun wrap(item: ItemEntity) = SearchItem(
            item,
            byId[item.collectionId]?.name.orEmpty(),
            byId[item.collectionId]?.color ?: 0,
        )

        val tagNamesOf = data.itemTags.groupBy({ it.itemId }, { it.tagName })
        val words = q.fold().split(' ').filter { it.isNotEmpty() }

        fun matches(item: ItemEntity): Boolean {
            val hay = listOfNotNull(
                item.title, item.url, item.description, item.notes, item.siteName, item.author,
            ).plus(tagNamesOf[item.id].orEmpty()).joinToString("\n").fold()
            return words.all { it in hay }
        }

        fun matchesName(name: String): Boolean = name.fold().let { hay -> words.all { it in hay } }

        val searching = words.isNotEmpty()
        val tagItemIds = tagId?.let { id -> data.itemTags.filter { it.tagId == id }.map { it.itemId }.toSet() }

        fun pass(item: ItemEntity, f: SaveFilter) = when (f) {
            SaveFilter.ALL -> true
            SaveFilter.PHOTOS -> item.kind == ItemKind.IMAGE
            SaveFilter.VIDEOS -> item.kind == ItemKind.VIDEO // saved video files only: a reel is a link, so it sits under Social
            SaveFilter.MUSIC -> item.kind == ItemKind.AUDIO || (item.kind == ItemKind.LINK && isMusicLink(item.url))
            SaveFilter.SOCIAL -> item.kind == ItemKind.LINK && !isMusicLink(item.url) && isSocialLink(item.url)
            SaveFilter.WEB -> item.kind == ItemKind.LINK && !isMusicLink(item.url) && !isSocialLink(item.url)
            SaveFilter.DOCUMENTS -> item.kind != ItemKind.LINK && item.fileGroup() in DOCUMENT_GROUPS
            SaveFilter.OTHER -> item.kind != ItemKind.LINK && item.kind != ItemKind.IMAGE && item.kind != ItemKind.AUDIO && !item.isVideo && item.fileGroup() !in DOCUMENT_GROUPS
        }

        // A tapped tag wins over the typed words: it shows every save that carries it, even while searching.
        val base = when {
            tagItemIds != null -> data.items.filter { it.id in tagItemIds }
            searching -> data.items.filter(::matches)
            else -> data.items
        }
        val counts = SaveFilter.entries.associateWith { fl -> base.count { pass(it, fl) } }

        SearchUiState(
            query = q,
            view = v,
            filter = f,
            selectedTagId = tagId,
            collectionCount = collections.size,
            saveCount = data.items.size,
            pinnedCount = data.items.count { it.isPinned },
            tagCount = data.tags.size,
            recent = data.items.take(RECENT_COUNT).map(::wrap),
            collections = if (searching) collections.filter { matchesName(it.collection.name) } else collections,
            tags = if (searching) data.tags.filter { matchesName(it.tag.name) } else data.tags,
            saves = base.filter { pass(it, f) }.map(::wrap),
            pinned = data.items.filter { it.isPinned }.map(::wrap),
            filterCounts = counts,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun setQuery(text: String) {
        query.value = text
        // Typing always goes back to the plain results; clearing the field returns to where the library card was.
        if (text.isNotBlank()) {
            view.value = SearchView.OVERVIEW
            selectedTag.value = null
        }
    }

    /** A library figure was tapped: show that part of the library. Tapping the one already open goes back. */
    fun showView(target: SearchView) {
        query.value = ""
        selectedTag.value = null
        filter.value = SaveFilter.ALL
        view.update { if (it == target) SearchView.OVERVIEW else target }
    }

    fun overview() {
        view.value = SearchView.OVERVIEW
        selectedTag.value = null
        filter.value = SaveFilter.ALL
    }

    fun setFilter(value: SaveFilter) {
        filter.value = value
    }

    fun selectTag(tagId: String?) {
        selectedTag.value = tagId
        filter.value = SaveFilter.ALL
    }

    /** Where a save can be moved to (same order as the share sheet). */
    val moveTargets: StateFlow<List<com.saveforlater.app.data.CollectionEntity>> = repository.collectionsByRecentChange
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun togglePin(item: ItemEntity) {
        viewModelScope.launch { repository.setPinned(item.id, !item.isPinned) }
    }

    fun moveItem(itemId: String, collectionId: String) {
        viewModelScope.launch { repository.moveItem(itemId, collectionId) }
    }

    fun deleteItem(id: String) {
        viewModelScope.launch { repository.deleteItem(id) }
    }

    fun fileUri(path: String) = repository.fileUri(path)

    fun deleteTag(tagId: String) {
        viewModelScope.launch {
            repository.deleteTag(tagId)
            if (selectedTag.value == tagId) selectedTag.value = null
        }
    }

    private companion object {
        const val RECENT_COUNT = 12

        /** Lower case and without accents, so "citta" finds "Città". */
        fun String.fold(): String =
            Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    }
}
