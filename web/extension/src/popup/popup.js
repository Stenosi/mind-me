// The small window: where to save? Opened by the shortcut, by the right-click menu, or by the toolbar button
// (then it is the "paste a link" panel).
import { applyTranslations, initI18n, t } from "../i18n/index.js";
import { applyTheme, watchSettings } from "../ui/theme.js";
import { activityByCollection, choices } from "../core/collections.js";
import { draftFromContext, draftFromPage, draftFromTab, draftFromText, draftWithPage } from "../core/draft.js";
import { savedIn } from "../core/duplicates.js";
import { countMissing } from "../core/recover.js";
import { extractPage } from "../core/extract.js";
import { offerReload } from "../core/update.js";
import { argbToCss, hostOf, onCollectionColor } from "../core/util.js";
import { mountSettings } from "../settings/settings.js";
import { applyIcons, iconElement } from "../ui/svg.js";

const $ = (id) => document.getElementById(id);
const state = {
  mode: "manual",      // manual | tab | page | link | image | video | selection
  draft: null,         // what will be saved (not used in manual mode)
  problem: null,       // text key explaining why nothing can be saved
  reading: null,       // promise: the page is being read
  busy: false,
  collections: {},
  itemIndex: {},       // where each save is and when it was added (decides the order of the collections)
  lastUsed: {},        // collections used from this extension, with the time
  outbox: [],          // saves made here and not sent yet
  recovering: false,   // the missing info is being recovered now
  tabUrl: null,        // address of the tab being saved (the page may call itself by another one)
  connected: false,
  needsSignIn: false,
  unsent: 0,
};

const isManual = () => state.mode === "manual";
let settings = null; // the settings view, built the first time it is opened

async function main() {
  await initI18n();
  await applyTheme();
  applyTranslations();
  applyIcons();
  // A change of language or theme (made in the settings view) redraws the window without closing it.
  watchSettings(async () => {
    await initI18n();
    applyTranslations();
    render();
    await settings?.refresh();
  });

  const stored = await chrome.storage.local.get({ collections: {}, itemIndex: {}, lastUsed: {}, connected: false, needsSignIn: false, outbox: [], recovery: null });
  Object.assign(state, { collections: stored.collections, itemIndex: stored.itemIndex, lastUsed: stored.lastUsed, connected: stored.connected, needsSignIn: stored.needsSignIn, unsent: stored.outbox.length, outbox: stored.outbox, recovering: isRecovering(stored.recovery) });
  renderRecover();

  const { intent } = await chrome.storage.session.get("intent");
  if (intent && Date.now() - intent.at < 20000) {
    await chrome.storage.session.remove("intent");
    await prepare(intent);
  }
  render();
  if (state.mode === "manual") $("link").focus();
  offerReload($("updateNotice"));

  chrome.storage.onChanged.addListener((changes, area) => {
    if (area !== "local") return;
    if (changes.collections) state.collections = changes.collections.newValue ?? {};
    if (changes.itemIndex) state.itemIndex = changes.itemIndex.newValue ?? {};
    if (changes.lastUsed) state.lastUsed = changes.lastUsed.newValue ?? {};
    if (changes.connected) state.connected = !!changes.connected.newValue;
    if (changes.needsSignIn) state.needsSignIn = !!changes.needsSignIn.newValue;
    if (changes.recovery) {
      state.recovering = isRecovering(changes.recovery.newValue);
      renderRecover();
    }
    if (changes.connected) {
      state.connected = !!changes.connected.newValue;
      renderRecover();
    }
    if (changes.outbox) {
      state.outbox = changes.outbox.newValue ?? [];
      state.unsent = state.outbox.length;
    }
    renderAlready();
    renderList();
    renderBanner();
  });
  if (state.connected) chrome.runtime.sendMessage({ type: "sync-soon" });
}

/** Works out what is being saved from how the window was opened. */
async function prepare(intent) {
  const tab = intent.tabId ? await chrome.tabs.get(intent.tabId).catch(() => null) : null;
  state.mode = intent.mode;
  let mode = intent.mode;
  // A video with no web address of its own (a stream inside the page) is saved as the page it is on.
  if (mode === "video" && !/^https?:/i.test(intent.info?.srcUrl ?? "")) {
    mode = "page";
    state.mode = "page";
  }
  if (mode === "tab" || mode === "page") {
    state.tabUrl = tab?.url ?? null;
    state.draft = draftFromTab(tab);
    if (!state.draft) state.problem = "cannot_save_page";
    else state.reading = readPage(tab);
  } else {
    state.draft = draftFromContext(mode, intent.info ?? {}, tab);
    if (state.draft && mode === "selection" && tab) state.reading = readPage(tab);
    if (!state.draft) state.problem = { selection: "nothing_selected", image: "cannot_save_image", video: "cannot_save_video" }[mode] ?? "invalid_link";
  }
}

