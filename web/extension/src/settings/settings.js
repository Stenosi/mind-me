// The settings view: Google Drive account, language, theme, shortcut and a short guide.
// The same view is shown inside the popup (the gear button) and on the extension's options page.
import { applyTranslations, resolveLanguage, t } from "../i18n/index.js";
import { applyTheme } from "../ui/theme.js";
import { applyIcons, flagElement } from "../ui/svg.js";
import { dropToken, getToken } from "../core/drive.js";
import { set } from "../core/store.js";
import { offerReload } from "../core/update.js";
import { countMissing, RECOVER_PER_RUN } from "../core/recover.js";

// Each language is written in its own language; English shows the British and the American flag, as in the app.
const LANGUAGES = [
  { code: "en", name: "English", flags: ["uk", "us"] },
  { code: "it", name: "Italiano", flags: ["it"] },
];

const TEMPLATE = `
  <section class="neo large card" data-el="updateNotice" hidden>
    <p data-i18n="update_notice"></p>
    <div class="actions"><button class="btn accent" type="button" data-i18n="update_reload"></button></div>
  </section>

  <section class="neo large card">
    <h2 data-i18n="account"></h2>
    <p data-el="accountText" class="muted"></p>
    <div class="actions">
      <button data-el="connect" class="btn accent" type="button" data-i18n="connect"></button>
      <button data-el="syncNow" class="btn" type="button" data-i18n="sync_now"></button>
      <button data-el="disconnect" class="btn danger" type="button" data-i18n="disconnect"></button>
    </div>
    <p data-el="syncText" class="muted"></p>
    <p data-el="disconnectNote" class="muted small" data-i18n="disconnect_note"></p>
  </section>

  <section class="neo large card" data-el="recoverCard" hidden>
    <h2 data-i18n="recover_title"></h2>
    <p class="muted" data-el="recoverCount"></p>
    <div class="actions"><button data-el="recover" class="btn" type="button" data-i18n="recover_button"></button></div>
    <p class="muted" data-el="recoverStatus"></p>
    <p class="muted small" data-el="recoverNote"></p>
  </section>

  <section class="neo large card">
    <h2 data-i18n="language"></h2>
    <div class="choices cols-2" data-el="language"></div>
  </section>

  <section class="neo large card">
    <h2 data-i18n="theme"></h2>
    <div class="choices cols-3" data-el="theme">
      <button class="btn" type="button" data-value="system" data-i18n="theme_system"></button>
      <button class="btn" type="button" data-value="light" data-i18n="theme_light"></button>
      <button class="btn" type="button" data-value="dark" data-i18n="theme_dark"></button>
    </div>
  </section>

  <section class="neo large card">
    <div class="cardhead">
      <h2 data-i18n="shortcut"></h2>
      <button data-el="changeShortcut" class="btn icon small" type="button" data-i18n-title="change_shortcut" data-i18n-aria="change_shortcut">
        <span class="ico" data-icon="keyboard"></span>
      </button>
    </div>
    <p><kbd class="key" data-el="shortcutKeys"></kbd></p>
    <p class="muted small" data-i18n="shortcut_note"></p>
  </section>

  <section class="neo large card">
    <h2 data-i18n="howto"></h2>
    <ul class="howto">
      <li data-i18n="howto_1"></li>
      <li data-i18n="howto_2"></li>
      <li data-i18n="howto_3"></li>
      <li data-i18n="howto_4"></li>
      <li data-i18n="howto_5"></li>
    </ul>
  </section>
`;

