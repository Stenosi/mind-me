package com.saveforlater.app.data

import android.content.Context
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** What a backup held, or what a restore did with it. */
data class BackupSummary(val collections: Int, val saves: Int, val tags: Int, val files: Int, val updated: Int = 0)

/**
 * Where the file [relative] of a backup is written, or null when its name would lead outside [itemsRoot] (a crafted
 * zip with "../" in it must never overwrite anything else of the app).
 */
internal fun backupTarget(filesDir: File, itemsRoot: File, relative: String): File? =
    File(filesDir, relative).canonicalFile.takeIf { it.path.startsWith(itemsRoot.path + File.separator) }

/**
 * A Mind Me backup is one .zip file:
 *  - `manifest.json`: the format number, when it was made, and by which app version;
 *  - `data.json`: every collection, save, tag and tag-to-save link, as plain JSON;
 *  - `files/...`: the copied files and previews, under the same folder names the app uses (`files/items/<id>/...`).
 * Paths inside `data.json` are relative to the app's files folder, so a backup restores on any phone.
 * The same record layout is what the cloud sync will use.
 */
class Backup(private val context: Context, private val db: AppDatabase, private val sync: SyncTracker) {

    private val filesDir: File get() = context.filesDir

    // ------------------------------------------------------------------ export

    suspend fun export(out: OutputStream, appVersion: String): BackupSummary = withContext(Dispatchers.IO) {
        val collections = db.collections().observeAll().first()
        val items = db.items().observeAll().first()
        val tags = db.tags().observeAll().first()
        val links = db.tags().allLinks()
        val files = File(filesDir, ITEMS_DIR).walkTopDown().filter { it.isFile }.toList()

        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(
                JSONObject()
                    .put("format", FORMAT)
                    .put("createdAt", System.currentTimeMillis())
                    .put("appVersion", appVersion)
                    .toString(2).toByteArray(),
            )
            zip.closeEntry()

            val data = JSONObject()
                .put("collections", JSONArray(collections.map(::collectionToJson)))
                .put("items", JSONArray(items.map(::itemToJson)))
                .put("tags", JSONArray(tags.map(::tagToJson)))
                .put("itemTags", JSONArray(links.map { JSONObject().put("item", it.itemId).put("tag", it.tagId) }))
            zip.putNextEntry(ZipEntry(DATA))
            zip.write(data.toString().toByteArray())
            zip.closeEntry()

            files.forEach { file ->
                zip.putNextEntry(ZipEntry(FILES_PREFIX + file.relativeTo(filesDir).invariantSeparatorsPath))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        BackupSummary(collections.size, items.size, tags.size, files.size)
    }

    // ------------------------------------------------------------------ restore

    /**
     * Adds what the backup holds to this phone; nothing is deleted. A collection or save that is already here is
     * replaced only when the backup's copy is newer. Tags are matched by name.
     */
    suspend fun restore(input: InputStream): BackupSummary = withContext(Dispatchers.IO) {
        ZipInputStream(input.buffered()).use { zip ->
            var entry = zip.nextEntry ?: error("Empty file")
            if (entry.name == MANIFEST) {
                val format = JSONObject(zip.readBytes().decodeToString()).optInt("format", 0)
                require(format in 1..FORMAT) { "Unsupported backup format $format" }
                entry = zip.nextEntry ?: error("No data")
            }
            require(entry.name == DATA) { "Not a Mind Me backup" }
            val data = JSONObject(zip.readBytes().decodeToString())

            var addedCollections = 0
            var addedItems = 0
            var updated = 0
            var files = 0
            val takenItems = HashSet<String>()

            data.optJSONArray("collections")?.forEachObject { o ->
                val incoming = collectionFromJson(o)
                val here = db.collections().get(incoming.id)
                when {
                    here == null -> {
                        db.collections().insert(incoming)
                        sync.touch(SyncTracker.COLLECTION, incoming.id, SyncTracker.COLLECTION_FIELDS)
                        addedCollections++
                    }
                    // The system "Unsorted" collection keeps its local name, which follows the app's language.
                    here.isSystem -> Unit
                    incoming.updatedAt > here.updatedAt -> {
                        db.collections().update(incoming)
                        sync.touch(SyncTracker.COLLECTION, incoming.id, SyncTracker.COLLECTION_FIELDS)
                        updated++
                    }
                }
            }

            // Tags are matched by name, so two phones that made the same tag share one.
            val tagIds = HashMap<String, String>()
            data.optJSONArray("tags")?.forEachObject { o ->
                val incoming = tagFromJson(o)
                val here = db.tags().findByName(incoming.name)
                if (here != null) {
                    tagIds[incoming.id] = here.id
                } else {
                    db.tags().insert(incoming)
                    sync.touch(SyncTracker.TAG, incoming.id, SyncTracker.TAG_FIELDS)
                    tagIds[incoming.id] = incoming.id
                }
            }

            data.optJSONArray("items")?.forEachObject { o ->
                val incoming = itemFromJson(o)
                if (db.collections().get(incoming.collectionId) == null) return@forEachObject
                val here = db.items().get(incoming.id)
                when {
                    here == null -> {
                        db.items().insert(incoming)
                        sync.touch(SyncTracker.ITEM, incoming.id, SyncTracker.ITEM_FIELDS)
                        takenItems += incoming.id
                        addedItems++
                    }
                    incoming.updatedAt > here.updatedAt -> {
                        db.items().update(incoming)
                        sync.touch(SyncTracker.ITEM, incoming.id, SyncTracker.ITEM_FIELDS)
                        takenItems += incoming.id
                        updated++
                    }
                }
            }

            data.optJSONArray("itemTags")?.forEachObject { o ->
                val tag = tagIds[o.getString("tag")] ?: return@forEachObject
                val item = o.getString("item")
                if (db.items().get(item) != null) {
                    db.tags().link(ItemTagCrossRef(item, tag))
                    sync.touch(SyncTracker.ITEM_TAG, SyncTracker.itemTagKey(item, tag), listOf("exists"))
                }
            }

            // Files come last in the zip. Only those of saves that were added or updated are written, and never
            // outside the app's items folder.
            val itemsRoot = File(filesDir, ITEMS_DIR).canonicalFile
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.isDirectory || !e.name.startsWith(FILES_PREFIX + ITEMS_DIR + "/")) continue
                val relative = e.name.removePrefix(FILES_PREFIX)
                val itemId = relative.removePrefix("$ITEMS_DIR/").substringBefore('/')
                val target = backupTarget(filesDir, itemsRoot, relative) ?: continue
                if (itemId in takenItems || !target.exists()) {
                    target.parentFile?.mkdirs()
                    target.outputStream().use { zip.copyTo(it) }
                    files++
                }
            }
            BackupSummary(addedCollections, addedItems, tagIds.size, files, updated)
        }
    }

    // ------------------------------------------------------------------ records

    private val records = Records(filesDir)

    private fun collectionToJson(c: CollectionEntity) = records.collectionToJson(c)
    private fun collectionFromJson(o: JSONObject) = records.collectionFromJson(o)
    private fun itemToJson(i: ItemEntity) = records.itemToJson(i)
    private fun itemFromJson(o: JSONObject) = records.itemFromJson(o)
    private fun tagToJson(t: TagEntity) = records.tagToJson(t)
    private fun tagFromJson(o: JSONObject) = records.tagFromJson(o)

    companion object {
        const val FORMAT = 1
        private const val MANIFEST = "manifest.json"
        private const val DATA = "data.json"
        private const val FILES_PREFIX = "files/"
        private const val ITEMS_DIR = "items"
    }
}
