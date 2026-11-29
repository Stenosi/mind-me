package com.saveforlater.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

class Converters {
    @TypeConverter
    fun kindToString(kind: ItemKind): String = kind.name

    @TypeConverter
    fun stringToKind(value: String): ItemKind =
        runCatching { ItemKind.valueOf(value) }.getOrDefault(ItemKind.FILE)
}

@Dao
interface CollectionDao {
    @Query(
        """
        SELECT c.*,
               (SELECT COUNT(*) FROM items i WHERE i.collection_id = c.id) AS itemCount,
               (SELECT COUNT(*) FROM items i WHERE i.collection_id = c.id AND i.is_pending = 1) AS pendingCount,
               (SELECT MAX(i.created_at) FROM items i WHERE i.collection_id = c.id) AS lastSavedAt
        FROM collections c
        WHERE c.parent_id IS NULL
        """,
    )
    fun observeTopLevel(): Flow<List<CollectionWithCount>>

    @Query("SELECT * FROM collections WHERE id = :id")
    suspend fun get(id: String): CollectionEntity?

    @Query(
        """
        SELECT c.*,
               (SELECT COUNT(*) FROM items i WHERE i.collection_id = c.id) AS itemCount,
               (SELECT COUNT(*) FROM items i WHERE i.collection_id = c.id AND i.is_pending = 1) AS pendingCount,
               (SELECT MAX(i.created_at) FROM items i WHERE i.collection_id = c.id) AS lastSavedAt
        FROM collections c WHERE c.id = :id
        """,
    )
    fun observeOne(id: String): Flow<CollectionWithCount?>

    @Query("SELECT COUNT(*) FROM collections WHERE parent_id = :id")
    fun observeSubCount(id: String): Flow<Int>

