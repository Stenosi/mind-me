import assert from "node:assert/strict";
import { test } from "node:test";
import { activityByCollection, choices, KEY_CHARS, orderedCollections } from "../extension/src/core/collections.js";
import { draftFromContext, draftFromPage, draftFromTab, draftFromText, draftWithPage } from "../extension/src/core/draft.js";
import { buildItemRecord, collectionFromRecord, ITEM_FIELDS, itemEntryFromRecord, UNSORTED_ID } from "../extension/src/core/records.js";
import { argbToCss, cleanUrl, fileNameFromUrl, firstLine, hostOf, lightness, normalizeUrl, onCollectionColor } from "../extension/src/core/util.js";
import { resolveLanguage, t } from "../extension/src/i18n/index.js";

test("normalizeUrl accepts only http(s) addresses without spaces", () => {
  assert.equal(normalizeUrl(" https://example.com/a "), "https://example.com/a");
  assert.equal(normalizeUrl("ftp://example.com"), null);
  assert.equal(normalizeUrl("example.com"), null);
  assert.equal(normalizeUrl("https://exa mple.com"), null);
  assert.equal(normalizeUrl(""), null);
  assert.equal(normalizeUrl(null), null);
});

test("cleanUrl drops tracking parameters and keeps the rest", () => {
  const url = "https://www.instagram.com/reel/DfcLivcKdZB/?utm_source=ig_web_copy_link&xtok=abc&x=1#top";
  assert.equal(cleanUrl(url), "https://www.instagram.com/reel/DfcLivcKdZB/?x=1#top");
  assert.equal(cleanUrl("https://a.com/p?id=5&fbclid=zz"), "https://a.com/p?id=5");
  assert.equal(cleanUrl("not a url"), "not a url");
});

test("small helpers", () => {
  assert.equal(hostOf("https://www.example.com/x"), "example.com");
  assert.equal(fileNameFromUrl("https://a.com/img/cat%20photo.jpg?x=1"), "cat photo.jpg");
  assert.equal(firstLine("  first\nsecond", 80), "first");
  assert.equal(firstLine("x".repeat(100), 10), "xxxxxxxxxx");
  // 0xFFFFD166 as the Android app stores it (a negative Int)
  assert.equal(argbToCss(0xffffd166 | 0), "rgb(255 209 102)");
});

