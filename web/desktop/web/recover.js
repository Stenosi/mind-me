// Fills in what saved links are missing: the ones just saved here, and, on request, the others.
// The limits are the extension's. The page can be closed at any moment: what is left is taken up the next time.
import { complete, unsent } from "./drive.js";
import { canRead, missingSaves, readLink } from "./pages.js";
import { RECOVER_BATCH, RECOVER_GAP_MS, RECOVER_PAUSE_MS, RECOVER_PER_RUN } from "./shared/core/pageinfo.js";

const invoke = (command, args) => window.__TAURI__.core.invoke(command, args);
const read = (address) => invoke("page_read", { address });

// ---------------------------------------------------------------- the links just saved here

const wanted = () => JSON.parse(localStorage.getItem("wanted") ?? "[]");
const keep = (list) => localStorage.setItem("wanted", JSON.stringify(list));
export const want = (id) => keep([...wanted(), id]);
export const forgetWanted = () => keep([]);
/** Whether a link just saved still waits for its title and picture. */
export const unfilled = () => wanted().length > 0;

let filling = null;
/** [records]: name -> record. Calls [filled] after each save that got something. */
export function fillNew(records, filled) {
  filling ??= (async () => {
    for (const id of wanted()) {
      const fields = records()[`i_${id}.json`]?.fields;
      if (unsent(id)) continue; // not on Drive yet: after the next synchronisation
      try {
        if (fields && canRead(fields.url)) {
          const result = await readLink(fields.url, read);
          if (result.status === "ok" && (await complete(id, result.info))) await filled();
        }
        keep(wanted().filter((other) => other !== id));
      } catch {
        // Drive did not answer: tried again the next time.
      }
    }
  })().finally(() => (filling = null));
  return filling;
}

// ---------------------------------------------------------------- the others, on request

export const recoveryLog = () => JSON.parse(localStorage.getItem("recoverLog") ?? "null") ?? { tries: {} };

/** How the last request is going, or went: { running, current, total, done, stopped }. */
export const progress = { running: false, current: 0, total: 0, done: 0, stopped: null, refused: false };

let wake = () => {};
let stopping = false;
let step = Promise.resolve();
const pause = (ms) => new Promise((resolve) => {
  const timer = setTimeout(resolve, ms);
  wake = () => (clearTimeout(timer), resolve());
});

/** Ends the request after the page being read now. */
export function stopRecovery() {
  stopping = true;
  wake();
  return step;
}

export async function recover(items, previews, told, filled) {
  if (progress.running) return;
  const log = recoveryLog();
  const todo = missingSaves(items, previews, log, Date.now(), RECOVER_PER_RUN);
  Object.assign(progress, { running: true, current: 0, total: todo.length, done: 0, stopped: null, refused: false });
  stopping = false;
  const refused = new Set(); // sites that said no: left alone for the rest of this request
  let asked = 0;
  for (const save of todo) {
    const site = new URL(save.url).hostname;
    if (refused.has(site)) continue;
    if (asked) await pause(asked % RECOVER_BATCH === 0 ? RECOVER_PAUSE_MS : RECOVER_GAP_MS);
    if (stopping) break;
    asked++;
    progress.current++;
    told();
    // Written down before it is made, so that closing halfway cannot lead to endless retries.
    log.tries[save.id] = { n: (log.tries[save.id]?.n ?? 0) + 1, last: Date.now() };
    localStorage.setItem("recoverLog", JSON.stringify(log));
    step = (async () => {
      const result = await readLink(save.url, read);
      if (result.status === "blocked") {
        refused.add(site);
        progress.refused = true;
      }
      if (result.status === "ok" && (await complete(save.id, result.info))) {
        progress.done++;
        await filled();
      }
    })().catch(() => {
      progress.stopped = "drive";
      stopping = true;
    });
    await step;
    if (stopping) break;
  }
  progress.running = false;
  told();
}