    /** Every collection, "Unsorted" first, for the move-to picker. */
    @Query("SELECT * FROM collections ORDER BY is_system DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<CollectionEntity>>

    /** "Unsorted" first, then the rest by their latest save, most recent first (empty ones last, by name). */
    @Query(
        """
        SELECT * FROM collections
        ORDER BY is_system DESC,
                 COALESCE((SELECT MAX(i.created_at) FROM items i WHERE i.collection_id = collections.id), 0) DESC,
                 name COLLATE NOCASE
        """,
    )
    fun observeAllByRecentChange(): Flow<List<CollectionEntity>>

    @Query("UPDATE collections SET is_pinned = :pinned, updated_at = :now WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean, now: Long)

    @Query("UPDATE collections SET name = :name WHERE id = :id AND is_system = 1")
    suspend fun renameSystem(id: String, name: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(collection: CollectionEntity): Long

    @Update
    suspend fun update(collection: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :id AND is_system = 0")
    suspend fun deleteUserCollection(id: String)

    @Query("SELECT * FROM collections")
    suspend fun allOnce(): List<CollectionEntity>

    @Query("SELECT COUNT(*) FROM collections WHERE is_system = 0")
    fun observeUserCollectionCount(): Flow<Int>
}

@Dao
interface ItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ItemEntity)

    @Query("SELECT * FROM items WHERE collection_id = :collectionId ORDER BY is_pinned DESC, created_at DESC")
    fun observeInCollection(collectionId: String): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE id = :id")
    fun observe(id: String): Flow<ItemEntity?>

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COUNT(*) FROM items")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM items ORDER BY created_at DESC")
    fun observeAll(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items")
    suspend fun allOnce(): List<ItemEntity>

    @Query("SELECT id FROM items WHERE collection_id = :collectionId")
    suspend fun idsIn(collectionId: String): List<String>

    @Query("UPDATE items SET is_pending = 0 WHERE id = :id AND is_pending = 1")
    suspend fun markReviewed(id: String)

    @Query("UPDATE items SET collection_id = :collectionId, updated_at = :now WHERE id = :id")
    suspend fun move(id: String, collectionId: String, now: Long)

    @Query("UPDATE items SET is_pinned = :pinned, pinned_at = :pinnedAt, updated_at = :now WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean, pinnedAt: Long?, now: Long)

    @Query("UPDATE items SET title = :title, updated_at = :now WHERE id = :id")
    suspend fun setTitle(id: String, title: String, now: Long)

    @Query("UPDATE items SET notes = :notes, updated_at = :now WHERE id = :id")
    suspend fun setNotes(id: String, notes: String?, now: Long)

    /** Sets where this device keeps the save's file, without counting as a change of the save. */
    @Query("UPDATE items SET file_path = :path WHERE id = :id")
    suspend fun setFilePath(id: String, path: String?)

    @Query("UPDATE items SET thumbnail_local = :path WHERE id = :id")
    suspend fun setThumbnailLocal(id: String, path: String?)

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun get(id: String): ItemEntity?

    /** Links whose title is still just the URL: metadata was never fetched (offline, killed, ...). */
    @Query("SELECT * FROM items WHERE kind = 'LINK' AND url IS NOT NULL AND title = url")
    suspend fun linksWithoutMetadata(): List<ItemEntity>

    /** Links from sites we can now read in detail that still have no preview picture. */
    @Query(
        """
        SELECT * FROM items WHERE kind = 'LINK' AND url IS NOT NULL
          AND thumbnail_local IS NULL AND thumbnail_url IS NULL
          AND (url LIKE '%tiktok.com%' OR url LIKE '%youtube.com%' OR url LIKE '%youtu.be%' OR url LIKE '%vimeo.com%')
        """,
    )
    suspend fun linksWithoutPreview(): List<ItemEntity>

    /** Saved previews that came from Instagram's or Facebook's picture servers. */
    @Query("SELECT * FROM items WHERE thumbnail_local IS NOT NULL AND (thumbnail_url LIKE '%cdninstagram.com%' OR thumbnail_url LIKE '%fbcdn.net%')")
    suspend fun videoCdnPreviews(): List<ItemEntity>

    @Update
    suspend fun update(item: ItemEntity)
}

@Dao
interface TagDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<TagEntity>>

    @Query(
        """
        SELECT t.*, (SELECT COUNT(*) FROM item_tags it WHERE it.tag_id = t.id) AS count
        FROM tags t ORDER BY t.name COLLATE NOCASE
        """,
    )
    fun observeWithCount(): Flow<List<TagWithCount>>

    @Query("SELECT it.item_id AS item_id, t.id AS tag_id, t.name AS tag_name FROM item_tags it JOIN tags t ON t.id = it.tag_id")
    fun observeItemTags(): Flow<List<ItemTagName>>

    @Query(
        """
        SELECT t.* FROM tags t JOIN item_tags it ON it.tag_id = t.id
        WHERE it.item_id = :itemId ORDER BY t.name COLLATE NOCASE
        """,
    )
    fun observeForItem(itemId: String): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun link(ref: ItemTagCrossRef)

    @Query("DELETE FROM item_tags WHERE item_id = :itemId AND tag_id = :tagId")
    suspend fun unlink(itemId: String, tagId: String)

    @Query("SELECT * FROM item_tags")
    suspend fun allLinks(): List<ItemTagCrossRef>

    @Query("SELECT * FROM tags")
    suspend fun allOnce(): List<TagEntity>

    @Update
    suspend fun update(tag: TagEntity)

    @Query("SELECT COUNT(*) FROM item_tags WHERE tag_id = :tagId")
    suspend fun usageCount(tagId: String): Int

    /** Removes the tag itself; the foreign key also detaches it from every save. */
    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun delete(tagId: String)
}

@Database(
    entities = [CollectionEntity::class, ItemEntity::class, TagEntity::class, ItemTagCrossRef::class, SyncMetaEntity::class],
    version = 5,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun collections(): CollectionDao
    abstract fun items(): ItemDao
    abstract fun tags(): TagDao
    abstract fun syncMeta(): SyncMetaDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "saveforlater.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()

        /** Version 2 adds the author of a link (video or post). Existing rows keep everything they had. */
        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE items ADD COLUMN author TEXT")
            }
        }

        /** Version 5 adds the length of a video or sound. It starts empty and is filled in later. */
        private val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE items ADD COLUMN duration_ms INTEGER")
            }
        }

        /** Version 4 adds the "private" switch of a collection. Every existing collection starts as not private. */
        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE collections ADD COLUMN is_private INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Version 3 adds the table where changes are recorded for the cloud sync. Nothing existing is touched. */
        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS sync_meta (entity TEXT NOT NULL, key TEXT NOT NULL, deleted INTEGER NOT NULL, " +
                        "rev INTEGER NOT NULL, device TEXT NOT NULL, field_revs TEXT NOT NULL, dirty INTEGER NOT NULL, PRIMARY KEY(entity, key))",
                )
            }
        }
    }
}
