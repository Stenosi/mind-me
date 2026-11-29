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
    private val sync: SyncTracker,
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
        sync.touch(SyncTracker.COLLECTION, id, SyncTracker.COLLECTION_FIELDS)
        return id
    }

    suspend fun renameCollection(id: String, name: String) {
        val current = db.collections().get(id) ?: return
        if (current.isSystem) return
        db.collections().update(current.copy(name = name.trim().take(NAME_MAX), updatedAt = System.currentTimeMillis()))
        sync.touch(SyncTracker.COLLECTION, id, listOf("name"))
    }

    /** Changes name, colour and icon of a collection in one go. The system "Unsorted" collection stays as it is. */
    suspend fun updateCollection(id: String, name: String, color: Int, icon: String, isPrivate: Boolean) {
        val current = db.collections().get(id) ?: return
        if (current.isSystem) return
        db.collections().update(
            current.copy(name = name.trim().take(NAME_MAX), color = color, icon = icon, isPrivate = isPrivate, updatedAt = System.currentTimeMillis()),
        )
        sync.touch(SyncTracker.COLLECTION, id, listOf("name", "color", "icon", "isPrivate"))
    }

    /** The saves of a collection as they are right now. */
    suspend fun itemsOnce(collectionId: String): List<ItemEntity> = db.items().observeInCollection(collectionId).first()

    suspend fun deleteCollection(id: String) {
        // Rows cascade away with the collection; the copied files have to be removed by hand.
        val itemIds = db.items().idsIn(id)
        db.collections().deleteUserCollection(id)
        itemIds.forEach(files::delete)
        sync.delete(SyncTracker.COLLECTION, id)
        itemIds.forEach { sync.delete(SyncTracker.ITEM, it) }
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
        sync.touch(SyncTracker.ITEM, id, SyncTracker.ITEM_FIELDS)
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
                durationMs = if (stored.kind == ItemKind.VIDEO || stored.kind == ItemKind.AUDIO) fileDurationMs(stored.path) else null,
                collectionId = collectionId,
                isPinned = pinned,
                pinnedAt = if (pinned) now else null,
                createdAt = now,
                updatedAt = now,
            ),
        )
        sync.touch(SyncTracker.ITEM, id, SyncTracker.ITEM_FIELDS)
        return id
    }

    fun fileUri(path: String) = files.uriFor(path)

    /**
     * Keeps a picture of a 3D model as its preview, shown in lists and widgets and sent to the cloud. The picture the
     * app takes by itself never takes the place of one already there; one the user [chosen] does.
     */
    suspend fun saveModelPreview(id: String, picture: ByteArray, chosen: Boolean = false, view: String? = null) {
        if (!chosen && db.items().get(id)?.thumbnailLocal != null) return
        val path = files.saveModelPreview(id, picture, view) ?: return
        // Read again: the save may have changed while the picture was being written.
        val item = db.items().get(id) ?: return
        db.items().update(item.copy(thumbnailLocal = path, updatedAt = System.currentTimeMillis()))
        sync.touch(SyncTracker.ITEM, id, listOf("thumbnailLocal"))
        files.dropPreview(item.thumbnailLocal, keep = listOfNotNull(item.filePath, path))
    }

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
        sync.touch(SyncTracker.ITEM, id, SyncTracker.ITEM_FIELDS)
        return id
    }

    /**
     * Fetches page metadata for a link. A title the user edited is kept, and an empty result never erases what is
     * already stored.
     */
    suspend fun refreshMetadata(id: String): Boolean {
        val item = db.items().get(id) ?: return false
        val url = item.url ?: return false
        val found = metadata.fetch(url) ?: return false
        // A saved text carries the address of the page it came from, but its words are the save: the page's title and
        // description never replace them.
        val isText = item.kind == ItemKind.TEXT
        val titleIsPlaceholder = !isText && (item.title.isBlank() || item.title == url || MetadataFetcher.isGenericTitle(item.title))
        // The picture is saved on the phone: sites often hand out addresses that expire.
        val localPreview = found.imageUrl
            ?.takeIf { item.thumbnailLocal == null || item.thumbnailUrl != found.imageUrl }
            ?.let { files.downloadPreview(id, it) }
        db.items().update(
            item.copy(
                title = if (titleIsPlaceholder) found.title ?: item.title else item.title,
                description = if (isText) item.description else found.description ?: item.description,
                thumbnailUrl = found.imageUrl ?: item.thumbnailUrl,
                thumbnailLocal = localPreview ?: item.thumbnailLocal,
                favicon = found.faviconUrl ?: item.favicon,
                siteName = found.siteName ?: item.siteName,
                author = found.author ?: item.author,
                durationMs = found.durationMs ?: item.durationMs,
                mime = if (found.isVideo) MIME_VIDEO_LINK else item.mime,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        sync.touch(SyncTracker.ITEM, id, listOf("title", "description", "thumbnailUrl", "thumbnailLocal", "favicon", "siteName", "author", "mime", "durationMs"))
        return true
    }

    /**
     * Collections that still have a colour the picker no longer offers (the old palette had 16 colours, the new one has 27)
     * get the closest of the new colours. Only the eight old colours that are gone are touched, so a colour already in the
     * new palette is never changed. Safe to run at every start: it does nothing when there is nothing to change.
     */
    suspend fun migrateCollectionColors() {
        val changes = db.collections().allOnce().filter { !it.isSystem && it.color in LEGACY_COLLECTION_COLORS }
        changes.forEach { collection ->
            db.collections().update(collection.copy(color = LEGACY_COLLECTION_COLORS.getValue(collection.color)))
            sync.touch(SyncTracker.COLLECTION, collection.id, listOf("color"))
        }
    }

    /** Retries metadata for links saved while offline or interrupted. Called at app start. */
    suspend fun refreshMissingMetadata() {
        // Links whose site we can read, but that were saved with a "consent page" title (for example YouTube Music before
        // it was understood), are tried again. Instagram and Threads are tried by [retryClosedSites], a few at a time.
        val readableHosts = listOf("youtube.com", "youtu.be", "tiktok.com", "vimeo.com")
        val genericOnReadableSite = db.items().allOnce().filter { item ->
            item.kind == ItemKind.LINK && MetadataFetcher.isGenericTitle(item.title) &&
                readableHosts.any { item.url?.contains(it, ignoreCase = true) == true }
        }
        (db.items().linksWithoutMetadata() + db.items().linksWithoutPreview() + genericOnReadableSite).distinctBy { it.id }.forEach { refreshMetadata(it.id) }
        repairInstagramPreviews()
        retryClosedSites()
    }

    /**
     * Fills in the length of saves that do not have it yet (those made before the app kept it, or on another device).
     * Files are read on the spot; links are asked a few per start, one after the other, and each only once.
     */
    suspend fun fillMissingDurations() {
        val missing = db.items().allOnce().filter { it.durationMs == null }
        withContext(Dispatchers.IO) {
            missing.filter { it.filePath != null && (it.kind == ItemKind.VIDEO || it.kind == ItemKind.AUDIO) }
                .forEach { item -> fileDurationMs(item.filePath!!)?.let { saveDuration(item.id, it) } }
        }
        missing.filter { it.kind == ItemKind.LINK && it.url != null && siteTellsDuration(it.url) }
            .filterNot { preferences.getBoolean("duration_${it.id}", false) }
            .take(DURATIONS_PER_START)
            .forEach { item ->
                // Without an answer (offline, for example) it is asked again another time.
                val found = metadata.fetch(item.url!!) ?: return@forEach
                preferences.edit().putBoolean("duration_${item.id}", true).apply()
                found.durationMs?.let { saveDuration(item.id, it) }
                kotlinx.coroutines.delay(RETRY_PAUSE_MS)
            }
    }

    private suspend fun saveDuration(id: String, millis: Long) {
        val current = db.items().get(id) ?: return
        db.items().update(current.copy(durationMs = millis, updatedAt = System.currentTimeMillis()))
        sync.touch(SyncTracker.ITEM, id, listOf("durationMs"))
    }

    /**
     * Instagram and Threads sometimes show their login page instead of the post, and sometimes the real page, so
     * the saves that came out empty are asked again, politely: a few per start, hours apart, a handful of times each.
     * The app always introduces itself as itself.
     */
    private suspend fun retryClosedSites() {
        val now = System.currentTimeMillis()
        val hosts = listOf("instagram.com", "threads.net", "threads.com")
        val candidates = db.items().allOnce().filter { item ->
            item.kind == ItemKind.LINK && item.thumbnailLocal == null && item.thumbnailUrl == null &&
                hosts.any { item.url?.contains(it, ignoreCase = true) == true }
        }
        var tried = 0
        for (item in candidates) {
            if (tried >= RETRY_PER_START) break
            val key = "retry_${item.id}"
            val saved = preferences.getString(key, null)?.split(",")
            val count = saved?.getOrNull(0)?.toIntOrNull() ?: 0
            val last = saved?.getOrNull(1)?.toLongOrNull() ?: 0L
            if (count >= RETRY_MAX || now - last < RETRY_GAP_MS) continue
            tried++
            preferences.edit().putString(key, "${count + 1},$now").apply()
            refreshMetadata(item.id)
            kotlinx.coroutines.delay(RETRY_PAUSE_MS)
        }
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
            sync.clear()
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
        sync.delete(SyncTracker.ITEM, id)
    }

    suspend fun markReviewed(id: String) {
        val wasPending = db.items().get(id)?.isPending == true
        db.items().markReviewed(id)
        if (wasPending) sync.touch(SyncTracker.ITEM, id, listOf("isPending"))
    }

    suspend fun moveItem(id: String, collectionId: String) {
        db.items().move(id, collectionId, System.currentTimeMillis())
        sync.touch(SyncTracker.ITEM, id, listOf("collectionId"))
    }

    /** Pinned collections stay at the top of the home screen, whatever the sort order. */
    suspend fun setCollectionPinned(id: String, pinned: Boolean) {
        db.collections().setPinned(id, pinned, System.currentTimeMillis())
        sync.touch(SyncTracker.COLLECTION, id, listOf("isPinned"))
    }

    suspend fun setPinned(id: String, pinned: Boolean) {
        val now = System.currentTimeMillis()
        db.items().setPinned(id, pinned, if (pinned) now else null, now)
        sync.touch(SyncTracker.ITEM, id, listOf("isPinned", "pinnedAt"))
    }

    suspend fun setTitle(id: String, title: String) {
        db.items().setTitle(id, title.trim(), System.currentTimeMillis())
        sync.touch(SyncTracker.ITEM, id, listOf("title"))
    }

    suspend fun setNotes(id: String, notes: String) {
        db.items().setNotes(id, notes.ifBlank { null }, System.currentTimeMillis())
        sync.touch(SyncTracker.ITEM, id, listOf("notes"))
    }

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
            ?: TagEntity(UUID.randomUUID().toString(), clean.take(TAG_MAX)).also {
                db.tags().insert(it)
                sync.touch(SyncTracker.TAG, it.id, SyncTracker.TAG_FIELDS)
            }
        db.tags().link(ItemTagCrossRef(itemId, tag.id))
        sync.touch(SyncTracker.ITEM_TAG, SyncTracker.itemTagKey(itemId, tag.id), listOf("exists"))
    }

    suspend fun removeTag(itemId: String, tagId: String) {
        db.tags().unlink(itemId, tagId)
        sync.delete(SyncTracker.ITEM_TAG, SyncTracker.itemTagKey(itemId, tagId))
    }

    /** Gives the tags named in [add] to every save in [itemIds] and takes the tags in [removeIds] away from them. */
    suspend fun applyTags(itemIds: Collection<String>, add: List<String>, removeIds: List<String>) {
        val linked = db.tags().allLinks().map { it.itemId to it.tagId }.toSet()
        for (name in add) {
            val clean = name.trim().removePrefix("#").trim()
            val existing = db.tags().findByName(clean)
            // Saves that already have the tag are left alone, so nothing is sent to the cloud for them.
            itemIds.filter { existing == null || (it to existing.id) !in linked }.forEach { addTag(it, clean) }
        }
        for (tagId in removeIds) {
            itemIds.filter { (it to tagId) in linked }.forEach { removeTag(it, tagId) }
        }
    }

    /** How many saves carry this tag. */
    suspend fun tagUsage(tagId: String): Int = db.tags().usageCount(tagId)

    /** Deletes the tag everywhere. */
    suspend fun deleteTag(tagId: String) {
        db.tags().delete(tagId)
        sync.delete(SyncTracker.TAG, tagId)
    }

    companion object {
        const val TAG_MAX = 30
        private const val DURATIONS_PER_START = 15
        private const val REPAIR_KEY = "repair_instagram_previews_1"

        /** At most this many Instagram/Threads saves are asked again at each start. */
        private const val RETRY_PER_START = 5

        /** Each save is asked again at most this many times, at least this long apart. */
        private const val RETRY_MAX = 5
        private const val RETRY_GAP_MS = 6L * 60 * 60 * 1000
        private const val RETRY_PAUSE_MS = 1_500L
        /** Marker stored in ItemEntity.mime for web links that point to a video page. */
        const val MIME_VIDEO_LINK = "video/link"
        const val UNSORTED_ID = "unsorted"

        /** Old collection colour (ARGB) -> the colour it becomes. Beige, light grey, slate, orchid, brown, near black, coral, indigo. */
        private val LEGACY_COLLECTION_COLORS: Map<Int, Int> = mapOf(
            0xFFF2DEB0.toInt() to 0xFFFFE79A.toInt(), // beige -> Crema
            0xFFC9C9C9.toInt() to 0xFFDDDFE4.toInt(), // light grey -> Perla
            0xFF7A93B0.toInt() to 0xFF8B93A1.toInt(), // slate -> Ardesia
            0xFFD07BBF.toInt() to 0xFFB07FFF.toInt(), // orchid -> Viola
            0xFFB07D52.toInt() to 0xFFB7820F.toInt(), // brown -> Ocra
            0xFF1A1A1A.toInt() to 0xFF24272D.toInt(), // near black -> Grafite
            0xFFFF6B6B.toInt() to 0xFFFF5C5C.toInt(), // coral -> Rosso
            0xFF6C63FF.toInt() to 0xFF4A90E2.toInt(), // indigo -> Blu
        )
        const val UNSORTED_COLOR = 0xFF9A9A9A.toInt()
        const val NAME_MAX = 40
    }
}
