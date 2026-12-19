// The files kept in the hidden Drive folder, in the form the Android app reads and writes
// (see Records.kt and SyncEngine.kt in the Android project, and docs/PLAN-estensione-e-windows.md).

import { isMissingTitle } from "./util.js";

export const UNSORTED_ID = "unsorted";
export const VIDEO_LINK_MIME = "video/link";

/** Every field of a save, in the order the Android app lists them. */
export const ITEM_FIELDS = [
  "kind", "url", "filePath", "mime", "size", "title", "description", "thumbnailUrl", "thumbnailLocal",
  "favicon", "siteName", "author", "notes", "collectionId", "isPinned", "pinnedAt", "isOpen", "isPending", "durationMs",
];

export const itemFileName = (id) => `i_${id}.json`;
export const previewFileName = (id) => `p_${id}.jpg`;
export const collectionKey = (fileName) => (/^c_(.+)\.json$/.exec(fileName) || [])[1] ?? null;
export const itemKey = (fileName) => (/^i_(.+)\.json$/.exec(fileName) || [])[1] ?? null;

/**
 * The file for a new save. Every field gets the same clock value, which is what the Android app does for a record
 * it has just created. The place of a file on a device (filePath, thumbnailLocal) is never sent.
 */
export function buildItemRecord(draft, { id, collectionId, device, clock, now }) {
  const fields = {
    id,
    kind: draft.kind,
    url: draft.url ?? null,
    mime: draft.mime ?? null,
    size: null,
    title: draft.title || draft.url || "",
    description: draft.description ?? null,
    thumbnailUrl: draft.thumbnailUrl ?? null,
    favicon: draft.favicon ?? null,
    siteName: draft.siteName ?? null,
    author: draft.author ?? null,
    notes: draft.notes ?? null,
    durationMs: null,
    collectionId,
    isPinned: false,
    pinnedAt: null,
    isOpen: false,
    isPending: true,
    createdAt: now,
    updatedAt: now,
  };
  const fieldRevs = {};
  for (const name of ITEM_FIELDS) fieldRevs[name] = clock;
  return { v: 1, entity: "item", key: id, deleted: false, rev: clock, device, fieldRevs, fields };
}

/** An Instagram video page: only a signed-in browser can see how long it is. */
export const isInstagramVideo = (url) => /^https?:\/\/([\w-]+\.)*instagram\.com\/(?:[\w.]+\/)?(reel|reels|tv)\//i.test(url ?? "");

/** A collection as the popup needs it, or null for one that was deleted (or is the system collection). */
export function collectionFromRecord(record) {
  if (!record || record.deleted || !record.fields) return null;
  const f = record.fields;
  if (f.isSystem || !f.id || !f.name) return null;
  return {
    id: f.id,
    name: f.name,
    color: typeof f.color === "number" ? f.color : 0xff9a9a9a | 0,
    icon: f.icon ?? "folder",
    parentId: f.parentId ?? null,
    isPinned: !!f.isPinned,
    isPrivate: !!f.isPrivate,
    sortOrder: f.sortOrder ?? 0,
    createdAt: f.createdAt ?? 0,
    updatedAt: f.updatedAt ?? 0,
    rev: Number(record.rev) || 0,
    device: record.device ?? "",
  };
}

/**
 * What the extension keeps of a save made anywhere: the collection it is in, when it was added, and (for a link) its address
 * and whether its title or picture is missing. It serves to put the collections in order of recent use and to find the
 * saves whose info can be recovered. Null for a save that was deleted.
 */
export function itemEntryFromRecord(record) {
  if (!record || record.deleted || !record.fields?.collectionId) return null;
  const f = record.fields;
  const isLink = f.kind === "LINK" && /^https?:/i.test(f.url ?? "");
  return {
    c: f.collectionId,
    t: f.createdAt ?? 0,
    rev: Number(record.rev) || 0,
    u: isLink ? f.url : null, // the address, for a link (used to recover missing info)
    ti: isLink ? isMissingTitle(f.title, f.url) : false, // the title says nothing
    th: !!f.thumbnailUrl, // has a picture address
    // "nd" marks a video whose length is still unknown.
    ...(isLink && !f.durationMs && isInstagramVideo(f.url) ? { nd: true } : {}),
  };
}
