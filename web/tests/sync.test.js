import assert from "node:assert/strict";
import { beforeEach, test } from "node:test";
import { installFakeChrome, installFakeDrive } from "./helpers.js";
import { buildItemRecord } from "../extension/src/core/records.js";
import { deviceId, mutate, nextClock, get, set } from "../extension/src/core/store.js";
import { syncNow } from "../extension/src/core/sync.js";
import { draftFromText } from "../extension/src/core/draft.js";

const collectionFile = (id, name, rev) => ({
  id: `drive-${id}`, name: `c_${id}.json`, appProperties: { rev: String(rev), device: "phone" },
  body: JSON.stringify({ v: 1, entity: "collection", key: id, deleted: false, rev, device: "phone", fieldRevs: {}, fields: { id, name, color: -1, icon: "folder", isSystem: false, sortOrder: 0, createdAt: rev } }),
});

let chromeState;
beforeEach(() => { chromeState = installFakeChrome(); });

test("the clock only goes up, even when the computer's time does not", async () => {
  const a = await nextClock();
  const b = await nextClock();
  const c = await nextClock(b + 5000);
  assert.ok(a < b && b < c);
  assert.ok(c > b + 5000);
  assert.equal(await deviceId(), await deviceId());
});

test("not connected: nothing is sent, nothing breaks", async () => {
  const drive = installFakeDrive();
  const result = await syncNow();
  assert.deepEqual([result.ok, result.reason], [false, "not-connected"]);
  assert.equal(drive.log.length, 0);
});

test("connected: reads the collections and sends the saves, in the form the phone reads", async () => {
  const drive = installFakeDrive([collectionFile("c1", "Music", 10), collectionFile("c2", "Tech", 20)]);
  await set({ connected: true });
  const draft = draftFromText("https://example.com/post");
  const record = buildItemRecord(draft, { id: "22222222-2222-2222-2222-222222222222", collectionId: "c1", device: "ext", clock: 777, now: 888 });
  await mutate("outbox", [], (list) => [...list, { id: "22222222-2222-2222-2222-222222222222", record, pushed: false, previewUrl: null, previewState: "none", tries: 0 }]);

  const result = await syncNow();
  assert.deepEqual([result.ok, result.collections, result.pushed], [true, 2, 1]);
  assert.deepEqual(Object.values(await get("collections", {})).map((c) => c.name).sort(), ["Music", "Tech"]);

  const sent = [...drive.files.values()].find((f) => f.name === "i_22222222-2222-2222-2222-222222222222.json");
  assert.ok(sent, "the save was uploaded");
  assert.deepEqual(sent.parents, ["appDataFolder"]);
  assert.deepEqual(sent.appProperties, { rev: "777", device: "ext" });
  assert.deepEqual(JSON.parse(sent.body), record);
  assert.deepEqual(await get("outbox", []), []); // done saves leave the outbox
  assert.ok((await get("lastSync", 0)) > 0);
});

const itemFile = (id, collectionId, createdAt, rev, deleted = false) => ({
  id: `drive-${id}`, name: `i_${id}.json`, appProperties: { rev: String(rev), device: "phone" },
  body: JSON.stringify({ v: 1, entity: "item", key: id, deleted, rev, device: "phone", fieldRevs: {}, fields: deleted ? undefined : { id, collectionId, createdAt, updatedAt: createdAt } }),
});

test("the saves are read only to know where and when each was added, and only what changed is read again", async () => {
  const drive = installFakeDrive([collectionFile("c1", "Music", 10), itemFile("a", "c1", 500, 1), itemFile("b", "c1", 900, 2), itemFile("z", "c1", 50, 3, true)]);
  await set({ connected: true });
  await syncNow();
  assert.deepEqual(await get("itemIndex", {}), { a: { c: "c1", t: 500, rev: 1, u: null, ti: false, th: false }, b: { c: "c1", t: 900, rev: 2, u: null, ti: false, th: false } });

  const before = drive.log.filter((line) => line.includes("alt=media")).length;
  await syncNow();
  assert.equal(drive.log.filter((line) => line.includes("alt=media")).length, before, "nothing changed, nothing downloaded");

  drive.files.set("drive-a", itemFile("a", "c2", 500, 5)); // moved to another collection from the phone
  drive.files.delete("drive-b"); // removed
  await syncNow();
  assert.deepEqual(await get("itemIndex", {}), { a: { c: "c2", t: 500, rev: 5, u: null, ti: false, th: false } });
});

