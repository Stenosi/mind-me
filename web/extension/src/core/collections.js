import { UNSORTED_ID } from "./records.js";

/** One key per collection, in the order they are shown: 1 to 9 and 0 first, then letters in keyboard order. Enter is always "Unsorted". */
export const KEY_CHARS = "1234567890qwertyuiopasdfghjklzxcvbnm".split("");

/**
 * When each collection was last "used": its own last change, the newest save added to it (from any device), or the last
 * save made from this extension, whichever is latest.
 */
export function activityByCollection(collections, itemIndex = {}, lastUsed = {}) {
  const activity = {};
  for (const c of Object.values(collections || {})) activity[c.id] = Math.max(c.updatedAt || 0, c.createdAt || 0);
  for (const entry of Object.values(itemIndex || {})) if (entry.c in activity) activity[entry.c] = Math.max(activity[entry.c], entry.t || 0);
  for (const [id, time] of Object.entries(lastUsed || {})) if (id in activity) activity[id] = Math.max(activity[id], time || 0);
  return activity;
}

/** The collections, the most recently used first (ties keep a steady order). */
export function orderedCollections(cache, activity = {}) {
  return Object.values(cache || {}).sort(
    (a, b) => (activity[b.id] ?? 0) - (activity[a.id] ?? 0) || a.sortOrder - b.sortOrder || a.createdAt - b.createdAt || a.name.localeCompare(b.name),
  );
}

/** The list shown in the popup: collections with their keys, then "Unsorted". */
export function choices(cache, unsortedName, activity = {}) {
  const list = orderedCollections(cache, activity).map((c, i) => ({ ...c, key: KEY_CHARS[i] ?? null }));
  list.push({ id: UNSORTED_ID, name: unsortedName, color: 0xff9a9a9a | 0, key: "Enter", isUnsorted: true });
  return list;
}
