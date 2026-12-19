// The library of the Windows app, built from files like those the Android app writes.
import test from "node:test";
import assert from "node:assert/strict";
import { shortcutFrom, shortcutLabel } from "../desktop/web/keys.js";
import { newSave, stamp } from "../desktop/web/save.js";
import { ALL, UNSORTED, buildLibrary, findEverything, pictureFiles, pictureOf, playTime, visibleItems } from "../desktop/web/library.js";

const record = (fields, deleted = false) => ({ v: 1, deleted, fields });
const collection = (id, name, more = {}) => record({ id, name, color: -11930, icon: "folder", ...more });
const item = (id, collectionId, more = {}) => record({ id, collectionId, kind: "LINK", url: `https://www.example.com/${id}`, title: id, createdAt: 1, ...more });

const RECORDS = {
  "c_old.json": collection("old", "Books"),
  "c_new.json": collection("new", "Travel"),
  "c_pin.json": collection("pin", "Work", { isPinned: true }),
  "c_secret.json": collection("secret", "Secret", { isPrivate: true }),
  "c_gone.json": record(null, true),
  "i_a.json": item("a", "old", { title: "Città di mare", createdAt: 10 }),
  "i_b.json": item("b", "new", { createdAt: 20 }),
  "i_c.json": item("c", "new", { createdAt: 5, isPinned: true, pinnedAt: 6 }),
  "i_d.json": item("d", "secret", { title: "hidden words" }),
  "i_e.json": item("e", UNSORTED),
  "i_f.json": item("f", "not-here-yet"),
  "i_g.json": record(null, true),
  "t_t1.json": record({ id: "t1", name: "estate" }),
  "l_a_t1.json": record({ exists: true }),
  "l_b_t1.json": record(null, true),
};

test("pinned collections come first, then the ones with the latest save", () => {
  assert.deepEqual(buildLibrary(RECORDS).collections.map((c) => c.id), ["pin", "new", "old", "secret"]);
});

test("a private collection shows nothing of its saves, not even in search", () => {
  const library = buildLibrary(RECORDS);
  assert.equal(library.collections.find((c) => c.id === "secret").count, 0);
  assert.ok(!library.items.some((i) => i.id === "d"));
  assert.equal(visibleItems(library, ALL, "hidden").length, 0);
});

test("deleted saves and saves of unknown collections are left out; unsorted ones stay", () => {
  const library = buildLibrary(RECORDS);
  assert.deepEqual(library.items.map((i) => i.id), ["c", "b", "a", "e"]);
  assert.equal(library.unsorted, 1);
});

test("search ignores case and accents, looks at tags and collection names, and wants every word", () => {
  const library = buildLibrary(RECORDS);
  const found = (query) => visibleItems(library, "new", query).map((i) => i.id);
  assert.deepEqual(found("CITTA mare"), ["a"]);
  assert.deepEqual(found("estate"), ["a"]);
  assert.deepEqual(found("travel"), ["c", "b"]);
  assert.deepEqual(found("citta travel"), []);
  assert.deepEqual(found(""), ["c", "b"]);
});

test("the picture comes from Drive's preview first, then from the web", () => {
  const id = "11111111-2222-3333-4444-555555555555";
  const pictures = pictureFiles([{ id: "x", name: `p_${id}.jpg` }]);
  assert.equal(pictureOf({ id, thumbnailUrl: "https://a.example/p.jpg" }, pictures).drive.id, "x");
  assert.equal(pictureOf({ id: "other", thumbnailUrl: "https://a.example/p.jpg" }, pictures).web, "https://a.example/p.jpg");
  assert.equal(pictureOf({ id: "other", thumbnailUrl: "http://a.example/p.jpg" }, pictures), null);
});

test("lengths are written as the phone writes them", () => {
  assert.equal(playTime(65000), "1:05");
  assert.equal(playTime(3_600_000), "1:00:00");
  assert.equal(playTime(null), "");
});