test("a deleted or removed collection disappears from the list", async () => {
  const gone = collectionFile("c1", "Old", 5);
  const drive = installFakeDrive([gone, collectionFile("c2", "Tech", 6)]);
  await set({ connected: true });
  await syncNow();
  assert.equal(Object.keys(await get("collections", {})).length, 2);

  const marked = JSON.parse(gone.body);
  marked.deleted = true;
  marked.rev = 9;
  drive.files.set("drive-c1", { ...gone, appProperties: { rev: "9", device: "phone" }, body: JSON.stringify(marked) });
  await syncNow();
  assert.deepEqual(Object.keys(await get("collections", {})), ["c2"]);

  drive.files.delete("drive-c2");
  await syncNow();
  assert.deepEqual(Object.keys(await get("collections", {})), []);
});

test("a send that was cut off before is completed, not duplicated", async () => {
  const id = "33333333-3333-3333-3333-333333333333";
  const drive = installFakeDrive([{ id: "already", name: `i_${id}.json`, appProperties: { rev: "1" }, body: "{}" }]);
  await set({ connected: true });
  const record = buildItemRecord(draftFromText("https://example.com/x"), { id, collectionId: "unsorted", device: "ext", clock: 5, now: 6 });
  await mutate("outbox", [], (list) => [...list, { id, record, pushed: false, previewUrl: null, previewState: "none", tries: 0 }]);
  await syncNow();
  assert.equal([...drive.files.values()].filter((f) => f.name === `i_${id}.json`).length, 1);
  assert.equal(drive.files.get("already").appProperties.rev, "5");
});

test("a picture that cannot be read is given up after three tries and the save still goes", async () => {
  const id = "44444444-4444-4444-4444-444444444444";
  const drive = installFakeDrive();
  await set({ connected: true });
  const draft = { ...draftFromText("https://example.com/y"), thumbnailUrl: "https://cdn.example.com/missing.jpg" };
  const record = buildItemRecord(draft, { id, collectionId: "unsorted", device: "ext", clock: 5, now: 6 });
  await mutate("outbox", [], (list) => [...list, { id, record, pushed: false, previewUrl: draft.thumbnailUrl, previewState: "todo", tries: 0 }]);

  await syncNow();
  let [entry] = await get("outbox", []);
  assert.deepEqual([entry.pushed, entry.previewState, entry.tries], [true, "todo", 1]);
  await syncNow();
  await syncNow();
  assert.deepEqual(await get("outbox", []), []);
  assert.ok([...drive.files.values()].some((f) => f.name === `i_${id}.json`));
  assert.ok(![...drive.files.values()].some((f) => f.name === `p_${id}.jpg`));
});

test("a Drive failure keeps the saves and says that sign-in is needed on 401", async () => {
  installFakeDrive();
  chromeState.local.outbox = [{ id: "x", record: { rev: 1, device: "d" }, pushed: false, previewUrl: null, previewState: "none", tries: 0 }];
  globalThis.fetch = async () => new Response("denied", { status: 401 });
  await set({ connected: true });
  const result = await syncNow();
  assert.deepEqual([result.ok, result.needsSignIn], [false, true]);
  assert.equal((await get("outbox", [])).length, 1);
  assert.equal(await get("needsSignIn", false), true);
});

test("two saves made at the same moment are both kept", async () => {
  await Promise.all(Array.from({ length: 20 }, (_, i) => mutate("outbox", [], (list) => [...list, { id: String(i) }])));
  assert.equal((await get("outbox", [])).length, 20);
});
