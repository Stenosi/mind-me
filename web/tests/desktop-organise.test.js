import { test } from "node:test";
import assert from "node:assert/strict";
import {
  COLLECTION_COLORS, COLLECTION_ICONS, NAME_MAX, TAG_MAX, addTagPlan, cleanTag, collectionChanges, linkFile, newCollection, sortItems, tagColor, tagsIn,
} from "../desktop/web/organise.js";
import { applyEdit } from "../desktop/web/edit.js";
import { buildLibrary, fileGroup, pictureFiles, pictureOf } from "../desktop/web/library.js";
import { ICONS } from "../extension/src/ui/icons.js";

const ids = { id: "T1", device: "pc", clock: 500, now: 500 };

test("the picker offers the phone's 27 colours and icons the app can draw", () => {
  assert.equal(COLLECTION_COLORS.length, 27);
  assert.equal(new Set(COLLECTION_COLORS).size, 27);
  assert.equal(COLLECTION_COLORS[0], 0xffff9b9b | 0); // stored as the signed number Android gives
  for (const key of COLLECTION_ICONS) assert.ok(ICONS[key], key);
});

test("a new collection is the file the phone reads", () => {
  const { name, record } = newCollection({ name: `  ${"x".repeat(60)}  `, color: COLLECTION_COLORS[11], icon: "book", isPrivate: true }, { ...ids, id: "C1" });
  assert.equal(name, "c_C1.json");
  assert.deepEqual([record.v, record.entity, record.key, record.deleted, record.rev, record.device], [1, "collection", "C1", false, 500, "pc"]);
  assert.equal(record.fields.name.length, NAME_MAX);
  assert.deepEqual([record.fields.isPrivate, record.fields.isSystem, record.fields.parentId, record.fields.isPinned, record.fields.createdAt], [true, false, null, false, 500]);
  assert.deepEqual(Object.keys(record.fieldRevs), ["name", "color", "icon", "parentId", "isPinned", "isPrivate", "sortOrder"]);
  assert.equal(newCollection({ name: "   ", color: 1, icon: "book" }, ids), null);
});

test("changing a collection sends only what changed", () => {
  const there = { name: "Music", color: 5, icon: "book", isPrivate: false };
  assert.deepEqual(collectionChanges(there, { name: "Music ", color: 5, icon: "book", isPrivate: false }), {});
  assert.deepEqual(collectionChanges(there, { name: "Jazz", color: 6, icon: "book", isPrivate: true }), { name: "Jazz", color: 6, isPrivate: true });
  assert.deepEqual(collectionChanges(there, { name: " ", color: 6, icon: "x", isPrivate: true }), {});
  assert.deepEqual(collectionChanges({ ...there, isPrivate: undefined }, { ...there, isPrivate: false }), {});
});

test("a tag is written as the phone keeps it", () => {
  assert.equal(cleanTag("  # design "), "design");
  assert.equal(cleanTag("#"), "");
  assert.equal(cleanTag("y".repeat(50)).length, TAG_MAX);
});

const tagRecord = (id, name, deleted = false) => ({ v: 1, entity: "tag", key: id, deleted, rev: 1, device: "phone", fieldRevs: {}, ...(deleted ? {} : { fields: { id, name, color: null } }) });
const linkRecord = (item, tag, deleted = false) => ({ v: 1, entity: "item_tag", key: `${item}|${tag}`, deleted, rev: 100, device: "phone", fieldRevs: { exists: 100 }, ...(deleted ? {} : { fields: { exists: true } }) });