test("collections: steady order, keys 1..0 then letters, Unsorted last on Enter", () => {
  const cache = {};
  for (let i = 0; i < 13; i++) cache[`c${i}`] = { id: `c${i}`, name: `C${i}`, color: 0xff00ff00 | 0, sortOrder: 0, createdAt: 100 + i };
  const list = choices(cache, "Unsorted");
  assert.equal(list.length, 14);
  assert.deepEqual(list.slice(0, 11).map((c) => c.key), ["1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "q"]);
  assert.equal(list[0].name, "C0");
  assert.deepEqual([list.at(-1).id, list.at(-1).key], [UNSORTED_ID, "Enter"]);
  assert.equal(new Set(KEY_CHARS).size, KEY_CHARS.length);
  // an older collection stays first even if the cache holds it last
  const mixed = orderedCollections({ b: { id: "b", name: "B", sortOrder: 0, createdAt: 5 }, a: { id: "a", name: "A", sortOrder: 0, createdAt: 1 } });
  assert.deepEqual(mixed.map((c) => c.id), ["a", "b"]);
});

test("collections: the most recently used comes first (changed, or a save added), from any device or from here", () => {
  const cache = {
    old: { id: "old", name: "Old", sortOrder: 0, createdAt: 10, updatedAt: 10 },
    renamed: { id: "renamed", name: "Renamed", sortOrder: 0, createdAt: 5, updatedAt: 500 },
    busy: { id: "busy", name: "Busy", sortOrder: 0, createdAt: 1, updatedAt: 1 },
    here: { id: "here", name: "Here", sortOrder: 0, createdAt: 2, updatedAt: 2 },
  };
  const index = { a: { c: "busy", t: 900 }, b: { c: "busy", t: 100 }, c: { c: "gone", t: 99999 } };
  const activity = activityByCollection(cache, index, { here: 1200, gone: 5 });
  assert.deepEqual(activity, { old: 10, renamed: 500, busy: 900, here: 1200 });
  const list = choices(cache, "Unsorted", activity);
  assert.deepEqual(list.map((c) => c.id), ["here", "busy", "renamed", "old", "unsorted"]);
  assert.deepEqual(list.map((c) => c.key), ["1", "2", "3", "4", "Enter"]);
  // with no activity at all the order is the old steady one
  assert.deepEqual(orderedCollections({ b: { id: "b", name: "B", sortOrder: 0, createdAt: 5 }, a: { id: "a", name: "A", sortOrder: 0, createdAt: 1 } }).map((c) => c.id), ["a", "b"]);
});

test("a save file becomes an entry (collection and time added); a deleted one does not", () => {
  assert.deepEqual(itemEntryFromRecord({ rev: 7, fields: { collectionId: "c1", createdAt: 123, updatedAt: 999 } }), { c: "c1", t: 123, rev: 7, u: null, ti: false, th: false });
  // a link also remembers its address and whether its title or picture is missing
  assert.deepEqual(itemEntryFromRecord({ rev: 8, fields: { collectionId: "c1", createdAt: 1, kind: "LINK", url: "https://a.com/x", title: "Instagram", thumbnailUrl: null } }), { c: "c1", t: 1, rev: 8, u: "https://a.com/x", ti: true, th: false });
  assert.equal(itemEntryFromRecord({ deleted: true, rev: 8, fields: { collectionId: "c1" } }), null);
  assert.equal(itemEntryFromRecord(null), null);
});

test("a collection file becomes a collection; deleted and system ones do not", () => {
  const record = { deleted: false, rev: 12, device: "d", fields: { id: "c1", name: "Music", color: -1, icon: "headphones", isSystem: false, sortOrder: 2, createdAt: 9 } };
  assert.deepEqual(collectionFromRecord(record), { id: "c1", name: "Music", color: -1, icon: "headphones", parentId: null, isPinned: false, isPrivate: false, sortOrder: 2, createdAt: 9, updatedAt: 0, rev: 12, device: "d" });
  assert.equal(collectionFromRecord({ ...record, deleted: true }), null);
  assert.equal(collectionFromRecord({ ...record, fields: { ...record.fields, isSystem: true } }), null);
});

test("the file for a new save has every field the Android app reads", () => {
  const draft = draftFromPage(
    { url: "https://youtu.be/x", title: "A video", description: "d", image: "https://i.ytimg.com/1.jpg", siteName: "YouTube", author: "me", favicon: "https://youtube.com/favicon.ico", isVideo: true },
    { url: "https://youtu.be/x?utm_source=a", title: "tab", favIconUrl: "" },
  );
  const record = buildItemRecord(draft, { id: "11111111-1111-1111-1111-111111111111", collectionId: "c1", device: "dev", clock: 1700000000000, now: 1700000000123 });
  assert.equal(record.v, 1);
  assert.equal(record.entity, "item");
  assert.equal(record.key, record.fields.id);
  assert.equal(record.deleted, false);
  assert.equal(record.rev, 1700000000000);
  // every tracked field has a clock value, and the file never carries a path from this computer
  assert.deepEqual(Object.keys(record.fieldRevs), ITEM_FIELDS);
  assert.equal("filePath" in record.fields, false);
  assert.equal("thumbnailLocal" in record.fields, false);
  // what the Android reader requires (Records.itemFromJson)
  for (const key of ["id", "kind", "collectionId", "createdAt", "updatedAt"]) assert.ok(record.fields[key] !== undefined && record.fields[key] !== null, key);
  assert.equal(record.fields.kind, "LINK");
  assert.equal(record.fields.mime, "video/link");
  assert.equal(record.fields.isPending, true);
  assert.equal(record.fields.url, "https://youtu.be/x");
});

test("drafts: tab, pasted link, right-click", () => {
  assert.equal(draftFromTab({ url: "chrome://extensions", title: "x" }), null);
  const tab = draftFromTab({ url: "https://a.com/p?utm_medium=x", title: "Hello", favIconUrl: "https://a.com/i.png" });
  assert.equal(tab.url, "https://a.com/p");
  assert.equal(tab.title, "Hello");

  const pasted = draftFromText("https://a.com/x");
  assert.equal(pasted.title, pasted.url); // the phone then looks up the real title and picture
  assert.equal(draftFromText("hello"), null);

  const link = draftFromContext("link", { linkUrl: "https://a.com/l?utm_source=z" }, null);
  assert.deepEqual([link.url, link.title], ["https://a.com/l", "https://a.com/l"]);

  const image = draftFromContext("image", { srcUrl: "https://a.com/img/cat.png", pageUrl: "https://a.com/page" }, null);
  assert.equal(image.thumbnailUrl, "https://a.com/img/cat.png");
  assert.equal(image.title, "cat.png");
  assert.equal(image.notes, "https://a.com/page");
  assert.equal(draftFromContext("image", { srcUrl: "data:image/png;base64,AAA" }, null), null);

  const video = draftFromContext("video", { srcUrl: "https://a.com/v.mp4" }, null);
  assert.equal(video.mime, "video/link");
  assert.equal(draftFromContext("video", { srcUrl: "blob:https://a.com/1" }, null), null);

  const text = draftFromContext("selection", { selectionText: "First line\nsecond", pageUrl: "https://a.com/page?utm_source=x" }, { favIconUrl: "https://a.com/i.png" });
  assert.deepEqual([text.kind, text.title, text.description], ["TEXT", "First line", "First line\nsecond"]);
  // the text keeps the page it came from: address, site and icon (the picture comes when the page is read)
  assert.deepEqual([text.url, text.siteName, text.favicon, text.notes], ["https://a.com/page", "a.com", "https://a.com/i.png", null]);
  assert.equal(draftFromContext("selection", { selectionText: "  " }, null), null);

  const withPage = draftWithPage(text, { url: "https://a.com/page?fbclid=1", image: "https://a.com/cover.jpg", favicon: "https://a.com/f.ico", siteName: "A Magazine", author: "Ann" }, null);
  assert.deepEqual([withPage.title, withPage.description], ["First line", "First line\nsecond"]); // the words stay as they are
  assert.deepEqual([withPage.url, withPage.thumbnailUrl, withPage.favicon, withPage.siteName, withPage.author], ["https://a.com/page", "https://a.com/cover.jpg", "https://a.com/f.ico", "A Magazine", "Ann"]);
  assert.equal(draftWithPage(text, null, null), text);
});

test("language: auto follows the browser, choices stay", () => {
  assert.equal(resolveLanguage("auto", "it-IT"), "it");
  assert.equal(resolveLanguage("auto", "en-GB"), "en");
  assert.equal(resolveLanguage("auto", "fr"), "en");
  assert.equal(resolveLanguage("it", "en-US"), "it");
  assert.equal(t("pending_waiting", 3), "3 waiting to be sent");
});

test("icons turn light on dark collection colours, with the same threshold as the app (L* 60)", () => {
  assert.equal(Math.round(lightness(0xff000000 | 0)), 0);
  assert.equal(Math.round(lightness(0xffffffff | 0)), 100);
  assert.equal(onCollectionColor(0xff8e1b34 | 0), "#ffffff"); // Bordeaux
  assert.equal(onCollectionColor(0xff24272d | 0), "#ffffff"); // Grafite
  assert.equal(onCollectionColor(0xff4a90e2 | 0), "#ffffff"); // Blu (L* about 59)
  assert.equal(onCollectionColor(0xffff5c5c | 0), "#111111"); // Rosso (L* about 62)
  assert.equal(onCollectionColor(0xfff5c518 | 0), "#111111"); // Giallo
  assert.equal(onCollectionColor(0xffddc0e4 | 0), "#111111");
});
