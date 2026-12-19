// Collections and tags made here, and the order of the saves. The records are the ones the phone writes (Records.kt and
// SyncEngine.kt): a new one carries the same clock in every field, a link between a save and a tag is a file of its own.
// Nothing here reads or writes anything.

export const NAME_MAX = 40; // a collection name (Repository.NAME_MAX)
export const TAG_MAX = 30; // a tag name (Repository.TAG_MAX)

/** The 27 colours of the phone's picker, 3 rows of 9: soft, vivid, deep (NeoPalette.Collection). */
export const COLLECTION_COLORS = [
  0xff9b9b, 0xffb88c, 0xffe79a, 0xb5e04a, 0x8debd2, 0x9bd1ff, 0xd3bcff, 0xffc1d8, 0xdddfe4,
  0xff5c5c, 0xff7a1a, 0xffd166, 0x5dba40, 0x00c9a7, 0x4a90e2, 0xb07fff, 0xff5c8a, 0x8b93a1,
  0x8e1b34, 0xb5481c, 0xb7820f, 0x1e6b3c, 0x0b6b73, 0x213a8f, 0x5a2a82, 0xb8205f, 0x24272d,
].map((rgb) => (0xff000000 | rgb) | 0); // stored as the signed number Color.toArgb() gives
export const COLLECTION_COLUMNS = 9;
/** A new collection starts with the vivid yellow. */
export const DEFAULT_COLOR = COLLECTION_COLORS[11];
export const DEFAULT_ICON = "folder";

/** The icons the phone's picker offers (IconCatalog.all), by key. */
export const COLLECTION_ICONS = [
  "book", "bookmark", "briefcase", "calendar", "camera", "car", "cart", "clothing", "cloud", "code", "computer",
  "deployed_code", "fitness", "folder", "game", "gift", "globe", "headphones", "health", "heart", "home", "idea",
  "laptop", "laugh", "moon", "palette", "phone", "plane", "restaurant", "school", "star", "sun",
];

/** The colours a tag without one of its own is given (NeoPalette.TagDefaults on the phone). */
const TAG_DEFAULTS = [0xf5c518, 0xff5c8a, 0xb07fff, 0x4a90e2, 0x00c9a7, 0x5dba40, 0xb5e04a, 0xff7a1a].map((rgb) => (0xff000000 | rgb) | 0);

/** Java's String.hashCode, which is what the phone picks the colour with. */
function javaHash(text) {
  let hash = 0;
  for (let i = 0; i < text.length; i++) hash = (Math.imul(31, hash) + text.charCodeAt(i)) | 0;
  return hash;
}

/**
 * The colour of a tag (an ARGB number): its own if the record has one; otherwise one of eight picked from its name, the
 * way the phone does it (TagLabel.kt), so that a tag has the same colour on both.
 */
export function tagColor(name, color) {
  if (typeof color === "number") return color | 0;
  return TAG_DEFAULTS[(javaHash(String(name).toLowerCase()) & 0x7fffffff) % TAG_DEFAULTS.length];
}

export const COLLECTION_FIELDS = ["name", "color", "icon", "parentId", "isPinned", "isPrivate", "sortOrder"];
export const TAG_FIELDS = ["name", "color"];

const clocks = (names, clock) => Object.fromEntries(names.map((name) => [name, clock]));