test("a new tag makes the tag and its link; a known one (any case) only the link", () => {
  const made = addTagPlan({}, "S1", "#Design", ids);
  assert.deepEqual(made.saves.map((s) => s.name), ["t_T1.json", "l_S1_T1.json"]);
  const [tag, link] = made.saves.map((s) => s.record);
  assert.deepEqual([tag.entity, tag.fields, Object.keys(tag.fieldRevs)], ["tag", { id: "T1", name: "Design", color: tagColor("Design", null) }, ["name", "color"]]);
  assert.deepEqual([link.entity, link.key, link.deleted, link.fields, link.fieldRevs], ["item_tag", "S1|T1", false, { exists: true }, { exists: 500 }]);

  const records = { "t_K.json": tagRecord("K", "Design") };
  const known = addTagPlan(records, "S1", "design", ids);
  assert.deepEqual(known.saves.map((s) => s.name), ["l_S1_K.json"]);
  assert.equal(known.tag.id, "K");
  assert.equal(addTagPlan(records, "S1", "  # ", ids), null);
});

test("giving a tag again does nothing; after it was removed, the link comes back", () => {
  const records = { "t_K.json": tagRecord("K", "Design"), [linkFile("S1", "K")]: linkRecord("S1", "K") };
  assert.equal(addTagPlan(records, "S1", "Design", ids), null);
  const removed = { ...records, [linkFile("S1", "K")]: linkRecord("S1", "K", true) };
  const again = addTagPlan(removed, "S1", "Design", ids);
  assert.deepEqual([again.saves.length, again.revive], [0, ["l_S1_K.json"]]);

  const back = applyEdit({ ...linkRecord("S1", "K", true), rev: 300 }, { name: "l_S1_K.json", clock: 400, device: "pc", now: 400, revive: true });
  assert.deepEqual([back.deleted, back.fields, back.fieldRevs, back.rev, back.device], [false, { exists: true }, { exists: 400 }, 400, "pc"]);
  // removed on another device after this was done: it stays removed
  assert.equal(applyEdit({ ...linkRecord("S1", "K", true), rev: 900 }, { name: "x", clock: 400, device: "pc", now: 400, revive: true }), null);
  assert.equal(applyEdit(linkRecord("S1", "K"), { name: "x", clock: 400, device: "pc", now: 400, revive: true }), null);
});

test("tags of deleted records are not offered", () => {
  assert.deepEqual(tagsIn({ "t_a.json": tagRecord("a", "Zed"), "t_b.json": tagRecord("b", "Alpha"), "t_c.json": tagRecord("c", "", true) }).map((t) => t.name), ["Alpha", "Zed"]);
});

test("the library lists the tags in use, with their links, and leaves out those of closed collections", () => {
  const item = (id, collectionId) => ({ v: 1, entity: "item", key: id, deleted: false, rev: 1, fieldRevs: {}, fields: { id, collectionId, title: id, kind: "LINK", createdAt: 1 } });
  const collection = (id, isPrivate) => ({ v: 1, entity: "collection", key: id, deleted: false, rev: 1, fieldRevs: {}, fields: { id, name: id, color: 1, icon: "book", isPrivate, createdAt: 1 } });
  const records = {
    "c_open.json": collection("open", false), "c_secret.json": collection("secret", true),
    "i_a.json": item("a", "open"), "i_b.json": item("b", "open"), "i_s.json": item("s", "secret"),
    "t_1.json": tagRecord("1", "Zeta"), "t_2.json": tagRecord("2", "Alpha"), "t_3.json": tagRecord("3", "Hidden"),
    [linkFile("a", "1")]: linkRecord("a", "1"), [linkFile("b", "1")]: linkRecord("b", "1"), [linkFile("a", "2")]: linkRecord("a", "2"),
    [linkFile("s", "3")]: linkRecord("s", "3"), [linkFile("b", "2")]: linkRecord("b", "2", true),
  };
  const library = buildLibrary(records);
  assert.deepEqual(library.tagList, [{ id: "2", name: "Alpha", color: tagColor("Alpha"), count: 1 }, { id: "1", name: "Zeta", color: tagColor("Zeta"), count: 2 }]);
  const a = library.items.find((i) => i.id === "a");
  assert.deepEqual([a.tags, a.tagLinks], [["Alpha", "Zeta"], [{ id: "2", name: "Alpha", color: tagColor("Alpha") }, { id: "1", name: "Zeta", color: tagColor("Zeta") }]]);
  assert.equal(library.items.find((i) => i.id === "b").tagLinks.length, 1); // the removed link is not there
  assert.equal(buildLibrary(records, true).tagList.length, 3);
});

