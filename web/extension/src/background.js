// The background page (a service worker): listens for the shortcut and the right-click menu, opens the small
// window, stores what is saved and sends it to Drive.
import { initI18n, t } from "./i18n/index.js";
import { buildItemRecord, UNSORTED_ID } from "./core/records.js";
import { accountEmail, getToken } from "./core/drive.js";
import { get, deviceId, mutate, nextClock, set } from "./core/store.js";
import { recoverMissing } from "./core/recover.js";
import { syncNow } from "./core/sync.js";
import { rememberLoadedFiles } from "./core/update.js";

const POPUP_URL = "src/popup/popup.html";

// ---------------------------------------------------------------- the right-click menu

const MENU = [
  { id: "page", contexts: ["page"], title: "menu_save_page" },
  { id: "link", contexts: ["link"], title: "menu_save_link" },
  { id: "image", contexts: ["image"], title: "menu_save_image" },
  { id: "video", contexts: ["video"], title: "menu_save_video" },
  { id: "selection", contexts: ["selection"], title: "menu_save_selection" },
];

async function buildMenu() {
  await initI18n();
  await chrome.contextMenus.removeAll();
  for (const item of MENU) chrome.contextMenus.create({ id: item.id, contexts: item.contexts, title: t(item.title) });
}

// ---------------------------------------------------------------- opening the small window

/** Leaves a note for the popup about what to save, then opens it. If Chrome will not open the popup, a small window does. */
async function openSave(intent) {
  await chrome.storage.session.set({ intent: { ...intent, at: Date.now() } });
  try {
    await chrome.action.openPopup();
  } catch {
    await chrome.windows.create({ url: chrome.runtime.getURL(POPUP_URL), type: "popup", width: 380, height: 640 });
  }
}

chrome.commands.onCommand.addListener((command, tab) => {
  if (command === "save-page") openSave({ mode: "tab", tabId: tab?.id });
});

chrome.contextMenus.onClicked.addListener((info, tab) => {
  openSave({
    mode: info.menuItemId,
    tabId: tab?.id,
    info: { linkUrl: info.linkUrl, srcUrl: info.srcUrl, selectionText: info.selectionText, pageUrl: info.pageUrl },
  });
});

// ---------------------------------------------------------------- saving

/** Stores a new save in the outbox (it is sent as soon as it can be) and returns its id. */
async function saveDraft(draft, collectionId) {
  if (!draft || !draft.kind) return { ok: false, error: "nothing to save" };
  const collections = await get("collections", {});
  const target = collectionId !== UNSORTED_ID && collections[collectionId] ? collectionId : UNSORTED_ID;
  const id = crypto.randomUUID();
  const record = buildItemRecord(draft, {
    id, collectionId: target, device: await deviceId(), clock: await nextClock(), now: Date.now(),
  });
  const previewUrl = /^https?:/i.test(draft.thumbnailUrl ?? "") ? draft.thumbnailUrl : null;
  await mutate("outbox", [], (list) => [...list, { id, record, pushed: false, previewUrl, previewState: previewUrl ? "todo" : "none", tries: 0 }]);
  // The collection moves to the top of the list right away, without waiting for the next synchronisation.
  await mutate("lastUsed", {}, (used) => ({ ...used, [target]: Date.now() }));
  scheduleSync(800);
  return { ok: true, id };
}

let pending = null;
function scheduleSync(delay) {
  clearTimeout(pending);
  pending = setTimeout(() => syncNow().then(updateBadge), delay);
}

async function updateBadge() {
  const unsent = (await get("outbox", [])).filter((e) => !e.pushed).length;
  await chrome.action.setBadgeText({ text: unsent ? String(unsent) : "" });
  await chrome.action.setBadgeBackgroundColor({ color: "#FFD166" });
  await chrome.action.setBadgeTextColor?.({ color: "#111111" });
}

/**
 * Recovers the missing info of saves (see core/recover.js). It runs here, not in the popup, so closing the popup does not stop
 * it. A service worker is stopped after a while without events, and the run waits ten seconds between pages, so a harmless
 * extension call every 20 seconds keeps it alive until the run ends.
 */
function startRecovery() {
  const keepAlive = setInterval(() => chrome.runtime.getPlatformInfo(() => {}), 20_000);
  recoverMissing().catch(() => {}).finally(() => clearInterval(keepAlive));
}

chrome.runtime.onMessage.addListener((message, _sender, sendResponse) => {
  (async () => {
    switch (message?.type) {
      case "save": {
        const result = await saveDraft(message.draft, message.collectionId);
        await updateBadge();
        return result;
      }
      case "sync": {
        const result = await syncNow();
        await updateBadge();
        return result;
      }
      case "connect": {
        // The interactive sign-in runs here, not in the popup: Chrome's account window can close the popup.
        await getToken(true);
        await set({ connected: true, needsSignIn: false, lastError: null });
        await set({ account: await accountEmail().catch(() => null) });
        syncNow().then(updateBadge);
        return { ok: true };
      }
      case "recover": {
        if (!(await get("connected", false))) return { ok: false, error: "not-connected" };
        const state = await get("recovery", null);
        if (state?.running && Date.now() - (state.startedAt ?? 0) < 20 * 60 * 1000) return { ok: false, error: "running" };
        startRecovery();
        return { ok: true };
      }
      case "sync-soon":
        scheduleSync(300);
        return { ok: true };
      default:
        return { ok: false, error: "unknown message" };
    }
  })().then(sendResponse, (error) => sendResponse({ ok: false, error: String(error.message || error) }));
  return true; // the answer comes later
});

// ---------------------------------------------------------------- start-up

// Which files are running, to tell later whether they have changed on the computer (see core/update.js).
rememberLoadedFiles().catch(() => {});

chrome.runtime.onInstalled.addListener(async (details) => {
  await buildMenu();
  chrome.alarms.create("sync", { periodInMinutes: 5 });
  if (details.reason === "install") chrome.runtime.openOptionsPage();
});

chrome.runtime.onStartup.addListener(() => {
  buildMenu();
  chrome.alarms.create("sync", { periodInMinutes: 5 });
  scheduleSync(2000);
});

chrome.alarms.onAlarm.addListener((alarm) => {
  if (alarm.name === "sync") syncNow().then(updateBadge);
});

// The menu texts follow the language setting.
chrome.storage.onChanged.addListener((changes, area) => {
  if (area === "local" && changes.language) buildMenu();
});
