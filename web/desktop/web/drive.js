// The local copy of the Drive folder: only the files that changed since the last time are read again.
import { applyEdit } from "./edit.js";
import { isRecord } from "./library.js";
import { stamp } from "./save.js";
import { buildPatch } from "./shared/core/pageinfo.js";

const PARALLEL = 6;
const invoke = (command, args) => window.__TAURI__.core.invoke(command, args);

let database = null;
function open() {
  database ??= new Promise((resolve, reject) => {
    const request = indexedDB.open("mindme", 1);
    request.onupgradeneeded = () => {
      request.result.createObjectStore("records");
      request.result.createObjectStore("pictures");
      request.result.createObjectStore("state");
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
  return database;
}

async function run(store, mode, work) {
  const db = await open();
  return new Promise((resolve, reject) => {
    const transaction = db.transaction(store, mode);
    const request = work(transaction.objectStore(store));
    transaction.oncomplete = () => resolve(request?.result);
    transaction.onerror = () => reject(transaction.error);
  });
}

async function entries(store) {
  const keys = await run(store, "readonly", (s) => s.getAllKeys());
  const values = await run(store, "readonly", (s) => s.getAll());
  return keys.map((key, i) => [key, values[i]]);
}

// Saves made here and not yet on Drive. Kept apart, so that a synchronisation never takes them for deleted ones.
const outbox = () => JSON.parse(localStorage.getItem("outbox") ?? "[]");
const keep = (list) => localStorage.setItem("outbox", JSON.stringify(list));
export const queueSave = (save) => keep([...outbox(), save]);
export const waiting = () => new Set(outbox().map((save) => save.record.key));

// Changes and deletions not yet on Drive, in the order they were made.
const edits = () => JSON.parse(localStorage.getItem("edits") ?? "[]");
const keepEdits = (list) => localStorage.setItem("edits", JSON.stringify(list));
const sameEdit = (a, b) => a.name === b.name && a.clock === b.clock;
export const queueEdits = (list) => keepEdits([...edits(), ...list]);
export const dropEdits = (list) => keepEdits(edits().filter((op) => !list.some((other) => sameEdit(op, other))));
/** Deletions stop waiting to be undone: the window they could be undone in is closing. */
export const hurry = () => keepEdits(edits().map(({ after, ...op }) => op));
/** Whether something made here is still to be sent. */
export const pending = () => outbox().length + edits().length > 0;

/** Each change is made on the record as it is on Drive now, so that nothing done on another device is lost. */
async function sendEdits() {
  const due = edits().filter((op) => !(op.after > Date.now())); // a deletion waits while it can still be undone
  if (!due.length) return;
  const ids = new Map((await invoke("drive_list")).map((file) => [file.name, file.id]));
  let failed = false;
  for (const op of due) {
    // A collection is only deleted once its saves are: they come before it in the list.
    if (failed && op.delete && op.name.startsWith("c_")) continue;
    if (!edits().some((other) => sameEdit(other, op))) continue;
    try {
      const id = ids.get(op.name);
      if (id) {
        const next = applyEdit(await invoke("drive_record", { id }), op);
        if (next) {
          await invoke("drive_update", { name: op.name, record: next });
          await run("records", "readwrite", (s) => s.put({ rev: String(next.rev), record: next }, op.name));
        }
      } else if (outbox().some((save) => save.name === op.name)) {
        continue; // made here and not sent yet: the change goes after it
      }
      dropEdits([op]);
    } catch {
      failed = true; // stays for the next time
    }
  }
}

/** Sends what is waiting. One that fails stays for the next time. Returns the names that went. */
async function send() {
  const sent = new Set();
  for (const save of outbox()) {
    try {
      await invoke("drive_create", { name: save.name, record: save.record });
    } catch {
      continue;
    }
    await run("records", "readwrite", (s) => s.put({ rev: String(save.record.rev), record: save.record }, save.name));
    keep(outbox().filter((other) => other.name !== save.name));
    sent.add(save.name);
  }
  return sent;
}

/** Whether the save is still waiting to be sent for the first time. */
export const unsent = (id) => outbox().some((save) => save.record.key === id);

/** A page's picture as a JPEG of at most 1280 points a side, on white: the preview the phone and the extension keep. */
async function preview(address) {
  const data = await invoke("page_picture", { address });
  const bitmap = await createImageBitmap(new Blob([Uint8Array.from(atob(data), (c) => c.charCodeAt(0))]));
  const scale = Math.min(1, 1280 / Math.max(bitmap.width, bitmap.height));
  const canvas = new OffscreenCanvas(Math.max(1, Math.round(bitmap.width * scale)), Math.max(1, Math.round(bitmap.height * scale)));
  const context = canvas.getContext("2d");
  context.fillStyle = "#fff";
  context.fillRect(0, 0, canvas.width, canvas.height);
  context.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
  const bytes = new Uint8Array(await (await canvas.convertToBlob({ type: "image/jpeg", quality: 0.85 })).arrayBuffer());
  let text = "";
  for (let i = 0; i < bytes.length; i += 32768) text += String.fromCharCode(...bytes.subarray(i, i + 32768));
  return btoa(text);
}

/**
 * Fills the empty fields of a save with what its page says. The record is read from Drive right before, so that
 * nothing written meanwhile is covered. False when there was nothing to fill.
 */
export async function complete(id, info) {
  const name = `i_${id}.json`;
  const file = (await invoke("drive_list")).find((f) => f.name === name);
  if (!file) return false;
  const record = await invoke("drive_record", { id: file.id });
  const next = buildPatch(record, info, stamp(localStorage, Date.now(), Number(record.rev) || 0));
  if (info.imageUrl) {
    try {
      await invoke("drive_preview", { id, data: await preview(info.imageUrl) });
    } catch {
      // No picture this time: the save still gets its words and the picture's address.
    }
  }
  if (!next) return !!info.imageUrl;
  await invoke("drive_update", { name, record: next });
  await run("records", "readwrite", (s) => s.put({ rev: String(next.rev), record: next }, name));
  return true;
}

/** What was read the last time (name -> record, with the saves still to be sent), and the list of files. */
export async function cached() {
  const records = Object.fromEntries((await entries("records")).map(([name, entry]) => [name, entry.record]));
  for (const save of outbox()) records[save.name] = save.record;
  for (const op of edits()) records[op.name] = applyEdit(records[op.name], op) ?? records[op.name];
  for (const name in records) if (!records[name]) delete records[name];
  const files = (await run("state", "readonly", (s) => s.get("files"))) ?? [];
  return { records, files };
}

export async function synchronise() {
  const sent = await send();
  await sendEdits();
  const files = await invoke("drive_list");
  const known = new Map(await entries("records"));
  const wanted = files.filter((file) => isRecord(file.name));
  const changed = wanted.filter((file) => known.get(file.name)?.rev !== file.rev);
  for (let i = 0; i < changed.length; i += PARALLEL) {
    // Saved group by group, so that a first reading cut off halfway goes on from there.
    await Promise.all(changed.slice(i, i + PARALLEL).map(async (file) => {
      const record = await invoke("drive_record", { id: file.id });
      await run("records", "readwrite", (s) => s.put({ rev: file.rev, record }, file.name));
    }));
  }
  const names = new Set(wanted.map((file) => file.name));
  for (const name of known.keys()) if (!names.has(name) && !sent.has(name)) await run("records", "readwrite", (s) => s.delete(name));
  await run("state", "readwrite", (s) => s.put(files, "files"));
  return cached();
}

/** The picture in [file] as an address the page can show. */
export async function picture(file, mime = "image/jpeg") {
  const key = `${file.id}:${file.size ?? 0}`;
  let data = await run("pictures", "readonly", (s) => s.get(key));
  if (!data) {
    data = await invoke("drive_picture", { id: file.id });
    await run("pictures", "readwrite", (s) => s.put(data, key));
  }
  return `data:${/^image\//.test(mime) ? mime : "image/jpeg"};base64,${data}`;
}

/** Empties the local copy; with [unsent] also the saves that never reached Drive. */
export async function forget({ unsent = false } = {}) {
  if (unsent) {
    keep([]);
    keepEdits([]);
  }
  for (const store of ["records", "pictures", "state"]) await run(store, "readwrite", (s) => s.clear());
}
