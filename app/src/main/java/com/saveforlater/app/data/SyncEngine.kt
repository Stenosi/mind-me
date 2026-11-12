package com.saveforlater.app.data

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/** What one synchronisation did. */
data class SyncSummary(val pulled: Int, val pushed: Int, val removed: Int, val filesUp: Int = 0, val filesDown: Int = 0, val filesSkipped: Int = 0, val waitingMobileBytes: Long = 0L)

sealed interface SyncOutcome {
    data class Done(val summary: SyncSummary) : SyncOutcome
    data class NeedsConsent(val access: DriveAccess.NeedsConsent) : SyncOutcome
    data class Failed(val reason: String) : SyncOutcome
}

/**
 * Keeps the library and the hidden Drive folder in step.
 *
 * Every record (collection, save, tag, tag-on-a-save) is one small JSON file in Drive, named after its id. The file
 * carries the clock of each field's last change, and its revision is also stored as a label on the file, so a
 * synchronisation can tell which records changed without downloading them.
 *
 * 1. Pull: every record that is newer in Drive is downloaded and merged field by field (the newer change of each
 *    field wins; a deletion wins over older edits, and an edit made after a deletion brings the record back).
 * 2. Push: every record with a change not yet sent is written to Drive.
 *
 * The copied files and pictures of saves are not part of this yet; only the records are.
 */
