import assert from "node:assert/strict";
import test from "node:test";
import { pageKey, savedIn } from "../extension/src/core/duplicates.js";

test("the same page, however its address is written", () => {
  const key = pageKey("https://www.example.com/a/?utm_source=x");
  assert.equal(pageKey("http://example.com/a"), key);
  assert.notEqual(pageKey("https://example.com/a?v=2"), key);
  assert.notEqual(pageKey("https://example.com/b"), key);
  assert.equal(pageKey("chrome://extensions"), null);
  assert.equal(pageKey(null), null);
});

test("where a link is already saved", () => {
  const collections = { design: { id: "design" }, secret: { id: "secret", isPrivate: true } };
  const url = "https://example.com/a";
  const itemIndex = { 1: { u: url, c: "design" }, 2: { u: url, c: "design" }, 3: { u: url, c: "gone" } };
  const outbox = [{ record: { fields: { kind: "LINK", url, collectionId: "unsorted" } } }];
  assert.deepEqual(savedIn([url], { itemIndex, outbox, collections }), ["design", "unsorted"]);
  assert.deepEqual(savedIn(["https://example.com/other"], { itemIndex, outbox, collections }), []);
  assert.deepEqual(savedIn([null], { itemIndex, outbox, collections }), []);
});

test("a private collection is never named", () => {
  const collections = { secret: { id: "secret", isPrivate: true } };
  const itemIndex = { 1: { u: "https://example.com/a", c: "secret" } };
  assert.deepEqual(savedIn(["https://example.com/a"], { itemIndex, collections }), []);
});