test("the order of the saves: pinned first, then the chosen order", () => {
  const list = [
    { id: "old", title: "banana", createdAt: 1, url: "https://b.example/x" },
    { id: "new", title: "Apple", createdAt: 3, siteName: "Zed" },
    { id: "mid", title: "cherry", createdAt: 2 },
    { id: "pin", title: "zzz", createdAt: 0, isPinned: true, pinnedAt: 9 },
  ];
  const order = (mode) => sortItems(list, mode).map((i) => i.id);
  assert.deepEqual(order("newest"), ["pin", "new", "mid", "old"]);
  assert.deepEqual(order("oldest"), ["pin", "old", "mid", "new"]);
  assert.deepEqual(order("title"), ["pin", "new", "old", "mid"]);
  assert.deepEqual(order("website"), ["pin", "old", "new", "mid"]); // b.example, Zed, then no site
  assert.deepEqual(order("nonsense"), order("newest"));
});

test("files have the family of their name or type", () => {
  const file = (title, mime, kind = "FILE") => ({ kind, title, mime });
  assert.equal(fileGroup(file("budget.XLSX")), "spreadsheet");
  assert.equal(fileGroup(file("a.epub")), "ebook");
  assert.equal(fileGroup(file("noext", "text/calendar")), "calendar");
  assert.equal(fileGroup(file("noext", "model/gltf-binary")), "model");
  assert.equal(fileGroup(file("pic.svg", "image/svg+xml", "IMAGE")), "design");
  assert.equal(fileGroup(file("photo.jpg", "image/jpeg", "IMAGE")), null);
  assert.equal(fileGroup(file("tune.mp3", "audio/mpeg", "AUDIO")), null);
  assert.equal(fileGroup({ kind: "LINK", title: "x.zip" }), null);
});

test("a drawing is shown by its icon, not downloaded as a picture", () => {
  const id = "11111111-1111-1111-1111-111111111111";
  const files = [{ name: `f_${id}_logo.svg`, id: "F", size: 100 }];
  const pictures = pictureFiles(files);
  assert.equal(pictureOf({ id, kind: "IMAGE", title: "logo.svg", mime: "image/svg+xml" }, pictures), null);
  assert.deepEqual(pictureOf({ id, kind: "IMAGE", title: "photo.png", mime: "image/png" }, pictureFiles([{ name: `f_${id}_photo.png`, id: "F", size: 100 }])), { drive: { name: `f_${id}_photo.png`, id: "F", size: 100 }, mime: "image/png" });
});

test("a tag has the colour the phone gives it: its own, or one of eight picked from its name", () => {
  const argb = (rgb) => (0xff000000 | rgb) | 0;
  // Java's "a".hashCode() is 97 and "ab".hashCode() 3105: both land on slot 1 of 8, "b" (98) on slot 2
  assert.equal(tagColor("a"), argb(0xff5c8a));
  assert.equal(tagColor("ab"), argb(0xff5c8a));
  assert.equal(tagColor("b"), argb(0xb07fff));
  assert.equal(tagColor("A"), tagColor("a")); // the name is lower-cased first
  assert.equal(tagColor("anything", argb(0x123456)), argb(0x123456)); // its own colour wins
  assert.equal(tagColor("anything", null), tagColor("anything"));
  // a long name overflows the 32 bits of Java's hash and still comes out as a slot
  assert.ok(COLLECTION_COLORS.length && tagColor("a very long tag name that overflows the hash of the name") !== undefined);
});

test("tags of the records carry their own colour when they have one", () => {
  const records = { "t_a.json": { v: 1, entity: "tag", key: "a", deleted: false, rev: 1, fields: { id: "a", name: "Zed", color: -123456 } } };
  assert.deepEqual(tagsIn(records), [{ id: "a", name: "Zed", color: -123456 }]);
});