/** Fills [root] with the settings. Returns { refresh }: call it after the language changed, to redraw the texts. */
export function mountSettings(root) {
  root.innerHTML = TEMPLATE;
  applyIcons(root);
  const $ = (name) => root.querySelector(`[data-el="${name}"]`);
  let message = ""; // a one-off line (syncing..., connection error) shown instead of the usual status
  offerReload($("updateNotice"));

  // The language buttons: flags and the name of the language.
  for (const language of LANGUAGES) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "btn lang";
    button.dataset.value = language.code;
    const flags = document.createElement("span");
    flags.className = "flags";
    flags.append(...language.flags.map(flagElement));
    const name = document.createElement("span");
    name.textContent = language.name;
    button.append(flags, name);
    $("language").append(button);
  }

  async function renderAccount() {
    const s = await chrome.storage.local.get({ connected: false, account: null, lastSync: 0, lastError: null, needsSignIn: false });
    $("connect").hidden = s.connected && !s.needsSignIn;
    $("syncNow").hidden = !s.connected;
    $("disconnect").hidden = !s.connected;
    $("disconnectNote").hidden = !s.connected;
    $("accountText").textContent = s.connected ? (s.account ? t("account_connected", s.account) : t("account_checking")) : t("account_none");
    let line = message;
    if (!line) {
      if (s.needsSignIn) line = t("sign_in_again");
      else if (s.lastError) line = t("sync_error", s.lastError);
      else if (s.connected) line = s.lastSync ? t("last_synced", new Date(s.lastSync).toLocaleString()) : t("not_synced_yet");
    }
    $("syncText").textContent = line;
    $("syncText").hidden = !line;
  }

  // A chosen button looks pressed (and yellow). Until the user chooses, the language in use is the browser's one,
  // or English when the browser's language is not one of ours.
  async function renderChoices() {
    const { language, theme } = await chrome.storage.local.get({ language: "auto", theme: "system" });
    const inUse = resolveLanguage(language, chrome.i18n.getUILanguage());
    for (const b of $("language").querySelectorAll("button")) b.setAttribute("aria-pressed", String(b.dataset.value === inUse));
    for (const b of $("theme").querySelectorAll("button")) b.setAttribute("aria-pressed", String(b.dataset.value === theme));
  }

  async function renderShortcut() {
    const save = (await chrome.commands.getAll()).find((c) => c.name === "save-page");
    $("shortcutKeys").textContent = save?.shortcut || t("shortcut_none");
  }

  // Saves that came without a title or a picture, and the button that recovers them (see core/recover.js).
  async function renderRecover() {
    const s = await chrome.storage.local.get({ connected: false, itemIndex: {}, previewIds: [], recoverLog: null, recovery: null });
    $("recoverCard").hidden = !s.connected;
    const now = Date.now();
    const count = countMissing(s.itemIndex, s.previewIds, s.recoverLog, now);
    const run = s.recovery;
    const running = !!run?.running && now - (run.startedAt ?? 0) < 20 * 60 * 1000;
    $("recoverCount").textContent = t("recover_count", count);
    $("recover").disabled = running || count === 0;
    $("recoverNote").textContent = t("recover_note", RECOVER_PER_RUN);
    let line = "";
    if (running) line = t("recover_running", run.current ?? 0, run.total ?? 0);
    else if (run?.finishedAt) {
      const done = run.total ? t("recover_done", run.ok ?? 0, run.empty ?? 0) : "";
      if (run.stopped === "blocked") line = [done, t("recover_blocked")].filter(Boolean).join(" ");
      else if (run.stopped === "drive" || run.stopped === "error") line = [done, t("recover_drive", run.message ?? "?")].filter(Boolean).join(" ");
      else line = run.total ? done : t("recover_none");
    }
    $("recoverStatus").textContent = line;
    $("recoverStatus").hidden = !line;
  }

  async function refresh() {
    applyTranslations(root);
    await Promise.all([renderAccount(), renderChoices(), renderShortcut(), renderRecover()]);
  }

  $("recover").addEventListener("click", async () => {
    $("recover").disabled = true;
    await chrome.runtime.sendMessage({ type: "recover" }).catch(() => null);
    await renderRecover(); // the progress then follows the stored state
  });

  // The sign-in happens in the background page: Chrome's account window can close the popup, and the sign-in must not die with it.
  $("connect").addEventListener("click", async () => {
    message = t("connecting");
    $("connect").disabled = true;
    await renderAccount();
    const answer = await chrome.runtime.sendMessage({ type: "connect" }).catch(() => null);
    message = answer && !answer.ok ? t("connect_failed", answer.error ?? "?") : "";
    $("connect").disabled = false;
    await renderAccount();
  });

  $("syncNow").addEventListener("click", async () => {
    message = t("syncing");
    $("syncNow").disabled = true;
    await renderAccount();
    const result = await chrome.runtime.sendMessage({ type: "sync" });
    message = result?.ok ? t("sync_ok", result.collections ?? 0, result.pushed ?? 0) : result?.reason === "not-connected" ? "" : t("sync_error", result?.message ?? "?");
    $("syncNow").disabled = false;
    await renderAccount();
    message = "";
  });

  $("disconnect").addEventListener("click", async () => {
    try {
      await dropToken(await getToken(false));
    } catch {
      // nothing was signed in: there is nothing to forget
    }
    if (chrome.identity.clearAllCachedAuthTokens) await new Promise((resolve) => chrome.identity.clearAllCachedAuthTokens(resolve));
    await set({ connected: false, account: null, needsSignIn: false, lastError: null, collections: {}, itemIndex: {}, lastUsed: {}, collectionRevs: {}, itemRevs: {} });
    message = "";
    await renderAccount();
  });

  $("language").addEventListener("click", async (event) => {
    const button = event.target.closest("button[data-value]");
    if (button) await set({ language: button.dataset.value }); // the page notices the change and redraws (see watchSettings)
  });

  $("theme").addEventListener("click", async (event) => {
    const button = event.target.closest("button[data-value]");
    if (!button) return;
    await set({ theme: button.dataset.value });
    await applyTheme();
    await renderChoices();
  });

  $("changeShortcut").addEventListener("click", () => chrome.tabs.create({ url: "chrome://extensions/shortcuts" }));

  chrome.storage.onChanged.addListener((changes, area) => {
    if (area !== "local") return;
    if (changes.connected || changes.lastSync || changes.lastError || changes.account || changes.needsSignIn) renderAccount();
    if (changes.connected || changes.recovery || changes.itemIndex || changes.previewIds || changes.recoverLog) renderRecover();
  });

  return { refresh };
}
