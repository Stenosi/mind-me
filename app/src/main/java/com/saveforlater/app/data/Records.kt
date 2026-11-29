package com.saveforlater.app.data

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * The plain-JSON form of every record, shared by the backup file and the cloud sync. Paths of local files are written
 * relative to the app's files folder, so they mean the same on any device.
 */
class Records(private val filesDir: File) {

    fun rel(path: String?): String? = path?.let { File(it).relativeToOrNull(filesDir)?.invariantSeparatorsPath ?: it }
    fun abs(path: String?): String? = path?.let { if (File(it).isAbsolute) it else File(filesDir, it).absolutePath }

    fun collectionToJson(c: CollectionEntity) = JSONObject()
        .put("id", c.id).put("name", c.name).put("color", c.color).put("icon", c.icon)
        .put("parentId", c.parentId ?: JSONObject.NULL).put("isPinned", c.isPinned).put("isPrivate", c.isPrivate).put("isSystem", c.isSystem)
        .put("sortOrder", c.sortOrder).put("createdAt", c.createdAt).put("updatedAt", c.updatedAt)

    fun collectionFromJson(o: JSONObject) = CollectionEntity(
        id = o.getString("id"), name = o.getString("name"), color = o.getInt("color"), icon = o.getString("icon"),
        parentId = o.optStringOrNull("parentId"), isPinned = o.optBoolean("isPinned"), isPrivate = o.optBoolean("isPrivate"), isSystem = o.optBoolean("isSystem"),
        sortOrder = o.optInt("sortOrder"), createdAt = o.getLong("createdAt"), updatedAt = o.getLong("updatedAt"),
    )

    fun itemToJson(i: ItemEntity) = JSONObject()
        .put("id", i.id).put("kind", i.kind.name).put("url", i.url ?: JSONObject.NULL)
        .put("filePath", rel(i.filePath) ?: JSONObject.NULL).put("mime", i.mime ?: JSONObject.NULL)
        .put("size", i.size ?: JSONObject.NULL).put("title", i.title).put("description", i.description ?: JSONObject.NULL)
        .put("thumbnailUrl", i.thumbnailUrl ?: JSONObject.NULL).put("thumbnailLocal", rel(i.thumbnailLocal) ?: JSONObject.NULL)
        .put("favicon", i.favicon ?: JSONObject.NULL).put("siteName", i.siteName ?: JSONObject.NULL)
        .put("author", i.author ?: JSONObject.NULL).put("notes", i.notes ?: JSONObject.NULL)
        .put("durationMs", i.durationMs ?: JSONObject.NULL)
        .put("collectionId", i.collectionId).put("isPinned", i.isPinned).put("pinnedAt", i.pinnedAt ?: JSONObject.NULL)
        .put("isOpen", i.isOpen).put("isPending", i.isPending).put("createdAt", i.createdAt).put("updatedAt", i.updatedAt)

    fun itemFromJson(o: JSONObject) = ItemEntity(
        id = o.getString("id"),
        kind = runCatching { ItemKind.valueOf(o.getString("kind")) }.getOrDefault(ItemKind.FILE),
        url = o.optStringOrNull("url"),
        filePath = abs(o.optStringOrNull("filePath")),
        mime = o.optStringOrNull("mime"),
        size = if (o.isNull("size")) null else o.optLong("size"),
        title = o.optString("title"),
        description = o.optStringOrNull("description"),
        thumbnailUrl = o.optStringOrNull("thumbnailUrl"),
        thumbnailLocal = abs(o.optStringOrNull("thumbnailLocal")),
        favicon = o.optStringOrNull("favicon"),
        siteName = o.optStringOrNull("siteName"),
        author = o.optStringOrNull("author"),
        notes = o.optStringOrNull("notes"),
        durationMs = if (o.isNull("durationMs")) null else o.optLong("durationMs"),
        collectionId = o.getString("collectionId"),
        isPinned = o.optBoolean("isPinned"),
        pinnedAt = if (o.isNull("pinnedAt")) null else o.optLong("pinnedAt"),
        isOpen = o.optBoolean("isOpen"),
        isPending = o.optBoolean("isPending"),
        createdAt = o.getLong("createdAt"),
        updatedAt = o.getLong("updatedAt"),
    )

    fun tagToJson(t: TagEntity) = JSONObject().put("id", t.id).put("name", t.name).put("color", t.color ?: JSONObject.NULL)

    fun tagFromJson(o: JSONObject) =
        TagEntity(o.getString("id"), o.getString("name"), if (o.isNull("color")) null else o.optInt("color"))
}

internal fun JSONObject.optStringOrNull(key: String): String? = if (isNull(key) || !has(key)) null else optString(key)

internal inline fun JSONArray.forEachObject(block: (JSONObject) -> Unit) {
    for (i in 0 until length()) block(getJSONObject(i))
}
