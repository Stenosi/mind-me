// Turns the files of the Drive folder into the library shown on screen. Nothing here reads or writes anything.
// The files are those of the Android app (Records.kt and SyncEngine.kt): c_ collections, i_ saves, t_ tags,
// l_<save>_<tag> links between them; p_<save>.jpg previews and f_<save>_<name> files.
import { tagColor } from "./organise.js";

/** A size the way Google writes it (1 GB = 1024 MB), so that the free plan reads "15 GB". */
export function spaceText(bytes, language) {
  const mb = bytes / (1024 * 1024);
  const [value, unit] = mb < 1024 ? [Math.round(mb), "MB"] : mb < 1024 * 1024 ? [mb / 1024, "GB"] : [mb / (1024 * 1024), "TB"];
  return `${new Intl.NumberFormat(language, { maximumFractionDigits: 1 }).format(value)} ${unit}`;
}

/** From what Drive says of the account: { used, free, full (0 to 1) }; free and full are null without a limit. */
export function readSpace(quota) {
  const used = Number(quota?.usage);
  if (quota?.usage === undefined || !Number.isFinite(used)) return null;
  const limit = Number(quota.limit) > 0 ? Number(quota.limit) : null;
  return { used, free: limit && Math.max(0, limit - used), full: limit && Math.min(1, used / limit) };
}

export const UNSORTED = "unsorted";
export const ALL = "all";
/** A saved picture up to this size can stand as its own preview. */
const PICTURE_LIMIT = 8 * 1024 * 1024;

/** The kinds of file that have an icon of their own (FileGroup in the phone's ItemUi.kt). */
const GROUP_EXTENSIONS = {
  spreadsheet: "xls xlsx ods csv tsv numbers",
  presentation: "ppt pptx odp key",
  archive: "zip rar 7z tar gz tgz",
  model: "glb gltf obj stl fbx usdz 3ds blend bbmodel",
  ebook: "epub mobi azw3 azw",
  code: "json xml yaml yml md py js ts kt java c cpp h cs go rs rb php sh sql html css toml ini",
  font: "ttf otf woff woff2",
  design: "svg ai eps psd fig sketch xd",
  calendar: "ics ical",
  contact: "vcf vcard",
  app: "apk aab xapk",
};
const GROUP_BY_EXTENSION = new Map(Object.entries(GROUP_EXTENSIONS).flatMap(([group, list]) => list.split(" ").map((ext) => [ext, group])));

/** The family of a saved file ("spreadsheet", "archive"...), from its name and type; null for the others and for links. */
export function fileGroup(item, name) {
  if (item.kind === "LINK" || item.kind === "TEXT") return null;
  const extension = /\.([^./\\]+)$/.exec(name ?? item.title ?? "")?.[1].toLowerCase() ?? "";
  const known = GROUP_BY_EXTENSION.get(extension);
  if (known) return known;
  const type = (item.mime ?? "").toLowerCase();
  if (item.kind === "VIDEO" || item.kind === "IMAGE" || item.kind === "AUDIO") return null;
  if (type.includes("spreadsheet") || type.includes("ms-excel")) return "spreadsheet";
  if (type.includes("presentation") || type.includes("ms-powerpoint")) return "presentation";
  if (type === "application/zip") return "archive";
  if (type.startsWith("model/")) return "model";
  if (type === "text/calendar") return "calendar";
  if (type === "text/x-vcard" || type === "text/vcard") return "contact";
  if (type === "application/vnd.android.package-archive") return "app";
  return null;
}

export const isRecord = (name) => /^[citl]_.+\.json$/.test(name);

const live = (record) => (record && !record.deleted && record.fields ? record.fields : null);

/** Which Drive file holds the preview of each save, and which holds the saved file itself. */
export function pictureFiles(files) {
  const previews = new Map();
  const originals = new Map();
  for (const file of files) {
    const preview = /^p_([0-9a-f-]{36})(\.jpg)?$/i.exec(file.name);
    if (preview) previews.set(preview[1], file);
    const original = /^f_([0-9a-f-]{36})_/i.exec(file.name);
    if (original) originals.set(original[1], file);
  }
  return { previews, originals };
}

/**
 * [records] is name -> record. While private collections are closed ([unlocked] false) their saves are left out
 * altogether: they must not appear anywhere, search included. A closed collection is marked [locked].
 */
