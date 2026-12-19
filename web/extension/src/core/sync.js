// Brings this computer and the Drive folder up to date.
//
// This first version is a "write-mostly" client: it READS the collections (so the popup can list them) and only
// WRITES the saves made here. It never edits a record made elsewhere, so there is nothing to merge: a save is a
// new file i_<id>.json, which the Android app picks up with its normal synchronisation.
// (The full merge is only needed when the extension starts showing and editing the library.)
import { collectionFromRecord, collectionKey, itemEntryFromRecord, itemFileName, itemKey, previewFileName } from "./records.js";
import { DriveError, downloadJson, listAll, upload } from "./drive.js";
import { fetchPreviewJpeg } from "./preview.js";
import { get, mutate, set } from "./store.js";

const PARALLEL = 6;
/** Raise it when the index of saves gets new fields: every save is then read once more. */
const INDEX_VERSION = 3;
/** The same for what is kept of a collection. */
const COLLECTIONS_VERSION = 2;
const PREVIEW_TRIES = 3;
let running = null;

/** Runs one synchronisation (a second call while one is running shares it). */
export function syncNow() {
  if (!running) running = run().finally(() => { running = null; });
  return running;
}

const isAuthProblem = (error) => error instanceof DriveError && (error.status === 401 || error.status === 403);

async function run() {
  if (!(await get("connected", false))) return { ok: false, reason: "not-connected" };
  try {
    const remote = await listAll();
    const collections = await pullCollections(remote);
    await pullItemIndex(remote);
    const pushed = await pushOutbox(remote);
    await set({ lastSync: Date.now(), lastError: null, needsSignIn: false });
    return { ok: true, collections, pushed };
  } catch (error) {
    await set({ lastError: String(error.message || error), needsSignIn: isAuthProblem(error) });
    return { ok: false, reason: "error", message: String(error.message || error), needsSignIn: isAuthProblem(error) };
  }
}

/** Reads the collections whose file changed since the last time. Returns how many collections there are. */
async function pullCollections(remote) {
  const cache = { ...(await get("collections", {})) };
  let revs = { ...(await get("collectionRevs", {})) }; // the revision of each file already read, deleted ones too
  if ((await get("collectionsVersion", 1)) < COLLECTIONS_VERSION) revs = {};
  const seen = new Set();
  const changed = [];
  for (const file of remote) {
    const id = collectionKey(file.name);
    if (!id) continue;
    seen.add(id);
    const rev = Number(file.appProperties?.rev ?? 0);
    if (revs[id] !== rev) changed.push({ id, file, rev });
  }
  for (let i = 0; i < changed.length; i += PARALLEL) {
    await Promise.all(changed.slice(i, i + PARALLEL).map(async ({ id, file, rev }) => {
      const collection = collectionFromRecord(await downloadJson(file.id));
      if (collection) cache[id] = collection;
      else delete cache[id];
      revs[id] = rev;
    }));
  }
  for (const id of Object.keys(cache)) if (!seen.has(id)) delete cache[id];
  for (const id of Object.keys(revs)) if (!seen.has(id)) delete revs[id];
  await set({ collections: cache, collectionRevs: revs, collectionsVersion: COLLECTIONS_VERSION });
  return Object.keys(cache).length;
}

/**
 * Reads the saves that changed since the last time, only to remember in which collection each one is and when it was added
 * (that decides the order of the collections). The first time it reads them all; after that only what changed.
 */
async function pullItemIndex(remote) {
  let index = { ...(await get("itemIndex", {})) };
  let revs = { ...(await get("itemRevs", {})) };
  if ((await get("itemIndexVersion", 1)) < INDEX_VERSION) {
    index = {};
    revs = {};
  }
  const seen = new Set();
  const changed = [];
  for (const file of remote) {
    const id = itemKey(file.name);
    if (!id) continue;
    seen.add(id);
    const rev = Number(file.appProperties?.rev ?? 0);
    if (revs[id] !== rev) changed.push({ id, file, rev });
  }
  for (let i = 0; i < changed.length; i += PARALLEL) {
    await Promise.all(changed.slice(i, i + PARALLEL).map(async ({ id, file, rev }) => {
      const entry = itemEntryFromRecord(await downloadJson(file.id));
      if (entry) index[id] = entry;
      else delete index[id];
      revs[id] = rev;
    }));
  }
  for (const id of Object.keys(index)) if (!seen.has(id)) delete index[id];
  for (const id of Object.keys(revs)) if (!seen.has(id)) delete revs[id];
  const previewIds = remote.map((file) => /^p_(.+)\.jpg$/.exec(file.name)?.[1]).filter(Boolean);
  await set({ itemIndex: index, itemRevs: revs, itemIndexVersion: INDEX_VERSION, previewIds });
}

/** Sends the saves made here (and their pictures). Returns how many saves were sent. */
async function pushOutbox(remote) {
  const byName = new Map(remote.map((file) => [file.name, file]));
  const entries = await get("outbox", []);
  let sent = 0;
  for (const entry of entries) {
    if (!entry.pushed) {
      const name = itemFileName(entry.id);
      await upload({
        name,
        body: JSON.stringify(entry.record),
        mime: "application/json",
        props: { rev: String(entry.record.rev), device: entry.record.device },
        existingId: byName.get(name)?.id ?? null, // a send that was cut off before is completed, not duplicated
      });
      await mutate("outbox", [], (list) => list.map((e) => (e.id === entry.id ? { ...e, pushed: true } : e)));
      // Known at once as saved, without waiting for the next synchronisation to read it back.
      const known = itemEntryFromRecord(entry.record);
      if (known) await mutate("itemIndex", {}, (index) => ({ ...index, [entry.id]: known }));
      sent++;
    }
    if (entry.previewState === "todo") await sendPreview(entry, byName);
  }
  // A save is done when it is sent and its picture is sent or given up.
  await mutate("outbox", [], (list) => list.filter((e) => !(e.pushed && e.previewState !== "todo")));
  return sent;
}

async function sendPreview(entry, byName) {
  const name = previewFileName(entry.id);
  try {
    const bytes = await fetchPreviewJpeg(entry.previewUrl);
    await upload({ name, body: bytes, mime: "image/jpeg", existingId: byName.get(name)?.id ?? null });
    await mutate("outbox", [], (list) => list.map((e) => (e.id === entry.id ? { ...e, previewState: "done" } : e)));
  } catch (error) {
    if (error instanceof DriveError) throw error; // Drive trouble: try the whole thing again later
    const tries = (entry.tries ?? 0) + 1;
    // The picture could not be read (site refuses, not a picture...): after a few tries the save goes without one.
    await mutate("outbox", [], (list) => list.map((e) => (e.id === entry.id ? { ...e, tries, previewState: tries >= PREVIEW_TRIES ? "failed" : "todo" } : e)));
  }
}