/** Reads the page's own title, description and picture, and improves the draft with them. */
function readPage(tab) {
  return chrome.scripting
    .executeScript({ target: { tabId: tab.id }, func: extractPage })
    .then((results) => {
      const page = results?.[0]?.result;
      if (page) {
        // A saved text keeps its own words and only borrows the page's address, icon and picture.
        state.draft = state.draft?.kind === "TEXT" ? draftWithPage(state.draft, page, tab) : draftFromPage(page, tab);
        renderPreview();
        renderAlready();
      }
    })
    .catch(() => {}); // pages the browser keeps closed to extensions: the tab's title will do
}

// ---------------------------------------------------------------- drawing

function render() {
  $("heading").textContent = t(isManual() ? "add_link" : "save_to");
  $("manual").hidden = state.mode !== "manual";
  $("linkHelp").textContent = t("link_help");
  renderPreview();
  renderAlready();
  renderBanner();
  renderList(); // also writes the hint line
}

/** A recovery run is on (one that stopped without saying so, 20 minutes ago, does not count). */
const isRecovering = (run) => !!run?.running && Date.now() - (run.startedAt ?? 0) < 20 * 60 * 1000;

function renderRecover() {
  $("recoverBtn").hidden = !state.connected;
  $("recoverBtn").classList.toggle("spinning", state.recovering);
  $("recoverBtn").setAttribute("aria-busy", String(state.recovering));
}

let noteTimer = 0;
/** A short message under the header, gone after a few seconds. */
function say(text) {
  $("note").textContent = text;
  $("note").hidden = false;
  clearTimeout(noteTimer);
  noteTimer = setTimeout(() => { $("note").hidden = true; }, 3500);
}

$("recoverBtn").addEventListener("click", async () => {
  if (state.recovering) return say(t("recover_already"));
  const s = await chrome.storage.local.get({ itemIndex: {}, previewIds: [], recoverLog: null });
  if (countMissing(s.itemIndex, s.previewIds, s.recoverLog, Date.now()) === 0) return say(t("recover_none"));
  state.recovering = true; // turns at once; the stored state then takes over
  renderRecover();
  const answer = await chrome.runtime.sendMessage({ type: "recover" }).catch(() => null);
  if (answer?.error === "running") say(t("recover_already"));
  else if (!answer?.ok) {
    state.recovering = false;
    renderRecover();
  }
});

/** Says where the link is already saved, if it is. It does not stop a second save. */
function renderAlready() {
  const draft = isManual() ? manualDraft() : state.draft;
  const urls = draft?.kind === "LINK" ? [draft.url, state.tabUrl] : [];
  const names = savedIn(urls, state).map((id) => `«${state.collections[id]?.name ?? t("unsorted")}»`);
  $("already").hidden = !names.length;
  $("alreadyText").textContent = names.length ? t("already_saved", names.join(", ")) : "";
}

function renderPreview() {
  const box = $("preview");
  box.hidden = state.mode === "manual";
  if (box.hidden) return;
  box.replaceChildren();
  box.className = "neo large card";
  if (state.problem) {
    box.classList.add("plain", "problem");
    box.textContent = t(state.problem);
    return;
  }
  const draft = state.draft;
  if (!draft) return;
  const picture = draft.thumbnailUrl || draft.favicon;
  if (picture) {
    const img = document.createElement("img");
    img.src = picture;
    img.alt = "";
    img.addEventListener("error", () => img.remove());
    box.append(img);
  } else box.classList.add("plain");
  const text = document.createElement("div");
  const title = document.createElement("div");
  title.className = "title";
  title.textContent = draft.title;
  const site = document.createElement("div");
  site.className = "site";
  site.textContent = draft.siteName || hostOf(draft.url) || "";
  text.append(title, site);
  box.append(text);
}

function renderBanner() {
  const show = !state.connected || state.needsSignIn;
  $("banner").hidden = !show;
  $("bannerText").textContent = t("connect_banner");
}

/** The collections in the order shown (most recently used first), with their keys. */
const currentChoices = (unsortedName) => choices(state.collections, unsortedName, activityByCollection(state.collections, state.itemIndex, state.lastUsed));

