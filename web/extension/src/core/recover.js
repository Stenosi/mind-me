// "Recover the missing info": saves that reached the library without a title or a picture (typically Instagram and Threads
// links shared from the phone, which those sites show only to a signed-in browser) are completed by reading their page
// with the user's own browser and sign-in.
//
// Rules (agreed with the user, see docs/PLAN and the TODO):
//  - only on request (a button), never by itself;
//  - at most RECOVER_PER_RUN pages per press, RECOVER_GAP_MS apart (RECOVER_PAUSE_MS after every RECOVER_BATCH), with no limit on the presses;
//  - it stops at the first sign that the site asks to sign in or blocks the request;
//  - a save is tried at most MAX_TRIES times, at least TRY_GAP_MS apart;
//  - only EMPTY or generic fields are filled: a title the user wrote is never touched;
//  - the date a save was added is never changed (it decides the order of the collections).
import { DriveError, downloadJson, listAll, upload } from "./drive.js";
import { fetchPreviewJpeg } from "./preview.js";
import {
  buildPatch, parsePageInfo, pickCandidates, RECOVER_BATCH, RECOVER_GAP_MS, RECOVER_PAUSE_MS, RECOVER_PER_RUN,
} from "./pageinfo.js";
import { itemFileName, previewFileName } from "./records.js";
import { deviceId, get, mutate, nextClock, set } from "./store.js";
import { syncNow } from "./sync.js";
import { hostOf, isMissingTitle } from "./util.js";

export {
  buildPatch, countMissing, decodeEntities, makeTitle, MAX_TRIES, parsePageInfo, pickCandidates, readDurationMs, readMeta, RECOVER_BATCH,
  RECOVER_GAP_MS, RECOVER_PAUSE_MS, RECOVER_PER_RUN, TRY_GAP_MS,
} from "./pageinfo.js";

// ---------------------------------------------------------------- the run

const MAX_PAGE_BYTES = 2_000_000;

/** Reads a page the way the browser does, with the user's own cookies (so a signed-in Instagram answers with the real page). */
async function fetchPage(url) {
  const response = await fetch(url, { credentials: "include", redirect: "follow", signal: AbortSignal.timeout(20000) });
  if (response.status === 429 || response.status === 403) return { status: "blocked" };
  if (!response.ok) return { status: "error" };
  const html = (await response.text()).slice(0, MAX_PAGE_BYTES);
  return { status: "ok", html, url: response.url || url };
}

const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

const REAL = {
  syncNow, listAll, downloadJson, upload, fetchPage, fetchPreviewJpeg, deviceId, nextClock, sleep: wait, now: () => Date.now(),
  gap: RECOVER_GAP_MS,
  pause: RECOVER_PAUSE_MS,
};

/**
 * Completes the saves that miss their info (a few at a time, politely). Progress and the outcome are kept in storage
 * ("recovery") so a page can show them. [overrides] replaces the parts that touch the network, for the tests.
 */
export async function recoverMissing(overrides = {}) {
  const d = { ...REAL, ...overrides };
  const state = { running: true, startedAt: d.now(), total: 0, current: 0, ok: 0, empty: 0, stopped: null, message: null };
  const save = () => set({ recovery: { ...state } });
  await save();
  try {
    await d.syncNow(); // a fresh index of the library
    const remote = await d.listAll();
    const byName = new Map(remote.map((file) => [file.name, file]));
    const previewIds = remote.map((file) => /^p_(.+)\.jpg$/.exec(file.name)?.[1]).filter(Boolean);
    const index = await get("itemIndex", {});
    const log = (await get("recoverLog", null)) ?? { tries: {} };
    const todo = pickCandidates(index, previewIds, log, d.now(), RECOVER_PER_RUN);
    state.total = todo.length;
    await save();

    for (let i = 0; i < todo.length; i++) {
      const item = todo[i];
      if (i > 0) await d.sleep(i % RECOVER_BATCH === 0 ? d.pause : d.gap);
      state.current = i + 1;
      await save();
      // The attempt is written down before it is made, so a crash in the middle cannot lead to endless retries.
      log.tries[item.id] = { n: (log.tries[item.id]?.n ?? 0) + 1, last: d.now() };
      await set({ recoverLog: log });

      let page;
      try {
        page = await d.fetchPage(item.url);
      } catch {
        page = { status: "error" };
      }
      if (page.status === "blocked") { state.stopped = "blocked"; break; }
      if (page.status !== "ok") { state.empty += 1; continue; }
      const parsed = parsePageInfo(page.html, page.url ?? item.url);
      if (parsed.status === "blocked") { state.stopped = "blocked"; break; }
      if (parsed.status !== "ok") { state.empty += 1; continue; }
      const patched = await patchOne(item.id, parsed.info, byName, d);
      if (patched) state.ok += 1;
      else state.empty += 1;
    }
  } catch (error) {
    state.stopped = error instanceof DriveError ? "drive" : "error";
    state.message = String(error.message || error);
  } finally {
    state.running = false;
    state.finishedAt = d.now();
    await save();
  }
  return state;
}

/** Writes the filled-in file (and the picture) of one save to Drive. Returns false when there was nothing to fill. */
async function patchOne(id, info, byName, d) {
  const file = byName.get(itemFileName(id));
  if (!file) return false;
  const record = await d.downloadJson(file.id); // the latest version, read right before writing
  const clock = await d.nextClock(Number(record.rev) || 0);
  const patched = buildPatch(record, info, { clock, device: await d.deviceId() });
  if (!patched) return false;
  if (info.imageUrl && !byName.has(previewFileName(id))) {
    try {
      const bytes = await d.fetchPreviewJpeg(info.imageUrl);
      await d.upload({ name: previewFileName(id), body: bytes, mime: "image/jpeg" });
    } catch (error) {
      if (error instanceof DriveError) throw error; // Drive trouble: stop the run
      // The picture could not be read: the save still gets its text and the picture address.
    }
  }
  await d.upload({
    name: itemFileName(id),
    body: JSON.stringify(patched),
    mime: "application/json",
    props: { rev: String(patched.rev), device: patched.device },
    existingId: file.id,
  });
  // What this computer knows of the save follows, so the next synchronisation does not read it again.
  await mutate("itemIndex", {}, (index) => (index[id] ? { ...index, [id]: { ...index[id], rev: patched.rev, ti: isMissingTitle(patched.fields.title, patched.fields.url), th: !!patched.fields.thumbnailUrl, ...(index[id].nd ? { nd: !patched.fields.durationMs } : {}) } } : index));
  await mutate("itemRevs", {}, (revs) => ({ ...revs, [id]: patched.rev }));
  return true;
}