export function buildLibrary(records, unlocked = false) {
  const collections = new Map();
  const items = [];
  const tags = new Map();
  const links = [];
  for (const [name, record] of Object.entries(records)) {
    const fields = live(record);
    if (!fields) continue;
    if (name.startsWith("c_")) {
      if (!fields.isSystem && fields.id && fields.name) collections.set(fields.id, { ...fields, isPrivate: !!fields.isPrivate, locked: !!fields.isPrivate && !unlocked, count: 0, latest: 0 });
    } else if (name.startsWith("i_")) {
      if (fields.id && fields.collectionId) items.push(fields);
    } else if (name.startsWith("t_")) {
      if (fields.id && fields.name) tags.set(fields.id, { name: fields.name, color: tagColor(fields.name, fields.color) });
    } else {
      const link = /^l_(.+)_([^_]+)\.json$/.exec(name);
      if (link) links.push([link[1], link[2]]);
    }
  }

  const tagsOf = new Map();
  for (const [item, tag] of links) {
    if (!tags.has(tag)) continue;
    if (!tagsOf.has(item)) tagsOf.set(item, []);
    tagsOf.get(item).push({ id: tag, ...tags.get(tag) });
  }
  const used = new Map(); // tag id -> how many saves that can be seen carry it

  let unsorted = 0;
  const shown = [];
  for (const item of items) {
    const collection = collections.get(item.collectionId);
    // A save whose collection is not known yet is left out too: it could be a private one.
    if (item.collectionId !== UNSORTED && (!collection || collection.locked)) continue;
    if (collection) {
      collection.count++;
      collection.latest = Math.max(collection.latest, item.createdAt ?? 0);
    } else {
      unsorted++;
    }
    const own = (tagsOf.get(item.id) ?? []).sort((a, b) => a.name.localeCompare(b.name));
    for (const tag of own) used.set(tag.id, (used.get(tag.id) ?? 0) + 1);
    shown.push({ ...item, tags: own.map((tag) => tag.name), tagLinks: own });
  }

  shown.sort((a, b) => Number(!!b.isPinned) - Number(!!a.isPinned) || (b.pinnedAt ?? 0) - (a.pinnedAt ?? 0) || (b.createdAt ?? 0) - (a.createdAt ?? 0));
  const ordered = [...collections.values()].sort(
    (a, b) => Number(!!b.isPinned) - Number(!!a.isPinned) || b.latest - a.latest || a.name.localeCompare(b.name),
  );
  // Only the tags of saves that can be seen: a tag used only inside a closed collection does not show.
  const tagList = [...used].map(([id, count]) => ({ id, ...tags.get(id), count })).sort((a, b) => a.name.localeCompare(b.name));
  return { collections: ordered, items: shown, unsorted, tagList };
}

/** Lower case, without accents. */
export const plain = (text) => String(text ?? "").normalize("NFD").replace(/\p{Diacritic}/gu, "").toLowerCase();

/** The saves of a collection, or, while searching, every save in which each word is found somewhere. */
export function visibleItems(library, collectionId, query) {
  const words = plain(query).split(/\s+/).filter(Boolean);
  if (!words.length) return collectionId === ALL ? library.items : library.items.filter((i) => i.collectionId === collectionId);
  const names = new Map(library.collections.map((c) => [c.id, c.name]));
  return library.items.filter((item) => {
    const text = plain([item.title, item.url, item.description, item.notes, item.siteName, item.author, names.get(item.collectionId), ...item.tags].join(" "));
    return words.every((word) => text.includes(word));
  });
}

export const isWebAddress = (url) => /^https?:\/\//i.test(url ?? "");

export function hostOf(url) {
  try {
    return new URL(url).hostname.replace(/^www\./, "");
  } catch {
    return "";
  }
}

/** Where the picture of a save comes from: Drive (preview, or the picture itself), the web, or nowhere. */
export function pictureOf(item, pictures) {
  const preview = pictures.previews.get(item.id);
  if (preview) return { drive: preview };
  const original = pictures.originals.get(item.id);
  // Drawings (SVG, PSD...) are not shown as pictures, as on the phone.
  if (item.kind === "IMAGE" && original && (original.size ?? 0) <= PICTURE_LIMIT && fileGroup(item, original.name.slice(39)) !== "design") return { drive: original, mime: item.mime };
  if (/^https:\/\//i.test(item.thumbnailUrl ?? "")) return { web: item.thumbnailUrl };
  return null;
}

/** The same list as OPENABLE in src-tauri/src/files.rs: kinds that are looked at or played, never programs. */
const OPENABLE = new Set(
  "jpg jpeg png gif webp bmp heic avif tif tiff pdf txt md csv rtf doc docx xls xlsx ppt pptx odt ods odp epub mp4 m4v mov mkv webm avi 3gp mp3 m4a aac wav ogg opus flac amr zip stl obj glb gltf 3mf".split(" "),
);

/**
 * The saved file of a save, if it is on Drive: { id, name, canOpen, isImage }. Null for links and texts, and for files
 * that stayed on the phone (too large, or not sent yet).
 */
export function fileOf(item, pictures) {
  if (item.kind === "LINK" || item.kind === "TEXT") return null;
  const original = pictures.originals.get(item.id);
  if (!original) return null;
  const name = original.name.slice(39) || "file";
  const extension = /\.([^.]+)$/.exec(name)?.[1].toLowerCase();
  return { id: original.id, name, canOpen: OPENABLE.has(extension), isImage: item.kind === "IMAGE" };
}

export function playTime(ms) {
  if (!ms) return "";
  const seconds = Math.round(ms / 1000);
  const h = Math.floor(seconds / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = String(seconds % 60).padStart(2, "0");
  return h ? `${h}:${String(m).padStart(2, "0")}:${s}` : `${m}:${s}`;
}

/** What a quick search shows: the collections whose name matches (if asked for), then the saves; never closed ones. */
export function findEverything(library, query, withCollections, most = 50) {
  const words = plain(query).split(/\s+/).filter(Boolean);
  const collections = withCollections
    ? library.collections.filter((c) => !c.locked && words.every((word) => plain(c.name).includes(word))).map((collection) => ({ collection }))
    : [];
  return [...collections, ...visibleItems(library, ALL, query).map((item) => ({ item }))].slice(0, most);
}
