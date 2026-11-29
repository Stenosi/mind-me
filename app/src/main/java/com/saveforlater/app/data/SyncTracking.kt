package com.saveforlater.app.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import java.util.UUID
import org.json.JSONObject

/**
 * What the sync needs to know about one record (a collection, a save, a tag, or the link between a save and a tag):
 * when each of its fields last changed, whether it was deleted, and whether the change has been sent yet.
 *
 * Times are a hybrid logical clock (see [SyncTracker.nextClock]): they follow the phone's clock but always go up,
 * so two changes from the same device are never mixed up and the order between devices does not depend on
 * whose clock is right.
 */
@Entity(tableName = "sync_meta", primaryKeys = ["entity", "key"])
data class SyncMetaEntity(
    /** One of [SyncTracker.COLLECTION], [SyncTracker.ITEM], [SyncTracker.TAG], [SyncTracker.ITEM_TAG]. */
    val entity: String,
    /** The record's id; for a link between a save and a tag, "<save id>|<tag id>". */
    val key: String,
    /** A deleted record stays here as a small marker, so other devices learn to delete it too. */
    val deleted: Boolean = false,
    /** The newest change to any field of the record. */
    val rev: Long,
    /** The device that made that change. */
    val device: String,
    /** JSON object: field name to the clock of its last change. */
    @ColumnInfo(name = "field_revs") val fieldRevs: String = "{}",
    /** True while there is a change not yet sent to the cloud. */
    val dirty: Boolean = true,
)

@Dao
interface SyncMetaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(meta: SyncMetaEntity)

    @Query("SELECT * FROM sync_meta WHERE entity = :entity AND key = :key")
    suspend fun get(entity: String, key: String): SyncMetaEntity?

    @Query("SELECT * FROM sync_meta WHERE dirty = 1")
    suspend fun dirty(): List<SyncMetaEntity>

    @Query("SELECT COUNT(*) FROM sync_meta WHERE dirty = 1")
    suspend fun dirtyCount(): Int

    @Query("SELECT COUNT(*) FROM sync_meta WHERE entity = :entity")
    suspend fun count(entity: String): Int

    @Query("SELECT key FROM sync_meta WHERE entity = :entity")
    suspend fun keys(entity: String): List<String>

    @Query("DELETE FROM sync_meta")
    suspend fun clear()
}

/**
 * Records every change to the library for the cloud sync: [touch] for a changed record and its fields, [delete] for a
 * removed one. It sends nothing anywhere by itself.
 */
class SyncTracker(context: Context, private val db: AppDatabase) {

    private val prefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)

    /** Identifies this installation among the devices that share the library. */
    val deviceId: String = prefs.getString(KEY_DEVICE, null)
        ?: UUID.randomUUID().toString().also { prefs.edit().putString(KEY_DEVICE, it).apply() }

    private val lock = Any()

    /** The next clock value: the phone's time in milliseconds, or one more than the last value if that is not later. */
    fun nextClock(seenAtLeast: Long = 0L): Long = synchronized(lock) {
        val next = maxOf(System.currentTimeMillis(), prefs.getLong(KEY_CLOCK, 0L) + 1, seenAtLeast + 1)
        prefs.edit().putLong(KEY_CLOCK, next).apply()
        next
    }

    /** [fields] of the record changed just now. A record that was marked deleted comes back to life. */
    suspend fun touch(entity: String, key: String, fields: Collection<String>) {
        if (fields.isEmpty()) return
        val clock = nextClock()
        val old = db.syncMeta().get(entity, key)
        val revs = JSONObject(old?.fieldRevs ?: "{}")
        fields.forEach { revs.put(it, clock) }
        db.syncMeta().put(SyncMetaEntity(entity, key, deleted = false, rev = clock, device = deviceId, fieldRevs = revs.toString()))
        onLocalChange?.invoke()
    }

    /** The record was removed. */
    suspend fun delete(entity: String, key: String) {
        val clock = nextClock()
        val old = db.syncMeta().get(entity, key)
        db.syncMeta().put(SyncMetaEntity(entity, key, deleted = true, rev = clock, device = deviceId, fieldRevs = old?.fieldRevs ?: "{}"))
        onLocalChange?.invoke()
    }

    /** Called after every recorded change, so the cloud sync can start soon after. */
    @Volatile
    var onLocalChange: (() -> Unit)? = null

    /** Forgets everything (the whole library was erased on purpose). */
    suspend fun clear() = db.syncMeta().clear()

    /**
     * Gives a record that existed before tracking began (or came in some other way) a starting point: every field
     * is stamped with the time the record was last changed, and it counts as not yet sent.
     */
    suspend fun baseline() {
        val known = HashMap<String, Set<String>>()
        listOf(COLLECTION, ITEM, TAG, ITEM_TAG).forEach { known[it] = db.syncMeta().keys(it).toSet() }

        db.collections().allOnce().filter { !it.isSystem && it.id !in known.getValue(COLLECTION) }.forEach {
            stamp(COLLECTION, it.id, COLLECTION_FIELDS, it.updatedAt)
        }
        db.items().allOnce().filter { it.id !in known.getValue(ITEM) }.forEach {
            stamp(ITEM, it.id, ITEM_FIELDS, it.updatedAt)
        }
        db.tags().allOnce().filter { it.id !in known.getValue(TAG) }.forEach {
            stamp(TAG, it.id, TAG_FIELDS, 0L)
        }
        db.tags().allLinks().map { itemTagKey(it.itemId, it.tagId) }.filter { it !in known.getValue(ITEM_TAG) }.forEach {
            stamp(ITEM_TAG, it, listOf("exists"), 0L)
        }
    }

    private suspend fun stamp(entity: String, key: String, fields: List<String>, at: Long) {
        // The record's own last-change time, not "now": a device that really changed it later must still win.
        val clock = at.coerceAtLeast(1L)
        val revs = JSONObject().also { o -> fields.forEach { o.put(it, clock) } }
        db.syncMeta().put(SyncMetaEntity(entity, key, rev = clock, device = deviceId, fieldRevs = revs.toString()))
    }

    companion object {
        const val COLLECTION = "collection"
        const val ITEM = "item"
        const val TAG = "tag"
        const val ITEM_TAG = "item_tag"

        val COLLECTION_FIELDS = listOf("name", "color", "icon", "parentId", "isPinned", "isPrivate", "sortOrder")
        val ITEM_FIELDS = listOf(
            "kind", "url", "filePath", "mime", "size", "title", "description", "thumbnailUrl", "thumbnailLocal",
            "favicon", "siteName", "author", "notes", "collectionId", "isPinned", "pinnedAt", "isOpen", "isPending", "durationMs",
        )
        val TAG_FIELDS = listOf("name", "color")

        fun itemTagKey(itemId: String, tagId: String) = "$itemId|$tagId"

        private const val KEY_DEVICE = "device_id"
        private const val KEY_CLOCK = "clock"
    }
}
