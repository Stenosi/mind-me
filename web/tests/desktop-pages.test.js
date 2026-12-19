import assert from "node:assert/strict";
import { test } from "node:test";
import { canRead, missingCount, missingSaves, readLink, tiktokInfo } from "../desktop/web/pages.js";

const reading = (answers) => {
  const asked = [];
  return { asked, read: async (url) => (asked.push(url), answers.find(([part]) => url.includes(part))?.[1] ?? { status: "error" }) };
};
const ok = (text, url) => ({ status: "ok", text, url });

test("YouTube: title and picture from oEmbed, the length from the page", async () => {
  const { asked, read } = reading([
    ["oembed", ok(JSON.stringify({ title: "A video", author_name: "Someone", thumbnail_url: "https://i.example/c.jpg" }))],
    ["watch", ok('<title>A video</title><meta itemprop="duration" content="PT3M12S">', "https://www.youtube.com/watch?v=1")],
  ]);
  const { status, info } = await readLink("https://music.youtube.com/watch?v=1", read);
  assert.equal(status, "ok");
  assert.deepEqual([info.title, info.author, info.siteName, info.durationMs, info.isVideo], ["A video", "Someone", "YouTube", 192_000, true]);
  assert.ok(asked[1].startsWith("https://www.youtube.com/watch"));
});

test("Vimeo gives the length in seconds; a refusal is told apart from an empty page", async () => {
  const { read } = reading([["vimeo.com/api", ok(JSON.stringify({ title: "Clip", duration: 61 }))]]);
  assert.equal((await readLink("https://vimeo.com/1", read)).info.durationMs, 61_000);
  assert.equal((await readLink("https://example.com/a", reading([["example", { status: "blocked" }]]).read)).status, "blocked");
  assert.equal((await readLink("https://example.com/a", reading([]).read)).status, "empty");
});

test("TikTok's data inside the page", () => {
  const data = { __DEFAULT_SCOPE__: { "webapp.video-detail": { itemInfo: { itemStruct: { desc: "Hello #x", author: { uniqueId: "me" }, video: { cover: "https://c.example/1", duration: 15 } } } } } };
  const info = tiktokInfo(`<script id="__UNIVERSAL_DATA_FOR_REHYDRATION__" type="application/json">${JSON.stringify(data)}</script>`);
  assert.deepEqual([info.title, info.author, info.durationMs], ["Hello #x", "@me", 15_000]);
  assert.equal(tiktokInfo("<html></html>"), null);
});

test("TikTok refusing the page: its service for programs is asked", async () => {
  const { asked, read } = reading([
    ["oembed", ok(JSON.stringify({ title: "Hello", author_name: "Me", thumbnail_url: "https://c.example/1" }))],
    ["/video/", { status: "blocked" }],
  ]);
  const { status, info } = await readLink("https://www.tiktok.com/@me/video/1", read);
  assert.deepEqual([status, info.title, info.siteName, asked.length], ["ok", "Hello", "TikTok", 2]);
});

test("Instagram and Threads are left to the extension", async () => {
  assert.equal(canRead("https://www.instagram.com/p/1/"), false);
  assert.equal(canRead("https://www.threads.net/@a/post/1"), false);
  const { asked, read } = reading([]);
  assert.equal((await readLink("https://www.instagram.com/p/1/", read)).status, "empty");
  assert.equal(asked.length, 0);
});

test("which saves miss something", () => {
  const items = [
    { id: "a", kind: "LINK", url: "https://example.com/x", title: "https://example.com/x" },
    { id: "b", kind: "LINK", url: "https://example.com/y", title: "Mine", thumbnailUrl: "https://e/1.jpg" },
    { id: "c", kind: "LINK", url: "https://youtu.be/1", title: "Video", createdAt: 5 },
    { id: "d", kind: "LINK", url: "https://instagram.com/p/1", title: "Instagram" },
    { id: "e", kind: "TEXT", title: "" },
  ];
  const previews = new Map([["c", {}]]);
  assert.deepEqual(missingSaves(items, previews, null, 1000).map((s) => s.id), ["a", "c"]);
  assert.equal(missingCount(items, previews, { tries: { a: { n: 3, last: 0 } } }, 1e12), 1);
});
