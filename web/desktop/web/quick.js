// The small search window: type, choose with the arrows, Enter opens the link and the window goes away.
import { createTexts } from "./i18n.js";
import { cached, synchronise } from "./drive.js";
import { finder } from "./finder.js";
import { buildLibrary, isWebAddress } from "./library.js";

const invoke = (command, args) => window.__TAURI__.core.invoke(command, args);
const $ = (id) => document.getElementById(id);
const darkSystem = matchMedia("(prefers-color-scheme: dark)");

let t = createTexts("en");
let library = buildLibrary({});

let visit = 0;
/** The panel fades away, and only then the window is hidden; it stays invisible until the next time. */
function hide() {
  const left = ++visit;
  $("panel").classList.remove("arriving");
  $("panel").classList.add("leaving");
  setTimeout(() => {
    // Called up again while leaving: it stays.
    if (left !== visit) return;
    $("panel").classList.add("away");
    $("panel").classList.remove("leaving");
    invoke("hide_quick");
  }, 110);
}

function arrive() {
  visit++;
  const panel = $("panel");
  panel.classList.remove("away", "leaving", "arriving");
  void panel.offsetWidth; // starts the animation again
  panel.classList.add("arriving");
  refresh().then(freshen);
}

/** With the main window closed, nobody else brings the library up to date. */
async function freshen() {
  if (Date.now() - Number(localStorage.getItem("lastSync") ?? 0) < 60 * 1000 || (await invoke("main_open"))) return;
  try {
    await synchronise();
  } catch {
    return; // not connected, or no network: what was read before stays
  }
  localStorage.setItem("lastSync", String(Date.now()));
  library = buildLibrary((await cached()).records);
  search.again();
}
const textOf = (item) => item.url || (item.kind === "TEXT" ? item.description || item.title : "");

/** A link opens; a written note, which has nothing to open, is copied. */
async function use({ item }) {
  if (isWebAddress(item.url)) await invoke("open_link", { address: item.url });
  else if (textOf(item)) await navigator.clipboard.writeText(textOf(item));
  else return;
  hide();
}

const search = finder({ input: $("search"), list: $("results"), library: () => library, words: () => t, use });

/** Each time the window comes up: today's theme, language and library, and an empty search. */
async function refresh() {
  const language = localStorage.getItem("language") ?? (navigator.language.toLowerCase().startsWith("it") ? "it" : "en");
  t = createTexts(language);
  document.documentElement.lang = language;
  document.documentElement.dataset.theme = localStorage.getItem("theme") ?? (darkSystem.matches ? "dark" : "light");
  $("search").placeholder = t("search");
  $("keys").textContent = t("quick_keys");
  $("search").focus();
  library = buildLibrary((await cached()).records);
  search.reset();
}

document.addEventListener("contextmenu", (event) => {
  if (event.target !== $("search")) event.preventDefault();
});
document.addEventListener("keydown", async (event) => {
  const item = search.chosen()?.item;
  const nothingSelected = $("search").selectionStart === $("search").selectionEnd;
  if (event.key === "Escape") {
    event.preventDefault();
    hide();
  } else if (event.ctrlKey && event.key.toLowerCase() === "c" && nothingSelected && item && textOf(item)) {
    event.preventDefault();
    await navigator.clipboard.writeText(textOf(item));
    hide();
  }
});
window.__TAURI__.event?.listen("shown", arrive);
// Asked by Windows' side: another window was clicked, or the shortcut was pressed again.
window.__TAURI__.event?.listen("dismiss", hide);
// The window was built just now: it is shown once there is something to show.
refresh().then(() => invoke("quick_ready"));
