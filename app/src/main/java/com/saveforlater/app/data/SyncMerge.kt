package com.saveforlater.app.data

import org.json.JSONObject

/** What to do with a record that is newer in the cloud. It is only a decision: nothing is written here. */
sealed interface MergePlan {
    /** What the sync remembers about the record afterwards. */
    val meta: SyncMetaEntity

    /** The records in the library stay as they are; only [meta] is saved. */
    data class Record(override val meta: SyncMetaEntity) : MergePlan

    /** The record was deleted on another device: delete it here too. */
    data class Remove(override val meta: SyncMetaEntity) : MergePlan

    /** Take the [winning] fields from the cloud and keep the others. */
    data class Update(val winning: Set<String>, override val meta: SyncMetaEntity) : MergePlan
}

/**
 * Settles a record changed in two places, field by field: the newer change of each field wins, a deletion wins over
 * older edits, and an edit made after a deletion brings the record back. [local] is what this device knows about it.
 */
internal fun planMerge(
    entity: String,
    key: String,
    local: SyncMetaEntity?,
    remoteDeleted: Boolean,
    remoteRev: Long,
    remoteDevice: String,
    remoteRevs: JSONObject,
): MergePlan {
    val localRevs = JSONObject(local?.fieldRevs ?: "{}")
    val localDeleted = local?.deleted == true

    if (remoteDeleted) {
        val gone = SyncMetaEntity(
            entity, key, deleted = true, rev = maxOf(local?.rev ?: 0L, remoteRev), device = remoteDevice,
            fieldRevs = remoteRevs.toString(), dirty = false,
        )
        if (local == null) return MergePlan.Record(gone)
        // Changed here after it was deleted there: the change wins and the record comes back.
        if (!localDeleted && local.rev > remoteRev) return MergePlan.Record(local.copy(dirty = true))
        return MergePlan.Remove(gone)
    }

    // Deleted here after the last change there: the deletion wins.
    if (localDeleted && local != null && local.rev > remoteRev) return MergePlan.Record(local.copy(dirty = true))

    val names = remoteRevs.keys().asSequence().toList()
    val winning = names.filter { f ->
        localDeleted || local == null || remoteRevs.optLong(f) > localRevs.optLong(f, 0L)
    }.toSet()

    val merged = JSONObject()
    (names + localRevs.keys().asSequence().toList()).toSet().forEach { f ->
        merged.put(f, maxOf(remoteRevs.optLong(f, 0L), if (localDeleted) 0L else localRevs.optLong(f, 0L)))
    }
    var newest = 0L
    merged.keys().forEach { newest = maxOf(newest, merged.getLong(it)) }
    val localHasNewer = !localDeleted && local != null && localRevs.keys().asSequence().any { localRevs.optLong(it) > remoteRevs.optLong(it, 0L) }
    val remoteWins = local == null || remoteRev >= local.rev
    return MergePlan.Update(
        winning,
        SyncMetaEntity(
            entity, key, deleted = false,
            rev = maxOf(newest, remoteRev, if (localDeleted) 0L else local?.rev ?: 0L),
            device = if (remoteWins) remoteDevice else local!!.device,
            fieldRevs = merged.toString(),
            dirty = localHasNewer,
        ),
    )
}
