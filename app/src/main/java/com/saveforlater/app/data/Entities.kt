package com.saveforlater.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** What a saved item is. Stored by name so new kinds can be added without a migration. */
enum class ItemKind { LINK, IMAGE, VIDEO, PDF, DOCUMENT, AUDIO, TEXT, FILE }

@Entity(tableName = "collections", indices = [Index("parent_id")])
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** ARGB colour as produced by Color.toArgb(). */
    val color: Int,
    /** Key into the icon catalogue, see IconCatalog. */
    val icon: String,
    @ColumnInfo(name = "parent_id") val parentId: String? = null,
    @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
    /** A private collection asks for the fingerprint or screen lock to be opened (unless the whole app is locked already). */
    @ColumnInfo(name = "is_private") val isPrivate: Boolean = false,
    @ColumnInfo(name = "is_system") val isSystem: Boolean = false,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collection_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("collection_id"),
        Index(value = ["collection_id", "created_at"]),
        Index(value = ["collection_id", "is_pinned"]),
    ],
)
data class ItemEntity(
    @PrimaryKey val id: String,
    val kind: ItemKind,
    /** Source URL for links; null for files copied into app storage. */
    val url: String?,
    @ColumnInfo(name = "file_path") val filePath: String? = null,
    val mime: String? = null,
    val size: Long? = null,
    val title: String = "",
    val description: String? = null,
    @ColumnInfo(name = "thumbnail_url") val thumbnailUrl: String? = null,
    @ColumnInfo(name = "thumbnail_local") val thumbnailLocal: String? = null,
    val favicon: String? = null,
    @ColumnInfo(name = "site_name") val siteName: String? = null,
    /** Who made the video or post (for example "@name"), when the site tells us. */
    val author: String? = null,
    val notes: String? = null,
    @ColumnInfo(name = "collection_id") val collectionId: String,
    @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
    @ColumnInfo(name = "pinned_at") val pinnedAt: Long? = null,
    /** Length of a video or sound, when it is known. */
    @ColumnInfo(name = "duration_ms") val durationMs: Long? = null,
    @ColumnInfo(name = "is_open") val isOpen: Boolean = false,
    /** True until the user has reviewed the save (drives the NEW badge and reminders). */
    @ColumnInfo(name = "is_pending") val isPending: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "tags", indices = [Index(value = ["name"], unique = true)])
data class TagEntity(
    @PrimaryKey val id: String,
    val name: String,
    val color: Int? = null,
)

@Entity(
    tableName = "item_tags",
    primaryKeys = ["item_id", "tag_id"],
    foreignKeys = [
        ForeignKey(ItemEntity::class, ["id"], ["item_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(TagEntity::class, ["id"], ["tag_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("tag_id")],
)
data class ItemTagCrossRef(
    @ColumnInfo(name = "item_id") val itemId: String,
    @ColumnInfo(name = "tag_id") val tagId: String,
)

data class CollectionWithCount(
    @Embedded val collection: CollectionEntity,
    val itemCount: Int,
    val pendingCount: Int,
    /** Newest save in the collection, or null when it is empty. */
    val lastSavedAt: Long?,
)

/** A tag with the number of saves that carry it. */
data class TagWithCount(
    @Embedded val tag: TagEntity,
    val count: Int,
)

/** One tag attached to one save, for searching saves by their tags. */
data class ItemTagName(
    @ColumnInfo(name = "item_id") val itemId: String,
    @ColumnInfo(name = "tag_id") val tagId: String,
    @ColumnInfo(name = "tag_name") val tagName: String,
)