export const cleanCollectionName = (text) => String(text ?? "").trim().slice(0, NAME_MAX);
/** A tag as the phone keeps it: no leading "#", no spaces around, at most TAG_MAX characters. */
export const cleanTag = (text) => String(text ?? "").trim().replace(/^#/, "").trim().slice(0, TAG_MAX);

export const collectionFile = (id) => `c_${id}.json`;
export const tagFile = (id) => `t_${id}.json`;
export const linkFile = (item, tag) => `l_${item}_${tag}.json`;

/** { name, record } of a new collection. The second argument is what stamp() gives: { id, device, clock, now }. */
export function newCollection({ name, color, icon, isPrivate }, { id, device, clock, now }) {
  const clean = cleanCollectionName(name);
  if (!clean) return null;
  const fields = {
    id,
    name: clean,
    color,
    icon,
    parentId: null,
    isPinned: false,
    isPrivate: !!isPrivate,
    isSystem: false,
    sortOrder: 0,
    createdAt: now,
    updatedAt: now,
  };
  return { name: collectionFile(id), record: { v: 1, entity: "collection", key: id, deleted: false, rev: clock, device, fieldRevs: clocks(COLLECTION_FIELDS, clock), fields } };
}

/** The fields that differ from [collection], ready for a change; empty when nothing changed (or the name is empty). */
export function collectionChanges(collection, { name, color, icon, isPrivate }) {
  const clean = cleanCollectionName(name);
  if (!clean) return {};
  const wanted = { name: clean, color, icon, isPrivate: !!isPrivate };
  return Object.fromEntries(Object.entries(wanted).filter(([field, value]) => (field === "isPrivate" ? !!collection[field] : collection[field]) !== value));
}

/** Every live tag of the records: [{ id, name }], by name. Used to find a tag again by its name. */
export function tagsIn(records) {
  const found = [];
  for (const [name, record] of Object.entries(records)) {
    if (!name.startsWith("t_") || record?.deleted || !record?.fields?.id || !record.fields.name) continue;
    found.push({ id: record.fields.id, name: record.fields.name, color: tagColor(record.fields.name, record.fields.color) });
  }
  return found.sort((a, b) => a.name.localeCompare(b.name));
}

const sameName = (a, b) => a.toLowerCase() === b.toLowerCase();

/**
 * What it takes to give [itemId] the tag written as [text]: the tag is found by its name (case does not matter) or made,
 * and the link to the save is made, or made again if it was removed before.
 * Returns { saves: [{ name, record }] to create, revive: [names] to bring back, tag: { id, name } } or null for nothing to do.
 * [id] is the id a new tag would get; [device] and [clock] stamp the new records.
 */
export function addTagPlan(records, itemId, text, { id, device, clock }) {
  const name = cleanTag(text);
  if (!name) return null;
  const known = tagsIn(records).find((tag) => sameName(tag.name, name));
  const tag = known ?? { id, name };
  const saves = [];
  if (!known) {
    saves.push({
      name: tagFile(tag.id),
      // The colour it would get from its name is written down, so that it stays the same wherever it is read.
      record: { v: 1, entity: "tag", key: tag.id, deleted: false, rev: clock, device, fieldRevs: clocks(TAG_FIELDS, clock), fields: { id: tag.id, name, color: tagColor(name, null) } },
    });
  }
  const link = linkFile(itemId, tag.id);
  const there = records[link];
  if (there && !there.deleted) return null; // already has it
  if (there) return { saves, revive: [link], tag };
  saves.push({
    name: link,
    record: { v: 1, entity: "item_tag", key: `${itemId}|${tag.id}`, deleted: false, rev: clock, device, fieldRevs: { exists: clock }, fields: { exists: true } },
  });
  return { saves, revive: [], tag };
}

// ---------------------------------------------------------------- the order of the saves

export const SORTS = ["newest", "oldest", "title", "website"];
export const DEFAULT_SORT = "newest";

const siteOf = (item) => {
  if (item.siteName) return item.siteName.toLowerCase();
  try {
    return new URL(item.url).hostname.replace(/^www\./, "").toLowerCase();
  } catch {
    return "~"; // no site: after all the others
  }
};

const BY = {
  newest: (a, b) => (b.createdAt ?? 0) - (a.createdAt ?? 0),
  oldest: (a, b) => (a.createdAt ?? 0) - (b.createdAt ?? 0),
  title: (a, b) => (a.title ?? "").toLowerCase().localeCompare((b.title ?? "").toLowerCase()),
  // plain letter order, so that "~" (no site) comes after every name, as on the phone
  website: (a, b) => (siteOf(a) < siteOf(b) ? -1 : siteOf(a) > siteOf(b) ? 1 : 0),
};

/** Pinned saves lead (the last pinned first); the chosen order sorts the rest, and the newest breaks a tie. */
export function sortItems(list, mode) {
  const by = BY[mode] ?? BY[DEFAULT_SORT];
  return [...list].sort((a, b) => Number(!!b.isPinned) - Number(!!a.isPinned) || (a.isPinned ? (b.pinnedAt ?? 0) - (a.pinnedAt ?? 0) : 0) || by(a, b) || BY.newest(a, b));
}
