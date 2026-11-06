package com.saveforlater.app.data

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class Repository(
    private val db: AppDatabase,
    private val metadata: MetadataFetcher,
    private val files: FileStore,
    private val scope: CoroutineScope,
    private val preferences: android.content.SharedPreferences,
) {

    val topLevelCollections: Flow<List<CollectionWithCount>> = db.collections().observeTopLevel()

    /** The system collection is named in the language of the app: called when the language changes. */
    fun renameUnsorted(name: String) {
        scope.launch { db.collections().renameSystem(UNSORTED_ID, name) }
    }

    /** Creates the "Unsorted" system collection that receives saves with no explicit destination. */
    suspend fun ensureUnsorted() {
        val now = System.currentTimeMillis()
        db.collections().insert(
            CollectionEntity(
                id = UNSORTED_ID,
                name = s(R.string.unsorted),
                color = UNSORTED_COLOR,
                icon = "folder",
                isSystem = true,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun createCollection(name: String, color: Int, icon: String): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        db.collections().insert(
            CollectionEntity(
                id = id,
                name = name.trim().take(NAME_MAX),
                color = color,
                icon = icon,
                createdAt = now,
                updatedAt = now,
            ),
        )
        return id
    }

    suspend fun renameCollection(id: String, name: String) {
        val current = db.collections().get(id) ?: return
        if (current.isSystem) return
        db.collections().update(current.copy(name = name.trim().take(NAME_MAX), updatedAt = System.currentTimeMillis()))
    }

    /** Changes name, colour and icon of a collection in one go. The system "Unsorted" collection stays as it is. */
    suspend fun updateCollection(id: String, name: String, color: Int, icon: String) {
        val current = db.collections().get(id) ?: return
        if (current.isSystem) return
        db.collections().update(
            current.copy(name = name.trim().take(NAME_MAX), color = color, icon = icon, updatedAt = System.currentTimeMillis()),
        )
    }

    /** The saves of a collection as they are right now. */
    suspend fun itemsOnce(collectionId: String): List<ItemEntity> = db.items().observeInCollection(collectionId).first()

    suspend fun deleteCollection(id: String) {
        // Rows cascade away with the collection; the copied files have to be removed by hand.
        val itemIds = db.items().idsIn(id)
        db.collections().deleteUserCollection(id)
        itemIds.forEach(files::delete)
    }

    /** Saves a web link and fetches its title and preview in the background. */
    suspend fun addLink(url: String, collectionId: String = UNSORTED_ID, pinned: Boolean = false): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        db.items().insert(
            ItemEntity(
                id = id,
                kind = ItemKind.LINK,
                url = url,
                title = url,
                collectionId = collectionId,
                isPinned = pinned,
                pinnedAt = if (pinned) now else null,
                createdAt = now,
                updatedAt = now,
            ),
        )
        scope.launch { refreshMetadata(id) }
        return id
    }

    /**
     * Copies a shared file into app storage and saves it. Must run while the share sheet is alive,
     * because the read permission on the content URI ends with it.
     */
    suspend fun addFile(file: SharedFile, collectionId: String = UNSORTED_ID, pinned: Boolean = false): String {
        val id = UUID.randomUUID().toString()
        val stored = try {
            files.import(file, id)
        } catch (e: Exception) {
            files.delete(id)
            throw e
        }
        val now = System.currentTimeMillis()
        db.items().insert(
            ItemEntity(
                id = id,
                kind = stored.kind,
                url = null,
                filePath = stored.path,
                mime = stored.mime,
                size = stored.size,
                title = stored.name,
                thumbnailLocal = stored.thumbnailPath,
                collectionId = collectionId,
                isPinned = pinned,
                pinnedAt = if (pinned) now else null,
                createdAt = now,
                updatedAt = now,
            ),
        )
        return id
    }

    fun fileUri(path: String) = files.uriFor(path)

    /** Saves shared text that contains no link as a note-like item. */
    suspend fun addText(text: String, collectionId: String = UNSORTED_ID, pinned: Boolean = false): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val clean = text.trim()
        db.items().insert(
            ItemEntity(
                id = id,
                kind = ItemKind.TEXT,
                url = null,
                title = clean.lineSequence().first().take(80),
                description = clean,
                collectionId = collectionId,
                isPinned = pinned,
                pinnedAt = if (pinned) now else null,
                createdAt = now,
                updatedAt = now,
            ),
        )
        return id
    }

    /**
     * Fetches page metadata for a link. A title the user edited is kept unless [force] is set
     * (the Refresh button); an empty result never erases what is already stored.
     */
    suspend fun refreshMetadata(id: String, force: Boolean = false): Boolean {
        val item = db.items().get(id) ?: return false
        val url = item.url ?: return false
        val found = metadata.fetch(url) ?: return false
        val titleIsPlaceholder = item.title.isBlank() || item.title == url || MetadataFetcher.isGenericTitle(item.title)
        // The picture is saved on the phone: sites often hand out addresses that expire.
        val localPreview = found.imageUrl
            ?.takeIf { force || item.thumbnailLocal == null || item.thumbnailUrl != found.imageUrl }
            ?.let { files.downloadPreview(id, it) }
        db.items().update(
            item.copy(
                title = if (titleIsPlaceholder || force) found.title ?: item.title else item.title,
                description = found.description ?: item.description,
                thumbnailUrl = found.imageUrl ?: item.thumbnailUrl,
                thumbnailLocal = localPreview ?: item.thumbnailLocal,
                favicon = found.faviconUrl ?: item.favicon,
                siteName = found.siteName ?: item.siteName,
                author = found.author ?: item.author,
                mime = if (found.isVideo) MIME_VIDEO_LINK else item.mime,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return true
    }

    /** Retries metadata for links saved while offline or interrupted. Called at app start. */
    suspend fun refreshMissingMetadata() {
        (db.items().linksWithoutMetadata() + db.items().linksWithoutPreview()).distinctBy { it.id }.forEach { refreshMetadata(it.id) }
        repairInstagramPreviews()
    }

    /**
     * One-time repair: some Instagram previews were altered by a picture clean-up that has since been removed.
     * They are downloaded again from the address stored with each save (or from the page, if it has expired).
     */
    private suspend fun repairInstagramPreviews() {
        if (preferences.getBoolean(REPAIR_KEY, false)) return
        db.items().videoCdnPreviews().forEach { item ->
            val url = item.thumbnailUrl ?: return@forEach
            val fresh = files.downloadPreview(item.id, url)
            if (fresh != null) db.items().update(item.copy(thumbnailLocal = fresh)) else refreshMetadata(item.id)
        }
        preferences.edit().putBoolean(REPAIR_KEY, true).apply()
    }

    val itemCount: Flow<Int> = db.items().observeCount()
    val userCollectionCount: Flow<Int> = db.collections().observeUserCollectionCount()

    /** Removes every saved item, collection and tag, plus the copied files, and recreates "Unsorted". */
    suspend fun deleteAllData() {
        withContext(Dispatchers.IO) {
            db.clearAllTables()
            files.deleteAll()
        }
        ensureUnsorted()
    }

    // --- data kept ready ---
    // These follow the database from the moment the app starts, so a screen opened with a tap can begin with the data
    // already in hand instead of showing an empty screen until its own first read comes back.
    private val itemsCache: StateFlow<List<ItemEntity>?> = db.items().observeAll().stateIn(scope, SharingStarted.Eagerly, null)
    private val topLevelCache: StateFlow<List<CollectionWithCount>?> = db.collections().observeTopLevel().stateIn(scope, SharingStarted.Eagerly, null)
    private val collectionsCache: StateFlow<List<CollectionEntity>?> = db.collections().observeAllByRecentChange().stateIn(scope, SharingStarted.Eagerly, null)

    val itemsSnapshot: List<ItemEntity>? get() = itemsCache.value
    val topLevelSnapshot: List<CollectionWithCount>? get() = topLevelCache.value
    val collectionsSnapshot: List<CollectionEntity>? get() = collectionsCache.value

    // --- collections ---
    val allCollections: Flow<List<CollectionEntity>> = db.collections().observeAll()
    val collectionsByRecentChange: Flow<List<CollectionEntity>> = db.collections().observeAllByRecentChange()
    fun collection(id: String): Flow<CollectionWithCount?> = db.collections().observeOne(id)
    fun subCollectionCount(id: String): Flow<Int> = db.collections().observeSubCount(id)

    // --- items ---
    fun itemsIn(collectionId: String): Flow<List<ItemEntity>> = db.items().observeInCollection(collectionId)
    fun item(id: String): Flow<ItemEntity?> = db.items().observe(id)
    suspend fun deleteItem(id: String) {
        db.items().delete(id)
        files.delete(id)
    }
    suspend fun markReviewed(id: String) = db.items().markReviewed(id)
    suspend fun moveItem(id: String, collectionId: String) =
        db.items().move(id, collectionId, System.currentTimeMillis())

    suspend fun setPinned(id: String, pinned: Boolean) {
        val now = System.currentTimeMillis()
        db.items().setPinned(id, pinned, if (pinned) now else null, now)
    }

    suspend fun setTitle(id: String, title: String) =
        db.items().setTitle(id, title.trim(), System.currentTimeMillis())

    suspend fun setNotes(id: String, notes: String) =
        db.items().setNotes(id, notes.ifBlank { null }, System.currentTimeMillis())

    // --- tags ---
    val allTags: Flow<List<TagEntity>> = db.tags().observeAll()
    val tagsWithCount: Flow<List<TagWithCount>> = db.tags().observeWithCount()
    val itemTagNames: Flow<List<ItemTagName>> = db.tags().observeItemTags()
    val allItems: Flow<List<ItemEntity>> = db.items().observeAll()
    fun tagsFor(itemId: String): Flow<List<TagEntity>> = db.tags().observeForItem(itemId)

    /** Attaches a tag by name, creating it on first use (names are unique, case-insensitive). */
    suspend fun addTag(itemId: String, name: String) {
        val clean = name.trim().removePrefix("#").trim()
        if (clean.isEmpty()) return
        val tag = db.tags().findByName(clean)
            ?: TagEntity(UUID.randomUUID().toString(), clean.take(TAG_MAX)).also { db.tags().insert(it) }
        db.tags().link(ItemTagCrossRef(itemId, tag.id))
    }

    suspend fun removeTag(itemId: String, tagId: String) = db.tags().unlink(itemId, tagId)

    /** How many saves carry this tag. */
    suspend fun tagUsage(tagId: String): Int = db.tags().usageCount(tagId)

    /** Deletes the tag everywhere. */
    suspend fun deleteTag(tagId: String) = db.tags().delete(tagId)

    companion object {
        const val TAG_MAX = 30
        private const val REPAIR_KEY = "repair_instagram_previews_1"
        /** Marker stored in ItemEntity.mime for web links that point to a video page. */
        const val MIME_VIDEO_LINK = "video/link"
        const val UNSORTED_ID = "unsorted"
        const val UNSORTED_COLOR = 0xFF9A9A9A.toInt()
        const val NAME_MAX = 40
    }
}
