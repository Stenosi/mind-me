import test from "node:test";
import assert from "node:assert/strict";
import { buildPatch, pickCandidates, readDurationMs } from "../extension/src/core/recover.js";
import { isInstagramVideo, itemEntryFromRecord } from "../extension/src/core/records.js";

const record = (url, extra = {}) => ({ rev: 1, fields: { kind: "LINK", url, title: "A title", collectionId: "c", createdAt: 1, thumbnailUrl: "x", ...extra } });

test("the length comes from the page's tags, in seconds", () => {
  assert.equal(readDurationMs('<meta property="og:video:duration" content="12.5">'), 12500);
});

test("the length in the page's data is used only when all of it agrees", () => {
  assert.equal(readDurationMs('{"video_duration":31.2,"x":1,"video_duration": 31.2}'), 31200);
  assert.equal(readDurationMs('{"video_duration":31.2},{"video_duration":8}'), null);
  assert.equal(readDurationMs("<html></html>"), null);
});

test("only Instagram videos without a length are marked", () => {
  assert.ok(isInstagramVideo("https://www.instagram.com/reel/abc/"));
  assert.ok(isInstagramVideo("https://instagram.com/someone/tv/abc/"));
  assert.ok(!isInstagramVideo("https://www.instagram.com/p/abc/"));
  assert.ok(!isInstagramVideo("https://notinstagram.com/reel/abc/"));
  assert.equal(itemEntryFromRecord(record("https://www.instagram.com/reel/a/")).nd, true);
  assert.equal(itemEntryFromRecord(record("https://www.instagram.com/reel/a/", { durationMs: 5 })).nd, undefined);
});

test("saves with nothing come before those that only lack the length", () => {
  const index = {
    onlyLength: { u: "https://www.instagram.com/reel/a/", t: 9, ti: false, th: true, nd: true },
    bare: { u: "https://example.com/", t: 1, ti: true, th: false },
    complete: { u: "https://example.com/b", t: 5, ti: false, th: true },
  };
  assert.deepEqual(pickCandidates(index, [], null, 0).map((c) => c.id), ["bare", "onlyLength"]);
});

test("the length is filled in only when it is missing", () => {
  const info = { durationMs: 4000 };
  const patched = buildPatch(record("https://www.instagram.com/reel/a/"), info, { clock: 7, device: "pc" });
  assert.equal(patched.fields.durationMs, 4000);
  assert.equal(patched.fieldRevs.durationMs, 7);
  assert.equal(buildPatch(record("https://www.instagram.com/reel/a/", { durationMs: 1 }), info, { clock: 7, device: "pc" }), null);
});