test("the quick search puts matching collections before saves and never shows a private one", () => {
  const library = buildLibrary(RECORDS);
  const names = (query, withCollections = true) => findEverything(library, query, withCollections).map((r) => r.collection?.name ?? r.item.id);
  assert.deepEqual(names("travel"), ["Travel", "c", "b"]);
  assert.deepEqual(names("travel", false), ["c", "b"]);
  assert.deepEqual(names("secret"), []);
  assert.deepEqual(names("").slice(0, 3), ["Work", "Travel", "Books"]);
});

test("a shortcut needs Ctrl, Alt or Win and a real key, and is written as people say it", () => {
  const press = (code, more = {}) => shortcutFrom({ code, ctrlKey: false, altKey: false, shiftKey: false, metaKey: false, ...more });
  assert.equal(press("KeyK", { ctrlKey: true, altKey: true }), "Control+Alt+KeyK");
  assert.equal(press("Space", { metaKey: true, shiftKey: true }), "Shift+Super+Space");
  assert.equal(press("KeyK"), null);
  assert.equal(press("KeyK", { shiftKey: true }), null);
  assert.equal(press("ControlLeft", { ctrlKey: true }), null);
  assert.equal(shortcutLabel("Control+Alt+KeyK"), "Ctrl+Alt+K");
  assert.equal(shortcutLabel("Super+Digit1"), "Win+1");
});

test("once Windows has said yes, private saves are there like the others", () => {
  const library = buildLibrary(RECORDS, true);
  assert.equal(library.collections.find((c) => c.id === "secret").count, 1);
  assert.deepEqual(visibleItems(library, ALL, "hidden").map((i) => i.id), ["d"]);
  assert.ok(findEverything(library, "secret", true).some((r) => r.collection?.id === "secret"));
});

test("a save made on the PC has the form the phone reads, and no title means the address", () => {
  const stamped = { id: "0f8fad5b-d9cb-469f-a165-70867728950e", device: "pc", clock: 50, now: 40 };
  const { name, record } = newSave({ link: " https://example.com/a?utm_source=x&b=1 ", title: "  ", notes: "", collectionId: "old" }, stamped);
  assert.equal(name, `i_${stamped.id}.json`);
  assert.deepEqual([record.v, record.entity, record.key, record.deleted, record.rev, record.device], [1, "item", stamped.id, false, 50, "pc"]);
  assert.equal(record.fields.url, "https://example.com/a?b=1");
  assert.equal(record.fields.title, record.fields.url);
  assert.deepEqual([record.fields.kind, record.fields.notes, record.fields.collectionId, record.fields.createdAt], ["LINK", null, "old", 40]);
  assert.equal(record.fieldRevs.collectionId, 50);
  assert.equal(buildLibrary({ ...RECORDS, [name]: record }).collections.find((c) => c.id === "old").count, 2);
  assert.equal(newSave({ link: "not a link", collectionId: "old" }, stamped), null);
});

test("the clock of this computer only goes up and the device stays the same", () => {
  const values = new Map();
  const storage = { getItem: (k) => values.get(k) ?? null, setItem: (k, v) => values.set(k, v) };
  const first = stamp(storage, 1000);
  const second = stamp(storage, 500);
  assert.deepEqual([first.clock, second.clock], [1000, 1001]);
  assert.equal(first.device, second.device);
  assert.notEqual(first.id, second.id);
});

test("how full the Google account is", async () => {
  const { readSpace, spaceText } = await import("../desktop/web/library.js");
  const gb = 1024 ** 3;
  assert.deepEqual(readSpace({ limit: String(15 * gb), usage: String(3 * gb) }), { used: 3 * gb, free: 12 * gb, full: 0.2 });
  assert.deepEqual(readSpace({ usage: String(gb) }), { used: gb, free: null, full: null });
  assert.equal(readSpace({}), null);
  assert.equal(readSpace(null), null);
  assert.equal(spaceText(15 * gb, "en"), "15 GB");
  assert.equal(spaceText(9.3 * gb, "it"), "9,3 GB");
});