function rowFor(c, enabled) {
  const button = document.createElement("button");
  button.type = "button";
  button.className = "btn row" + (c.isUnsorted ? " unsorted" : "");
  button.disabled = !enabled;
  button.dataset.id = c.id;
  const swatch = document.createElement("span");
  swatch.className = "swatch";
  swatch.style.background = argbToCss(c.color);
  swatch.style.color = onCollectionColor(c.color); // light icon on a dark colour
  swatch.append(iconElement(c.isUnsorted ? "folder" : c.icon)); // the same icon as in the app
  const name = document.createElement("span");
  name.className = "name";
  name.textContent = c.name;
  button.append(swatch, name);
  if (c.key) {
    const key = document.createElement("kbd");
    key.className = "key";
    key.textContent = c.key === "Enter" ? "↵" : c.key;
    button.append(key);
  }
  return button;
}

function renderList() {
  const enabled = canSave();
  const items = currentChoices(t("unsorted"));
  const unsorted = items.pop(); // "Unsorted" stays in view below the scrolling list
  $("list").replaceChildren(...items.map((c) => {
    const li = document.createElement("li");
    li.append(rowFor(c, enabled));
    return li;
  }));
  $("unsorted").replaceChildren(rowFor(unsorted, enabled));
  const waiting = state.unsent > 0 ? t("pending_waiting", state.unsent) : "";
  const looking = state.connected && !state.needsSignIn && Object.keys(state.collections).length === 0 ? t("waiting_collections") : "";
  $("hint").textContent = [t("keys_hint"), looking, waiting].filter(Boolean).join(" ");
}

// ---------------------------------------------------------------- saving

function manualDraft() {
  return draftFromText($("link").value);
}

function canSave() {
  if (state.busy) return false;
  return state.mode === "manual" ? !!manualDraft() : !!state.draft && !state.problem;
}

async function currentDraft() {
  if (state.mode === "manual") return manualDraft();
  // Saving before the page has been read: wait a moment for it, then go with what is known.
  if (state.reading) await Promise.race([state.reading, new Promise((resolve) => setTimeout(resolve, 1500))]);
  return state.draft;
}

async function choose(collectionId) {
  if (!canSave()) return;
  state.busy = true;
  renderList();
  const draft = await currentDraft();
  let answer;
  try {
    answer = await chrome.runtime.sendMessage({ type: "save", draft, collectionId });
  } catch (error) {
    answer = { ok: false, error: String(error.message || error) };
  }
  if (answer?.ok) {
    $("doneText").textContent = t("saved");
    $("done").hidden = false;
    setTimeout(() => window.close(), 450);
  } else {
    state.busy = false;
    state.problem = null;
    $("hint").textContent = t("save_failed", answer?.error ?? "?");
    renderList();
  }
}

// ---------------------------------------------------------------- events

$("mainView").addEventListener("click", (event) => {
  const button = event.target.closest("button[data-id]");
  if (button) choose(button.dataset.id);
});

// ---------------------------------------------------------------- settings, in the same window

const settingsOpen = () => !$("settingsView").hidden;

async function showSettings() {
  if (!settings) settings = mountSettings($("settingsBody"));
  // The pressed buttons and the texts are put in place while the view is still hidden: nothing "presses" in front of the user.
  await settings.refresh();
  $("mainView").hidden = true;
  $("settingsView").hidden = false;
}

function showMain() {
  $("settingsView").hidden = true;
  $("mainView").hidden = false;
  if (isManual()) $("link").focus();
}

$("settings").addEventListener("click", showSettings);
$("openSettings").addEventListener("click", showSettings);
$("back").addEventListener("click", showMain);

$("link").addEventListener("input", () => {
  const raw = $("link").value.trim();
  $("linkHelp").textContent = raw && !manualDraft() ? t("invalid_link") : t("link_help");
  renderAlready();
  renderList();
});

document.addEventListener("keydown", (event) => {
  if (event.repeat || event.ctrlKey || event.altKey || event.metaKey) return;
  if (event.key === "Escape") return settingsOpen() ? showMain() : window.close();
  if (settingsOpen()) return;
  const typing = event.target instanceof HTMLInputElement;
  if (typing) {
    // In the link box, Enter means "done typing": the keys of the collections work again.
    if (event.key === "Enter" && manualDraft()) {
      event.preventDefault();
      event.target.blur();
    }
    return;
  }
  if (event.key === "Enter") {
    event.preventDefault();
    return choose("unsorted");
  }
  const key = event.key.toLowerCase();
  const target = currentChoices("").find((c) => c.key === key);
  if (target) {
    event.preventDefault();
    choose(target.id);
  }
});

main();
