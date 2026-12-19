// Changing or deleting what is already on Drive, by the rules of the phone's synchronisation (SyncMerge.kt): every
// field carries the clock of its last change, the newer change wins, and a change made after a deletion wins over it.
// Nothing here reads or writes anything.

/**
 * [op] is { name, clock, device, now } with either delete: true or set: { field: value }. [record] is the one on Drive
 * as it is now. Returns the record to write in its place, or null when there is nothing left to do: already deleted,
 * or changed elsewhere after what was done here.
 */
export function applyEdit(record, op) {
  // A link between a save and a tag that was removed is brought back, unless the removal came after this.
  if (op.revive) {
    if (!record?.deleted || record.rev > op.clock) return null;
    return { v: 1, entity: record.entity, key: record.key, deleted: false, rev: Math.max(op.clock, record.rev + 1), device: op.device, fieldRevs: { exists: op.clock }, fields: { exists: true } };
  }
  if (!record || record.deleted || !record.fields) return null;
  if (op.delete) {
    if (record.rev > op.clock) return null;
    return { v: 1, entity: record.entity, key: record.key, deleted: true, rev: op.clock, device: op.device, fieldRevs: record.fieldRevs ?? {} };
  }
  const fields = { ...record.fields };
  const fieldRevs = { ...record.fieldRevs };
  let changed = false;
  for (const [name, value] of Object.entries(op.set)) {
    if ((fieldRevs[name] ?? 0) > op.clock) continue;
    fields[name] = value;
    fieldRevs[name] = op.clock;
    changed = true;
  }
  if (!changed) return null;
  fields.updatedAt = Math.max(fields.updatedAt ?? 0, op.now);
  // Higher than before in any case, or the other devices would not read it again.
  return { ...record, fields, fieldRevs, rev: Math.max(op.clock, record.rev + 1), device: op.device };
}

export const pinItem = (pinned, now) => ({ isPinned: pinned, pinnedAt: pinned ? now : null });
export const pinCollection = (pinned) => ({ isPinned: pinned });
export const moveItem = (collectionId) => ({ collectionId });

/** The files to delete with a collection: its saves first, then the collection itself (as the phone does). */
export function collectionAndSaves(records, collectionId) {
  const saves = Object.keys(records).filter((name) => name.startsWith("i_") && !records[name].deleted && records[name].fields?.collectionId === collectionId);
  return [...saves, `c_${collectionId}.json`].filter((name) => records[name]);
}