class SyncEngine(
    private val db: AppDatabase,
    private val files: FileStore,
    private val tracker: SyncTracker,
    private val auth: DriveAuth,
    private val api: DriveApi,
    private val context: android.content.Context,
) {
    private val filesDir: File = context.filesDir

    private val records = Records(context.filesDir)
    private val mutex = Mutex()

    private companion object {
        /** How many Drive requests run at the same time. */
        const val PARALLEL = 6

        /** Files above this size stay on the device that has them. */
        const val FILE_LIMIT = 25L * 1024 * 1024

        /** On mobile data, files are only sent without asking when everything together is this small. */
        const val ASK_ABOVE = 1L * 1024 * 1024

        const val PREVIEW_LIMIT = 5L * 1024 * 1024
    }

    /** [allowMetered]: files may use a metered (mobile data) connection; otherwise they wait and the summary says how much. */
    suspend fun sync(allowMetered: Boolean = false): SyncOutcome = mutex.withLock {
        try {
            when (val access = auth.authorize()) {
                is DriveAccess.NeedsConsent -> return SyncOutcome.NeedsConsent(access)
                is DriveAccess.Failed -> return SyncOutcome.Failed(access.reason)
                is DriveAccess.Granted -> {
                    try {
                        SyncOutcome.Done(run(access.token, allowMetered))
                    } catch (e: DriveException) {
                        if (e.code != 401) throw e
                        // The token had expired or been revoked: get a new one and try once more.
                        auth.invalidate(access.token)
                        when (val again = auth.authorize()) {
                            is DriveAccess.Granted -> SyncOutcome.Done(run(again.token, allowMetered))
                            is DriveAccess.NeedsConsent -> return SyncOutcome.NeedsConsent(again)
                            is DriveAccess.Failed -> return SyncOutcome.Failed(again.reason)
                        }
                    }
                }
            }
        } catch (e: DriveException) {
            SyncOutcome.Failed("${e.code}: ${e.message}")
        } catch (e: Exception) {
            SyncOutcome.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    private suspend fun run(token: String, allowMetered: Boolean): SyncSummary {
        tracker.baseline()
        val remote = api.list(token).associateBy { it.name }

        val pulled = AtomicInteger()
        val removed = AtomicInteger()
        val tagAlias = ConcurrentHashMap<String, String>()
        val gate = Semaphore(PARALLEL)

        // Order matters: collections and tags first, then saves, then the links between saves and tags.
        // Inside one kind the records do not depend on each other, so several are fetched at once.
        for (entity in listOf(SyncTracker.COLLECTION, SyncTracker.TAG, SyncTracker.ITEM, SyncTracker.ITEM_TAG)) {
            coroutineScope {
                for ((name, file) in remote.entries.toList()) {
                    val key = keyOf(entity, name) ?: continue
                    val remoteRev = file.props["rev"]?.toLongOrNull() ?: continue
                    val remoteDevice = file.props["device"].orEmpty()
                    val local = db.syncMeta().get(entity, key)
                    val newer = local == null || remoteRev > local.rev || (remoteRev == local.rev && remoteDevice != local.device)
                    if (!newer) continue
                    launch {
                        gate.withPermit {
                            val json = JSONObject(String(api.download(token, file.id)))
                            when (merge(entity, key, json, tagAlias)) {
                                Merge.APPLIED -> pulled.incrementAndGet()
                                Merge.REMOVED -> removed.incrementAndGet()
                                Merge.KEPT -> 0
                            }
                        }
                    }
                }
            }
        }

        val pushed = AtomicInteger()
        coroutineScope {
            for (meta in db.syncMeta().dirty()) {
                launch {
                    gate.withPermit {
                        val name = nameOf(meta.entity, meta.key)
                        val body = build(meta) ?: return@withPermit
                        api.upload(
                            token, name, body.toString().toByteArray(), existingId = remote[name]?.id, mime = "application/json",
                            props = mapOf("rev" to meta.rev.toString(), "device" to meta.device),
                        )
                        // Only mark it sent if it did not change again while it was being sent.
                        val now = db.syncMeta().get(meta.entity, meta.key)
                        if (now != null && now.rev == meta.rev) db.syncMeta().put(now.copy(dirty = false))
                        pushed.incrementAndGet()
                    }
                }
            }
        }

        // The records of deleted saves are gone from Drive's point of view: their files and previews go too.
        val files = syncFiles(token, remote, gate, allowMetered)
        return SyncSummary(pulled.get(), pushed.get(), removed.get(), files.up, files.down, files.skipped, files.waiting)
    }

    private class FileCounts(val up: Int, val down: Int, val skipped: Int, val waiting: Long = 0L)

    /** True when the connection is a metered one (mobile data), where the user is asked before files travel. */
    private fun onMeteredNetwork(): Boolean {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        return cm.isActiveNetworkMetered
    }

    /** One transfer of a file or preview, with its size, so the whole amount is known before anything starts. */
    private class Transfer(val bytes: Long, val up: Boolean, val run: suspend () -> Unit)

    /**
     * The copied files and previews of saves. A file of up to [FILE_LIMIT] bytes is uploaded once (as f_<id>_<name>)
     * and a preview picture as p_<id>; files above the limit stay on the device that has them. A save that arrives
     * without its file gets it downloaded when Drive has it. Everything travels on any connection; on mobile data
     * nothing starts until the caller says so (the summary reports how many bytes are waiting).
     */
    private suspend fun syncFiles(token: String, remote: Map<String, DriveFile>, gate: Semaphore, allowMetered: Boolean): FileCounts {
        var skipped = 0
        val fileByItem = remote.values.filter { it.name.startsWith("f_") && it.name.length > 38 }.associateBy { it.name.substring(2, 38) }
        val previewByItem = remote.values.filter { it.name.startsWith("p_") && it.name.length >= 38 }.associateBy { it.name.substring(2, 38) }
        val items = db.items().allOnce()
        val aliveIds = items.map { it.id }.toSet()
        val transfers = ArrayList<Transfer>()

        for (item in items) {
            val file = item.filePath?.let(::File)?.takeIf { it.isFile }
            // upload the file
            if (file != null && item.id !in fileByItem) {
                if (file.length() > FILE_LIMIT) skipped++ else transfers += Transfer(file.length(), true) {
                    api.uploadFile(token, "f_${item.id}_${file.name}", file, mime = item.mime ?: "application/octet-stream")
                }
            }
            // upload the preview picture (when it is not the file itself)
            val preview = item.thumbnailLocal?.let(::File)?.takeIf { it.isFile && it.path != item.filePath }
            if (preview != null && preview.length() <= PREVIEW_LIMIT) {
                val there = previewByItem[item.id]
                if (there == null || there.md5 != md5(preview)) transfers += Transfer(preview.length(), true) {
                    api.uploadFile(token, "p_${item.id}.jpg", preview, existingId = there?.id, mime = "image/jpeg")
                }
            }
            // fetch what this device is missing
            val remoteFile = fileByItem[item.id]
            if (item.kind != ItemKind.LINK && item.kind != ItemKind.TEXT && file == null && remoteFile != null) {
                transfers += Transfer(remoteFile.size, false) {
                    val name = remoteFile.name.substring(39)
                    val target = File(File(filesDir, "items/${item.id}"), name.ifBlank { "file" })
                    api.downloadTo(token, remoteFile.id, target)
                    db.items().setFilePath(item.id, target.absolutePath)
                    if (item.kind == ItemKind.IMAGE && (item.thumbnailLocal == null || !File(item.thumbnailLocal).isFile)) {
                        db.items().setThumbnailLocal(item.id, target.absolutePath)
                    }
                }
            }
            val remotePreview = previewByItem[item.id]
            val havePreview = item.thumbnailLocal?.let { File(it).isFile } == true || (item.kind == ItemKind.IMAGE && item.filePath?.let { File(it).isFile } == true)
            if (!havePreview && remotePreview != null) {
                transfers += Transfer(remotePreview.size, false) {
                    val target = File(File(filesDir, "items/${item.id}"), "preview.jpg")
                    api.downloadTo(token, remotePreview.id, target)
                    db.items().setThumbnailLocal(item.id, target.absolutePath)
                }
            }
        }

        // On mobile data nothing big moves without the user's word.
        val total = transfers.sumOf { it.bytes }
        if (transfers.isNotEmpty() && !allowMetered && onMeteredNetwork() && total > ASK_ABOVE) {
            return FileCounts(0, 0, skipped, waiting = total)
        }

        val up = AtomicInteger()
        val down = AtomicInteger()
        coroutineScope {
            for (t in transfers) {
                launch {
                    gate.withPermit {
                        t.run()
                        if (t.up) up.incrementAndGet() else down.incrementAndGet()
                    }
                }
            }
            // clear away the files of saves that no longer exist
            for (orphan in remote.values) {
                val id = when {
                    orphan.name.startsWith("f_") && orphan.name.length > 38 -> orphan.name.substring(2, 38)
                    orphan.name.startsWith("p_") && orphan.name.length >= 38 -> orphan.name.substring(2, 38)
                    else -> continue
                }
                if (id in aliveIds) continue
                val meta = db.syncMeta().get(SyncTracker.ITEM, id)
                // Only when this device knows the save was deleted, never just because it has not arrived yet.
                if (meta?.deleted == true) launch { gate.withPermit { api.delete(token, orphan.id) } }
            }
        }
        return FileCounts(up.get(), down.get(), skipped)
    }

    private fun md5(file: File): String =
        java.security.MessageDigest.getInstance("MD5").also { md -> file.inputStream().use { input -> val buf = ByteArray(8192); while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) } } }
            .digest().joinToString("") { "%02x".format(it) }

    // ------------------------------------------------------------------ names

    private fun prefix(entity: String) = when (entity) {
        SyncTracker.COLLECTION -> "c_"
        SyncTracker.ITEM -> "i_"
        SyncTracker.TAG -> "t_"
        else -> "l_"
    }

    private fun nameOf(entity: String, key: String) = prefix(entity) + key.replace('|', '_') + ".json"

    private fun keyOf(entity: String, name: String): String? {
        val p = prefix(entity)
        if (!name.startsWith(p) || !name.endsWith(".json")) return null
        return name.removePrefix(p).removeSuffix(".json").let { if (entity == SyncTracker.ITEM_TAG) it.replace('_', '|') else it }
    }

    // ------------------------------------------------------------------ push

    /** The file content for a record, or null when there is nothing to send. */
    private suspend fun build(meta: SyncMetaEntity): JSONObject? {
        var deleted = meta.deleted
        var fields: JSONObject? = null
        if (!deleted) {
            fields = when (meta.entity) {
                SyncTracker.COLLECTION -> db.collections().get(meta.key)?.takeIf { !it.isSystem }?.let(records::collectionToJson)
                SyncTracker.ITEM -> db.items().get(meta.key)?.let(records::itemToJson)?.also {
                    // Where a file lives on this device means nothing on another one.
                    it.remove("filePath")
                    it.remove("thumbnailLocal")
                }
                SyncTracker.TAG -> db.tags().allOnce().firstOrNull { it.id == meta.key }?.let(records::tagToJson)
                else -> {
                    val (item, tag) = meta.key.split('|').let { it[0] to it[1] }
                    if (db.tags().allLinks().any { it.itemId == item && it.tagId == tag }) JSONObject().put("exists", true) else null
                }
            }
            // The record is gone from this device without anybody saying so (for example a cascade): tell the cloud.
            if (fields == null) deleted = true
        }
        return JSONObject()
            .put("v", 1).put("entity", meta.entity).put("key", meta.key).put("deleted", deleted)
            .put("rev", meta.rev).put("device", meta.device).put("fieldRevs", JSONObject(meta.fieldRevs))
            .also { if (fields != null) it.put("fields", fields) }
    }

    // ------------------------------------------------------------------ pull

    private enum class Merge { APPLIED, REMOVED, KEPT }

    private suspend fun merge(entity: String, key: String, remote: JSONObject, tagAlias: MutableMap<String, String>): Merge {
        val remoteDeleted = remote.optBoolean("deleted")
        val remoteRev = remote.getLong("rev")
        val remoteDevice = remote.optString("device")
        val remoteRevs = remote.optJSONObject("fieldRevs") ?: JSONObject()
        val fields = remote.optJSONObject("fields")
        val local = db.syncMeta().get(entity, key)
        val localRevs = JSONObject(local?.fieldRevs ?: "{}")
        val localDeleted = local?.deleted == true

        if (remoteDeleted) {
            if (local == null) {
                db.syncMeta().put(SyncMetaEntity(entity, key, deleted = true, rev = remoteRev, device = remoteDevice, fieldRevs = remoteRevs.toString(), dirty = false))
                return Merge.KEPT
            }
            if (!localDeleted && local.rev > remoteRev) {
                // Changed here after it was deleted there: the change wins and the record comes back.
                db.syncMeta().put(local.copy(dirty = true))
                return Merge.KEPT
            }
            val existed = removeLocal(entity, key)
            db.syncMeta().put(SyncMetaEntity(entity, key, deleted = true, rev = maxOf(local.rev, remoteRev), device = remoteDevice, fieldRevs = remoteRevs.toString(), dirty = false))
            return if (existed) Merge.REMOVED else Merge.KEPT
        }

        if (localDeleted && local != null && local.rev > remoteRev) {
            // Deleted here after the last change there: the deletion wins.
            db.syncMeta().put(local.copy(dirty = true))
            return Merge.KEPT
        }

        val names = remoteRevs.keys().asSequence().toList()
        val winning = names.filter { f ->
            localDeleted || local == null || remoteRevs.optLong(f) > localRevs.optLong(f, 0L)
        }.toSet()
        val applied = if (fields != null) apply(entity, key, fields, winning, tagAlias) else false

        val merged = JSONObject()
        (names + localRevs.keys().asSequence().toList()).toSet().forEach { f ->
            merged.put(f, maxOf(remoteRevs.optLong(f, 0L), if (localDeleted) 0L else localRevs.optLong(f, 0L)))
        }
        var newest = 0L
        merged.keys().forEach { newest = maxOf(newest, merged.getLong(it)) }
        val localHasNewer = !localDeleted && local != null && localRevs.keys().asSequence().any { localRevs.optLong(it) > remoteRevs.optLong(it, 0L) }
        val remoteWins = local == null || remoteRev >= local.rev
        db.syncMeta().put(
            SyncMetaEntity(
                entity, key, deleted = false,
                rev = maxOf(newest, remoteRev, if (localDeleted) 0L else local?.rev ?: 0L),
                device = if (remoteWins) remoteDevice else local!!.device,
                fieldRevs = merged.toString(),
                dirty = localHasNewer,
            ),
        )
        return if (applied) Merge.APPLIED else Merge.KEPT
    }

    /** Writes the winning fields of a remote record into the local database. Returns true when something changed. */
    private suspend fun apply(entity: String, key: String, fields: JSONObject, winning: Set<String>, tagAlias: MutableMap<String, String>): Boolean {
        when (entity) {
            SyncTracker.COLLECTION -> {
                val here = db.collections().get(key)
                if (here == null) {
                    db.collections().insert(records.collectionFromJson(fields))
                } else {
                    if (here.isSystem) return false
                    db.collections().update(records.collectionFromJson(overlay(records.collectionToJson(here), fields, winning)))
                }
            }
            SyncTracker.ITEM -> {
                val here = db.items().get(key)
                val fixed = JSONObject(fields.toString())
                // A save whose collection is not here (yet) goes to Unsorted rather than being lost.
                val target = if (winning.contains("collectionId") || here == null) fixed.optString("collectionId") else here.collectionId
                if (db.collections().get(target) == null) fixed.put("collectionId", Repository.UNSORTED_ID)
                if (here == null) {
                    db.items().insert(records.itemFromJson(fixed))
                } else {
                    val keep = winning - setOf("filePath", "thumbnailLocal")
                    if (keep.isEmpty()) return false
                    db.items().update(records.itemFromJson(overlay(records.itemToJson(here), fixed, keep)))
                }
            }
            SyncTracker.TAG -> {
                val incoming = records.tagFromJson(fields)
                val all = db.tags().allOnce()
                val here = all.firstOrNull { it.id == key }
                when {
                    here != null -> db.tags().update(here.copy(
                        name = if ("name" in winning) incoming.name else here.name,
                        color = if ("color" in winning) incoming.color else here.color,
                    ))
                    else -> {
                        val sameName = all.firstOrNull { it.name.equals(incoming.name, ignoreCase = true) }
                        if (sameName != null) {
                            // The same tag was made on both devices: they are treated as one.
                            tagAlias[key] = sameName.id
                            return false
                        }
                        db.tags().insert(incoming)
                    }
                }
            }
            else -> {
                val (item, remoteTag) = key.split('|').let { it[0] to it[1] }
                val tag = tagAlias[remoteTag] ?: remoteTag
                if (db.items().get(item) == null || db.tags().allOnce().none { it.id == tag }) return false
                db.tags().link(ItemTagCrossRef(item, tag))
            }
        }
        return true
    }

    /** [base] with the [winning] fields replaced by those of [incoming]. */
    private fun overlay(base: JSONObject, incoming: JSONObject, winning: Set<String>): JSONObject {
        winning.forEach { f -> if (incoming.has(f)) base.put(f, incoming.get(f)) }
        if (incoming.has("updatedAt")) base.put("updatedAt", maxOf(base.optLong("updatedAt"), incoming.optLong("updatedAt")))
        return base
    }

    /** Removes the record here because it was deleted elsewhere. Returns true when it existed. */
    private suspend fun removeLocal(entity: String, key: String): Boolean {
        when (entity) {
            SyncTracker.COLLECTION -> {
                val here = db.collections().get(key) ?: return false
                if (here.isSystem) return false
                // Saves added here in the meantime are not thrown away with it: they move to Unsorted.
                db.items().idsIn(key).forEach { id ->
                    db.items().move(id, Repository.UNSORTED_ID, System.currentTimeMillis())
                    tracker.touch(SyncTracker.ITEM, id, listOf("collectionId"))
                }
                db.collections().deleteUserCollection(key)
            }
            SyncTracker.ITEM -> {
                if (db.items().get(key) == null) return false
                db.items().delete(key)
                files.delete(key)
            }
            SyncTracker.TAG -> {
                if (db.tags().allOnce().none { it.id == key }) return false
                db.tags().delete(key)
            }
            else -> {
                val (item, tag) = key.split('|').let { it[0] to it[1] }
                if (db.tags().allLinks().none { it.itemId == item && it.tagId == tag }) return false
                db.tags().unlink(item, tag)
            }
        }
        return true
    }
}
