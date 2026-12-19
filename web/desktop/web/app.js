import { createTexts, languages } from "./i18n.js";
import { finder } from "./finder.js";
import { closeModal, dismissible, openModal, places, settle } from "./motion.js";
import { watchScrollbars } from "./scrollbars.js";
import { checkIsDue, isNewer, isPutOff, putOff, windowsRelease } from "./updates.js";
import { shortcutFrom, shortcutLabel } from "./keys.js";
import { cssColor, el, icon, iconNameOf, inkOn, sourceOf, titleOf } from "./dom.js";
import { cached, dropEdits, forget, hurry, pending, picture, queueEdits, queueSave, synchronise, waiting } from "./drive.js";
import { fillNew, forgetWanted, progress, recover, recoveryLog, stopRecovery, unfilled, want } from "./recover.js";
import { missingCount } from "./pages.js";
import { applyEdit, collectionAndSaves, moveItem, pinCollection, pinItem } from "./edit.js";
import { linkIn, newSave, stamp } from "./save.js";
import { COLLECTION_COLORS, COLLECTION_ICONS, DEFAULT_COLOR, DEFAULT_ICON, DEFAULT_SORT, NAME_MAX, SORTS, TAG_MAX, addTagPlan, cleanTag, collectionChanges, collectionFile, linkFile, newCollection, sortItems, tagFile } from "./organise.js";
import { ALL, UNSORTED, buildLibrary, fileOf, hostOf, isWebAddress, pictureFiles, pictureOf, plain, playTime, readSpace, spaceText, visibleItems } from "./library.js";
import { flagElement, iconElement } from "./shared/svg.js";

const invoke = (command, args) => window.__TAURI__.core.invoke(command, args);
const $ = (id) => document.getElementById(id);
const FLAGS = { en: ["uk", "us"], it: ["it"] };
const LANGUAGE_NAMES = { en: "English", it: "Italiano" };
const SYNC_EVERY = 5 * 60 * 1000;
/** How long a deleted save can be brought back before the deletion is sent. */
const UNDO = 6000;

const saved = (key) => localStorage.getItem(key);
const darkSystem = matchMedia("(prefers-color-scheme: dark)");
const systemTheme = () => (darkSystem.matches ? "dark" : "light");
const state = {
  // Until the user picks light or dark, the theme is the one Windows is using.
  theme: saved("theme") ?? systemTheme(),
  language: saved("language") ?? (navigator.language.toLowerCase().startsWith("it") ? "it" : "en"),
  account: "disconnected", // "setup", "disconnected", "connecting" or "connected"
  records: {},
  library: buildLibrary({}),
  unlocked: false, // private collections, until the window is put away
  helloReady: false,
  pictures: pictureFiles([]),
  collection: ALL,
  item: null,
  query: "",
  tag: null, // a tag chosen to filter the saves
  update: null, // the newer version found, { version, page, installer, sha256 }
  updateStatus: "", // what the settings say of the last look
  columns: Number(saved("columns")) || 0, // columns of the grid of saves; 0: as many as fit
  syncing: false,
  problem: null,
  lastSync: 0,
  space: null, // how full the Google account is, asked when the settings open
  shortcutOn: saved("quickOn") !== "false",
  shortcutKeys: saved("quickKeys") ?? "Control+Alt+KeyK",
  shortcutTaken: false,
};
let t = createTexts(state.language);

// ---------------------------------------------------------------- building blocks

/** Pictures are fetched only when they come near the screen. */
const near = new IntersectionObserver((entries) => {
  for (const entry of entries) {
    if (!entry.isIntersecting) continue;
    near.unobserve(entry.target);
    entry.target.load();
  }
}, { rootMargin: "300px" });

/** The name the file had when it was saved, as Drive keeps it. */
const originalName = (item) => state.pictures.originals.get(item.id)?.name.slice(39);

function shot(item, className = "") {
  const box = el("div", { class: `shot ${className}` }, icon(iconNameOf(item, originalName(item))));
  const from = pictureOf(item, state.pictures);
  if (from) {
    box.load = async () => {
      try {
        const image = el("img", { alt: "", referrerpolicy: "no-referrer", draggable: "false" });
        image.src = from.web ?? (await picture(from.drive, from.mime));
        image.onerror = () => image.remove();
        box.prepend(image);
      } catch {
        // No picture: the icon of its kind stays.
      }
    };
    near.observe(box);
  }
  if (item.isPinned) box.append(el("span", { class: "pin", title: t("pinned") }, icon("pinned")));
  return box;
}

// ---------------------------------------------------------------- the three columns

const sortOf = (collection) => (SORTS.includes(saved(`sort:${collection}`)) ? saved(`sort:${collection}`) : DEFAULT_SORT);

/** The saves on screen: those of the collection (or found by the search), of the chosen tag, in the order chosen for it. */
function items() {
  let list = visibleItems(state.library, state.collection, state.query);
  if (state.tag) list = list.filter((item) => item.tagLinks.some((tag) => tag.id === state.tag));
  return state.query ? list : sortItems(list, sortOf(state.collection));
}

function collectionRow({ id, name, color, iconKey, count, isPrivate, locked, isPinned }) {
  const tile = el("span", { class: "tile" }, color === null ? icon(iconKey) : iconElement(iconKey));
  if (color !== null) {
    tile.style.background = cssColor(color);
    tile.style.color = inkOn(color);
  }
  return el(
    "button",
    {
      class: `btn collection${state.collection === id && !state.query ? " chosen" : ""}`,
      "aria-disabled": locked && !state.helloReady ? "true" : false,
      title: !locked ? name : t(state.helloReady ? "private_hint" : "private_no_hello"),
      onclick: () => {
        if (locked) return unlock(id);
        state.collection = id;
        state.tag = null;
        state.item = null;
        state.query = "";
        $("search").value = "";
        showCollections();
        showSaves(true, true);
        showDetails();
      },
      oncontextmenu: (event) => showCollectionMenu(event, id),
    },
    tile,
    el("span", { class: "name" }, name),
    isPinned ? icon("pinned", "mark") : null,
    isPrivate ? icon("lock", "mark") : null,
    locked ? null : el("span", { class: "count" }, String(count)),
  );
}

function showCollections() {
  const column = $("collections");
  column.replaceChildren(el(
    "div",
    { class: "column-head" },
    el("h2", { class: "label" }, t("collections")),
    state.account === "connected" ? el("button", { class: "btn icon small", title: t("new_collection"), "aria-label": t("new_collection"), onclick: () => openCollection() }, icon("add")) : null,
  ));
  if (state.account !== "connected") {
    column.append(el(
      "div",
      { class: "neo large empty" },
      el("h2", {}, t("no_collections")),
      el("p", { class: "muted" }, t("no_collections_hint")),
      el("button", { class: "btn accent", disabled: state.account !== "disconnected", onclick: connect }, t("connect_drive")),
      state.account === "setup" ? el("p", { class: "muted small" }, t("drive_not_ready")) : null,
      state.account === "connecting" ? el("p", { class: "muted small" }, t("connecting")) : null,
    ));
    return;
  }
  const { collections, unsorted, items: all } = state.library;
  column.append(collectionRow({ id: ALL, name: t("all_saves"), color: null, iconKey: "all", count: all.length }));
  for (const c of collections) {
    column.append(collectionRow({ id: c.id, name: c.name, color: c.color, iconKey: c.icon, count: c.count, isPrivate: c.isPrivate, locked: c.locked, isPinned: c.isPinned }));
  }
  if (unsorted) column.append(collectionRow({ id: UNSORTED, name: t("unsorted"), color: null, iconKey: "all", count: unsorted }));
  if (state.library.tagList.length) {
    column.append(el("h2", { class: "label tags-label" }, t("tags")), el("div", { class: "chips" }, ...state.library.tagList.map(tagButton)));
  }
}

/** A tag in the left column: a click shows only the saves that have it; a right click can delete it. */
function tagButton(tag) {
  const button = el(
    "button",
    {
      class: "chip tag",
      "aria-pressed": String(state.tag === tag.id),
      title: tag.name,
      onclick: () => {
        state.tag = state.tag === tag.id ? null : tag.id;
        // A tag belongs to the whole library, so its saves are looked for in all of it.
        if (state.tag) {
          state.collection = ALL;
          state.item = null;
        }
        showCollections();
        showSaves(true);
        showDetails();
      },
      oncontextmenu: (event) => {
        event.preventDefault();
        openMenu(event.clientX, event.clientY, [["delete", t("delete_tag"), () => confirmDeleteTag(tag), { danger: true }]]);
      },
    },
    `#${tag.name}`,
    el("span", { class: "count" }, String(tag.count)),
  );
  paint(button, tag.color);
  return button;
}

/** [moving]: the cards already there are kept and slide to their new places; [toTop]: the list starts again from its top. */
function showSaves(moving = false, toTop = false) {
  const column = $("saves");
  const grid = column.querySelector(".grid");
  const before = moving ? places(grid, column) : new Map();
  const old = new Map(moving ? [...(grid?.querySelectorAll(":scope > .card:not(.ghost)") ?? [])].map((card) => [card.dataset.id, card]) : []);
  if (!moving) near.disconnect();
  const list = state.account === "connected" ? items() : [];
  column.replaceChildren(savesHead(list));
  if (!list.length) {
    column.append(el(
      "div",
      { class: "empty" },
      el("h2", {}, state.syncing ? t("syncing") : t("no_saves")),
      el("p", { class: "muted" }, t(state.query ? "no_results" : "no_saves_hint")),
    ));
    return;
  }
  const now = (id) => state.library.items.find((i) => i.id === id);
  const kept = (item) => (old.get(item.id)?.dataset.pinned === String(!!item.isPinned) ? old.get(item.id) : null);
  const card = (item) =>
    kept(item) ??
    el(
      "button",
      {
        class: `neo card${state.item === item.id ? " chosen" : ""}`,
        "data-id": item.id,
        "data-key": item.id,
        "data-pinned": String(!!item.isPinned),
        onclick: () => select(item.id),
        ondblclick: () => openLink(now(item.id) ?? item),
        oncontextmenu: (event) => showItemMenu(event, now(item.id) ?? item),
      },
      shot(item),
      el("span", { class: "text" }, el("strong", { class: "title" }, titleOf(item)), el("span", { class: "source" }, sourceOf(item))),
    );
  const next = el("div", { class: "grid" }, ...list.map(card));
  setColumns(next);
  column.append(next);
  if (toTop) column.scrollTop = 0;
  if (moving) settle(next, before, column);
}

/** "Saves · 12", the tag being filtered by, and the order (not while searching, which keeps the best match first). */
function savesHead(list) {
  const tag = state.library.tagList.find((one) => one.id === state.tag);
  const mode = sortOf(state.collection);
  return el(
    "div",
    { class: "column-head" },
    el("h2", { class: "label" }, `${t("saves")}${list.length ? ` · ${list.length}` : ""}`),
    tag ? paint(el("button", { class: "chip tag", "aria-pressed": "true", title: t("clear_tag"), onclick: () => { state.tag = null; showCollections(); showSaves(true); } }, `#${tag.name}`, icon("close")), tag.color) : null,
    state.account === "connected" && list.length > 1 ? columnsSlider() : null,
    state.account === "connected" && !state.query && list.length > 1
      ? el("button", { class: "btn sort", title: t("sort_saves"), onclick: (event) => showSortMenu(event.currentTarget) }, icon("sort"), t(`sort_${mode}`))
      : null,
  );
}

/** How many cards sit side by side: as many as fit, until the slider is moved. */
const fittingColumns = () => Math.max(1, Math.min(8, Math.floor(($("saves").clientWidth - 40 + 18) / (190 + 18))));

/** The number is shown under the thumb, and follows it, while the pointer is on the slider or it is being moved. */
const SLIDER_WIDTH = 110;
const THUMB = 22;

function columnsSlider() {
  const slider = el("input", { class: "slider", type: "range", min: "1", max: "8", step: "1", value: String(state.columns || fittingColumns()), "aria-label": t("columns") });
  const bubble = el("output", { class: "bubble", "aria-hidden": "true" });
  const showNumber = () => {
    bubble.textContent = slider.value;
    bubble.style.left = `${THUMB / 2 + ((Number(slider.value) - 1) / 7) * (SLIDER_WIDTH - THUMB)}px`;
  };
  showNumber();
  slider.addEventListener("input", () => {
    showNumber();
    state.columns = Number(slider.value);
    localStorage.setItem("columns", String(state.columns));
    const column = $("saves");
    const grid = column.querySelector(".grid");
    if (!grid) return;
    const before = places(grid, column);
    setColumns(grid);
    settle(grid, before, column);
  });
  return el("label", { class: "columns", title: t("columns") }, icon("grid"), el("span", { class: "slider-wrap" }, slider, bubble));
}

const setColumns = (grid) => {
  if (state.columns) grid.style.setProperty("--grid", `repeat(${state.columns}, minmax(0, 1fr))`);
};

function showSortMenu(button) {
  const now = sortOf(state.collection);
  const box = button.getBoundingClientRect();
  openMenu(box.left, box.bottom + 6, SORTS.map((mode) => [
    mode === now ? "check" : el("span", { class: "gap" }),
    t(`sort_${mode}_first`),
    () => {
      localStorage.setItem(`sort:${state.collection}`, mode);
      showSaves(true);
    },
  ]));
}

function section(title, ...content) {
  return [el("h2", { class: "label" }, title), ...content];
}

function showDetails() {
  const column = $("details");
  column.replaceChildren(el("h2", { class: "label" }, t("details")));
  const item = state.library.items.find((i) => i.id === state.item);
  if (!item) {
    column.append(el("div", { class: "neo large empty" }, el("p", { class: "muted" }, t("no_selection"))));
    return;
  }
  const collection = state.library.collections.find((c) => c.id === item.collectionId);
  const dot = el("i");
  dot.style.background = collection ? cssColor(collection.color) : "var(--ink-muted)";
  const date = new Intl.DateTimeFormat(state.language, { dateStyle: "medium", timeStyle: "short" }).format(item.createdAt ?? 0);
  const picturesItem = { ...item, isPinned: false };
  const web = isWebAddress(item.url);
  const file = fileOf(item, state.pictures);
  const action = (iconName, label, onclick, className = "") => el("button", { class: `btn ${className}`.trim(), onclick }, icon(iconName), el("span", {}, t(label)));
  // What matters most gets a row of its own; the rest share the rows below it when there is room.
  const primary = web
    ? el("button", { class: "btn accent primary", onclick: () => openLink(item) }, icon("open"), el("span", {}, t("open_link")))
    : file?.canOpen ? action("open", "open_file", () => openFile(file), "accent primary") : null;
  const others = [
    web ? el("button", { class: "btn", onclick: (e) => copy(item.url, e.currentTarget, "copy_link") }, icon("copy"), el("span", {}, t("copy_link"))) : null,
    item.kind === "TEXT" ? el("button", { class: "btn", onclick: (e) => copy(item.description || item.title, e.currentTarget, "copy_text") }, icon("copy"), el("span", {}, t("copy_text"))) : null,
    file?.isImage ? action("image", "copy_image", () => copyImage(file)) : null,
    file ? action("download", "download", () => download(file)) : null,
    action("edit", "edit_save", () => openEdit(item)),
  ];

  column.append(...[
    item.kind === "TEXT" ? null : shot(picturesItem, "preview contain"),
    el("p", { class: "muted small" }, [sourceOf(item), item.author, playTime(item.durationMs)].filter(Boolean).join(" · ")),
    el("h2", {}, titleOf(item)),
    el("span", { class: "chip" }, dot, collection?.name ?? t("unsorted")),
    el("p", { class: "muted small" }, date),
    waiting().has(item.id) ? el("p", { class: "muted" }, t("not_sent_yet")) : null,
    el("div", { class: "actions" }, primary, ...others),
    !file && !web && item.kind !== "TEXT" ? el("p", { class: "muted" }, t("file_on_phone")) : null,
    ...section(t("tags"), tagEditor(item)),
    ...(item.description ? section(t("description"), el("p", { class: "written" }, item.description)) : []),
    ...(item.notes ? section(t("notes"), el("p", { class: "written" }, item.notes)) : []),
  ].filter(Boolean));
  for (const box of column.querySelectorAll(".shot")) box.load?.();
}

/** A tag takes its colour (the phone's, or the one picked from its name) and the ink that reads on it. */
function paint(element, color) {
  element.style.background = cssColor(color);
  element.style.color = inkOn(color);
  return element;
}

/** The tags of a save, each with a cross to take it off, and a box to give it another. */
function tagEditor(item) {
  const own = new Set(item.tagLinks.map((tag) => tag.id));
  const chips = item.tagLinks.map((tag) => {
    const chip = el("span", { class: "chip tag-chip" }, `#${tag.name}`, el("button", { class: "remove", type: "button", title: t("remove_tag"), "aria-label": `${t("remove_tag")}: ${tag.name}`, onclick: () => removeTag(item, tag.id) }, icon("close")));
    paint(chip, tag.color);
    return chip;
  });
  return el("div", { class: "tag-editor" }, chips.length ? el("div", { class: "chips" }, ...chips) : null, tagBox(item, own));
}

/**
 * A box to write a tag in: the tags that exist (and are not on the save yet) are listed as you type, and a tag that
 * does not exist yet is offered as "Create". Enter takes the one lit, or what was written.
 */
function tagBox(item, own) {
  const input = el("input", { class: "field", id: "tag-input", type: "text", role: "combobox", "aria-expanded": "false", "aria-controls": "tag-options", "aria-autocomplete": "list", maxlength: String(TAG_MAX), placeholder: t("add_tag"), "aria-label": t("add_tag"), autocomplete: "off", spellcheck: "false" });
  const list = el("ul", { class: "tag-options neo", id: "tag-options", role: "listbox", hidden: true });
  let options = [];
  let lit = -1;
  const choose = (name) => {
    input.value = "";
    addTag(item, name);
  };
  const draw = () => {
    const typed = cleanTag(input.value);
    const words = plain(typed);
    options = state.library.tagList.filter((tag) => !own.has(tag.id) && plain(tag.name).includes(words)).slice(0, 8).map((tag) => ({ name: tag.name, tag }));
    if (typed && !state.library.tagList.some((tag) => plain(tag.name) === words)) options.push({ name: typed, create: true });
    lit = Math.min(lit, options.length - 1);
    list.replaceChildren(...options.map((option, index) => {
      const row = el(
        "li",
        { class: `option${index === lit ? " lit" : ""}`, role: "option", "aria-selected": String(index === lit), onpointerdown: (event) => event.preventDefault(), onclick: () => choose(option.name) },
        option.create ? icon("add") : el("i"),
        el("span", { class: "text" }, option.create ? t("create_tag").replace("{name}", `#${option.name}`) : `#${option.name}`),
        option.tag ? el("span", { class: "count" }, String(option.tag.count)) : null,
      );
      if (option.tag) row.querySelector("i").style.background = cssColor(option.tag.color);
      return row;
    }));
    list.hidden = !options.length || document.activeElement !== input;
    input.setAttribute("aria-expanded", String(!list.hidden));
    if (!list.hidden) list.scrollIntoView({ block: "nearest" });
  };
  input.addEventListener("input", () => {
    lit = -1;
    draw();
  });
  input.addEventListener("focus", draw);
  input.addEventListener("blur", () => {
    list.hidden = true;
    input.setAttribute("aria-expanded", "false");
  });
  input.addEventListener("keydown", (event) => {
    if (event.key === "ArrowDown" || event.key === "ArrowUp") {
      if (!options.length) return;
      event.preventDefault();
      lit = (lit + (event.key === "ArrowDown" ? 1 : -1) + options.length) % options.length;
      draw();
    } else if (event.key === "Enter") {
      event.preventDefault();
      const name = options[lit]?.name ?? input.value;
      if (cleanTag(name)) choose(name);
    } else if (event.key === "Escape" && !list.hidden) {
      event.preventDefault();
      event.stopPropagation();
      list.hidden = true;
    }
  });
  return el("div", { class: "tag-box" }, input, list);
}

function showLibrary() {
  showCollections();
  showSaves();
  showDetails();
}

function showHeader() {
  const search = $("search");
  search.placeholder = `${t("search")} · Ctrl+K`;
  search.disabled = state.account !== "connected";

  const sync = $("sync");
  sync.replaceChildren(icon("sync"));
  sync.title = t(state.syncing ? "syncing" : "sync_now");
  sync.hidden = state.account !== "connected";
  sync.classList.toggle("spinning", state.syncing);

  const add = $("add");
  add.replaceChildren(icon("add"));
  add.title = `${t("new_link")} · Ctrl+N`;
  add.hidden = state.account !== "connected";

  const lockButton = $("lock");
  lockButton.replaceChildren(icon("lock"));
  lockButton.title = t("lock_now");
  lockButton.hidden = !state.unlocked;

  const language = $("language");
  language.replaceChildren(el("span", { class: "flags" }, ...FLAGS[state.language].map(flagElement)));
  language.title = `${t("language")}: ${LANGUAGE_NAMES[state.language]}`;

  const theme = $("theme");
  theme.replaceChildren(el("span", { class: "ico" }, iconElement(state.theme === "light" ? "moon" : "sun")));
  theme.title = t(state.theme === "light" ? "theme_to_dark" : "theme_to_light");

  $("settings").replaceChildren(icon("settings"));
  $("settings").title = t("settings");
  for (const button of [add, lockButton, sync, language, theme, $("settings")]) button.setAttribute("aria-label", button.title);

  $("problem").hidden = !state.problem;
  $("problem").textContent = state.problem ? t(state.problem) : "";
}

function show() {
  t = createTexts(state.language);
  document.documentElement.lang = state.language;
  document.documentElement.dataset.theme = state.theme;
  // The title bar wears the same theme; null leaves it to Windows.
  window.__TAURI__.window?.getCurrentWindow().setTheme(saved("theme"));
  showHeader();
  showLibrary();
}

/** "light", "dark", or "system" to follow Windows, as on the phone. */
function setTheme(theme) {
  if (theme === "system") localStorage.removeItem("theme");
  else localStorage.setItem("theme", theme);
  state.theme = saved("theme") ?? systemTheme();
  show();
}

function setLanguage(language) {
  state.language = language;
  localStorage.setItem("language", language);
  show();
  setTrayTexts();
}

/** The menu of the icon near the clock is drawn by Windows: it gets its words from here. */
// At start the page can be ready a moment before the icon: then it asks again.
const setTrayTexts = () =>
  invoke("set_tray_texts", { open: t("tray_open"), search: t("quick_search"), quit: t("tray_quit") }).catch(() => setTimeout(setTrayTexts, 500));

// ---------------------------------------------------------------- actions

function select(id) {
  state.item = id;
  for (const card of document.querySelectorAll(".card")) card.classList.toggle("chosen", card.dataset.id === id);
  showDetails();
}

function openLink(item) {
  if (isWebAddress(item.url)) invoke("open_link", { address: item.url });
}

async function copy(text, button, label) {
  await navigator.clipboard.writeText(text);
  const words = button?.querySelector("span");
  if (!words) return;
  words.textContent = t("copied");
  setTimeout(() => (words.textContent = t(label)), 1500);
}

// ---------------------------------------------------------------- right-click menus

/**
 * Each entry is [icon, words, action, { danger, stays }], "-" for a line, or nothing at all. An entry that "stays"
 * puts other entries in the same menu.
 */
function openMenu(x, y, entries) {
  const menu = $("menu");
  menu.hidden = true;
  const draw = (list) => {
    menu.replaceChildren(...list.filter(Boolean).map((entry) => {
      if (entry === "-") return el("hr");
      const [mark, words, action, { danger = false, stays = false } = {}] = entry;
      const onclick = () => {
        if (!stays) menu.hidden = true;
        action(draw);
      };
      return el("button", { role: "menuitem", class: danger ? "danger" : false, onclick }, typeof mark === "string" ? icon(mark) : mark, el("span", {}, words));
    }));
    menu.hidden = false;
    menu.style.left = `${Math.max(8, Math.min(x, window.innerWidth - menu.offsetWidth - 8))}px`;
    menu.style.top = `${Math.max(8, Math.min(y, window.innerHeight - menu.offsetHeight - 8))}px`;
  };
  draw(entries);
}

function itemEntries(item) {
  const web = isWebAddress(item.url);
  const file = fileOf(item, state.pictures);
  return [
    web && ["open", t("open_link"), () => openLink(item)],
    web && ["copy", t("copy_link"), () => copy(item.url)],
    file?.canOpen && ["open", t("open_file"), () => openFile(file)],
    file?.isImage && ["image", t("copy_image"), () => copyImage(file)],
    file && ["download", t("download"), () => download(file)],
    (state.query || state.collection !== item.collectionId) && ["folder", t("show_in_collection"), () => goTo({ item })],
    ["edit", t("edit_save"), () => openEdit(item)],
    "-",
    [item.isPinned ? "pinned" : "pin", t(item.isPinned ? "unpin" : "pin"), () => change([`i_${item.id}.json`], { set: pinItem(!item.isPinned, Date.now()) })],
    ["move", t("move_to"), (draw) => draw(moveEntries(item)), { stays: true }],
    ["delete", t("delete"), () => deleteSave(item), { danger: true }],
  ];
}

/** Where a save can go: the open collections and "Unsorted", without the one it is in. */
function moveEntries(item) {
  const targets = [...state.library.collections.filter((c) => !c.locked), { id: UNSORTED, name: t("unsorted") }];
  return [
    ["back", t("back"), (draw) => draw(itemEntries(item)), { stays: true }],
    "-",
    ...targets.filter((c) => c.id !== item.collectionId).map((c) => {
      const dot = el("i");
      dot.style.background = c.color === undefined ? "var(--ink-muted)" : cssColor(c.color);
      return [dot, c.name, () => {
        change([`i_${item.id}.json`], { set: moveItem(c.id) });
        toast(`${t("moved_to")} ${c.name}`);
      }];
    }),
  ];
}

function showItemMenu(event, item) {
  event.preventDefault();
  select(item.id);
  openMenu(event.clientX, event.clientY, itemEntries(item));
}

function showCollectionMenu(event, id) {
  event.preventDefault();
  const collection = state.library.collections.find((c) => c.id === id);
  if (id === ALL || collection?.locked) return;
  openMenu(event.clientX, event.clientY, [
    ["add", t("new_link_here"), () => openSave("", id)],
    collection && ["edit", t("edit_collection"), () => openCollection(collection)],
    collection && "-",
    collection && [collection.isPinned ? "pinned" : "pin", t(collection.isPinned ? "unpin" : "pin"), () => change([`c_${id}.json`], { set: pinCollection(!collection.isPinned) })],
    collection && ["delete", t("delete"), () => confirmDelete(collection), { danger: true }],
  ]);
}

// ---------------------------------------------------------------- changing and deleting

/** Draws again after a change made here, letting the cards slide. */
function redraw() {
  rebuild();
  showCollections();
  showSaves(true);
  showDetails();
}

/** Shows the change at once and sends it to Drive; with [wait], only after that long. */
function change(names, what, wait = 0) {
  const now = Date.now();
  const ops = names.map((name) => {
    const { device, clock } = stamp(localStorage, now, state.records[name]?.rev ?? 0);
    return { name, clock, device, now, ...what, ...(wait ? { after: now + wait } : {}) };
  });
  queueEdits(ops);
  const records = { ...state.records };
  for (const op of ops) records[op.name] = applyEdit(records[op.name], op) ?? records[op.name];
  state.records = records;
  redraw();
  if (wait) setTimeout(sync, wait + 100);
  else sync();
  return ops;
}

/** A save goes at once, without asking; for a few seconds it can be brought back. */
function deleteSave(item) {
  const ops = change([`i_${item.id}.json`], { delete: true }, UNDO);
  toast(t("deleted"), {
    lasts: UNDO - 500,
    label: t("undo"),
    action: async () => {
      dropEdits(ops);
      takeLibrary(await cached());
      redraw();
    },
  });
}

/** A collection takes its saves with it, so it is asked again. */
function confirmDelete(collection) {
  const dialog = $("confirm");
  const count = collectionAndSaves(state.records, collection.id).length - 1;
  const words = count === 1 ? t("delete_collection_one") : count ? t("delete_collection_many").replace("{n}", count) : t("delete_collection_empty");
  dialog.replaceChildren(
    el("h1", {}, t("delete_named").replace("{name}", collection.name)),
    el("p", {}, words),
    el("div", { class: "choices cols-2" },
      el("button", { class: "btn", onclick: () => closeModal(dialog) }, t("cancel")),
      el("button", {
        class: "btn danger",
        onclick: () => closeModal(dialog, () => change(collectionAndSaves(state.records, collection.id), { delete: true })),
      }, t("delete"))),
  );
  openModal(dialog);
}

// ---------------------------------------------------------------- tags

/** Gives a save a tag by its name: the tag is made if it is new (as on the phone, where names are one per tag). */
function addTag(item, text) {
  const plan = addTagPlan(state.records, item.id, text, stamp(localStorage));
  if (!plan) {
    $("tag-input")?.focus();
    return;
  }
  for (const made of plan.saves) queueSave(made);
  state.records = { ...state.records, ...Object.fromEntries(plan.saves.map((made) => [made.name, made.record])) };
  if (plan.revive.length) change(plan.revive, { revive: true });
  else {
    redraw();
    sync();
  }
  $("tag-input")?.focus();
}

function removeTag(item, tagId) {
  change([linkFile(item.id, tagId)], { delete: true });
  $("tag-input")?.focus();
}

/** A tag goes from every save, as on the phone, so it is asked again. */
function confirmDeleteTag(tag) {
  const dialog = $("confirm");
  dialog.replaceChildren(
    el("h1", {}, t("delete_tag_named").replace("{name}", `#${tag.name}`)),
    el("p", {}, t(tag.count === 1 ? "delete_tag_one" : "delete_tag_many").replace("{n}", tag.count)),
    el("div", { class: "choices cols-2" },
      el("button", { class: "btn", onclick: () => closeModal(dialog) }, t("cancel")),
      el("button", { class: "btn danger", onclick: () => closeModal(dialog, () => change([tagFile(tag.id)], { delete: true })) }, t("delete"))),
  );
  openModal(dialog);
}

// ---------------------------------------------------------------- name and notes of a save

function openEdit(item) {
  const dialog = $("dialog");
  if (document.querySelector("dialog[open]")) return;
  $("menu").hidden = true;
  const title = el("input", { class: "field", id: "edit-title", type: "text", autocomplete: "off", value: item.title ?? "" });
  const notes = el("textarea", { class: "field", id: "edit-notes", rows: "6" }, item.notes ?? "");
  const form = el(
    "form",
    {
      class: "form scroll-body",
      novalidate: true,
      onsubmit: (event) => {
        event.preventDefault();
        const name = title.value.trim();
        if (!name) return title.focus();
        const set = {};
        if (name !== (item.title ?? "")) set.title = name;
        const written = notes.value.trim() || null;
        if (written !== (item.notes || null)) set.notes = written;
        closeModal(dialog, () => {
          if (Object.keys(set).length) change([`i_${item.id}.json`], { set });
        });
      },
    },
    el("div", { class: "head" }, el("h1", {}, t("edit_save")), el("button", { class: "btn icon", type: "button", title: t("close"), "aria-label": t("close"), onclick: () => closeModal(dialog) }, icon("close"))),
    el("label", { class: "label", for: "edit-title" }, t("title")),
    title,
    el("label", { class: "label", for: "edit-notes" }, t("notes")),
    notes,
    el("div", { class: "choices cols-2" },
      el("button", { class: "btn", type: "button", onclick: () => closeModal(dialog) }, t("cancel")),
      el("button", { class: "btn accent", type: "submit" }, t("save"))),
  );
  dialog.replaceChildren(form);
  openModal(dialog);
  title.focus();
  title.select();
}

// ---------------------------------------------------------------- a new collection, or a changed one

/** The same choices as on the phone: a name, one of 27 colours, one of the icons, and whether it is private. */
function openCollection(collection = null) {
  const dialog = $("dialog");
  if (state.account !== "connected" || document.querySelector("dialog[open]")) return;
  $("menu").hidden = true;
  const chosen = {
    name: collection?.name ?? "",
    color: collection?.color ?? DEFAULT_COLOR,
    icon: collection?.icon ?? DEFAULT_ICON,
    isPrivate: !!collection?.isPrivate,
  };
  const name = el("input", { class: "field", id: "collection-name", type: "text", autocomplete: "off", maxlength: String(NAME_MAX), value: chosen.name, placeholder: t("collection_name") });
  const tile = el("span", { class: "tile large" });
  const swatches = COLLECTION_COLORS.map((color) => {
    const button = el("button", { class: "swatch", type: "button", title: cssColor(color), "aria-label": cssColor(color), onclick: () => { chosen.color = color; refresh(); } });
    button.style.background = cssColor(color);
    button.dataset.color = String(color);
    return button;
  });
  const icons = COLLECTION_ICONS.map((key) => {
    const button = el("button", { class: "icon-choice", type: "button", title: key, "aria-label": key, onclick: () => { chosen.icon = key; refresh(); } }, iconElement(key));
    button.dataset.icon = key;
    return button;
  });
  const toggle = el("button", { class: "toggle", type: "button", role: "switch", "aria-checked": String(chosen.isPrivate), "aria-label": t("private_collection") });
  toggle.addEventListener("click", () => {
    chosen.isPrivate = !chosen.isPrivate;
    refresh();
  });
  const hint = el("p", { class: "muted small" });
  function refresh() {
    tile.style.background = cssColor(chosen.color);
    tile.style.color = inkOn(chosen.color);
    tile.replaceChildren(iconElement(chosen.icon));
    for (const button of swatches) button.setAttribute("aria-pressed", String(Number(button.dataset.color) === chosen.color));
    for (const button of icons) button.setAttribute("aria-pressed", String(button.dataset.icon === chosen.icon));
    toggle.setAttribute("aria-checked", String(chosen.isPrivate));
    hint.textContent = chosen.isPrivate ? t(state.helloReady ? "private_collection_hint" : "private_no_hello") : t("private_collection_off");
  }
  refresh();
  const form = el(
    "form",
    {
      class: "form scroll-body",
      novalidate: true,
      onsubmit: (event) => {
        event.preventDefault();
        chosen.name = name.value;
        if (!name.value.trim()) return name.focus();
        if (collection) {
          const set = collectionChanges(collection, chosen);
          closeModal(dialog, () => {
            if (Object.keys(set).length) change([collectionFile(collection.id)], { set });
          });
          return;
        }
        const made = newCollection(chosen, stamp(localStorage));
        queueSave(made);
        state.records = { ...state.records, [made.name]: made.record };
        closeModal(dialog, () => {
          rebuild();
          // A private one is closed until Windows Hello opens it, so it is not shown.
          if (!made.record.fields.isPrivate) {
            state.collection = made.record.key;
            state.tag = null;
            state.item = null;
            state.query = "";
            $("search").value = "";
          }
          showLibrary();
          sync();
        });
      },
    },
    el("div", { class: "head" }, el("h1", {}, t(collection ? "edit_collection" : "new_collection")), el("button", { class: "btn icon", type: "button", title: t("close"), "aria-label": t("close"), onclick: () => closeModal(dialog) }, icon("close"))),
    el("div", { class: "name-row" }, tile, name),
    el("h2", { class: "label" }, t("color")),
    el("div", { class: "swatches" }, ...swatches),
    el("h2", { class: "label" }, t("icon")),
    el("div", { class: "icon-choices" }, ...icons),
    switchRow(el("div", {}, el("h2", {}, t("private_collection")), hint), toggle),
    el("div", { class: "choices cols-2" },
      el("button", { class: "btn", type: "button", onclick: () => closeModal(dialog) }, t("cancel")),
      el("button", { class: "btn accent", type: "submit" }, t(collection ? "save" : "create"))),
  );
  dialog.replaceChildren(form);
  openModal(dialog);
  name.focus();
  name.select();
}

// ---------------------------------------------------------------- saved files

/** A short message at the bottom, with at most one thing to do about it. */
let toastTimer = null;
function toast(message, { label, action, lasts = 3000 } = {}) {
  const box = $("toast");
  clearTimeout(toastTimer);
  box.hidden = true;
  box.replaceChildren(el("span", {}, message), ...(action ? [el("button", { class: "btn", onclick: () => { box.hidden = true; action(); } }, label)] : []));
  box.hidden = false;
  toastTimer = setTimeout(() => (box.hidden = true), lasts);
}

async function openFile({ id, name }) {
  toast(t("opening"), { lasts: 3_600_000 }); // a long video takes a while
  try {
    await invoke("file_open", { id, name });
    $("toast").hidden = true;
  } catch {
    toast(t("file_failed"));
  }
}

async function download({ id, name }) {
  toast(t("downloading"), { lasts: 3_600_000 });
  const stop = await window.__TAURI__.event?.listen("download", ({ payload: [which, percent] }) => {
    if (which === id) downloadProgress(percent);
  });
  try {
    toast(`${t("saved_in_downloads")} ${await invoke("file_download", { id, name })}`, { lasts: 5000 });
  } catch {
    toast(t("file_failed"));
  } finally {
    stop?.();
  }
}

// The percentage and its bar, inside the toast that says a file is coming down.
function downloadProgress(percent) {
  const line = el("span", { class: "line" }, el("i", {}));
  line.firstChild.style.width = `${percent}%`;
  $("toast").replaceChildren(el("span", {}, `${t("downloading")} ${percent}%`), line);
}

/** The clipboard only takes PNG: the picture is redrawn as one. */
async function copyImage({ id }) {
  const asPng = async () => {
    const data = await invoke("drive_picture", { id });
    const bitmap = await createImageBitmap(new Blob([Uint8Array.from(atob(data), (c) => c.charCodeAt(0))]));
    const canvas = new OffscreenCanvas(bitmap.width, bitmap.height);
    canvas.getContext("2d").drawImage(bitmap, 0, 0);
    return canvas.convertToBlob({ type: "image/png" });
  };
  try {
    // Asked at once, while the click still counts; the picture arrives when it is ready.
    await navigator.clipboard.write([new ClipboardItem({ "image/png": asPng() })]);
    toast(t("image_copied"));
  } catch {
    toast(t("file_failed"));
  }
}

/** The library as it may be seen now; whatever is no longer visible is also no longer chosen. */
function rebuild() {
  state.library = buildLibrary(state.records, state.unlocked);
  if (state.item && !state.library.items.some((i) => i.id === state.item)) state.item = null;
  const collections = new Set([ALL, UNSORTED, ...state.library.collections.filter((c) => !c.locked).map((c) => c.id)]);
  if (!collections.has(state.collection)) state.collection = ALL;
  if (state.tag && !state.library.tagList.some((tag) => tag.id === state.tag)) state.tag = null;
}

function takeLibrary({ records, files }) {
  state.records = records;
  state.pictures = pictureFiles(files);
  rebuild();
}

let syncAgain = false;
let running = null;
/** One synchronisation at a time; the promise ends when everything asked for meanwhile has gone too. */
function sync() {
  if (state.account !== "connected") return Promise.resolve();
  if (running) {
    // Something saved while a synchronisation runs goes with one more, right after.
    syncAgain = true;
    return running;
  }
  running = (async () => {
    do {
      syncAgain = false;
      await syncOnce();
    } while (syncAgain && state.account === "connected");
  })().finally(() => (running = null));
  return running;
}

async function syncOnce() {
  state.syncing = true;
  showHeader();
  if (!state.library.items.length) showSaves();
  const snapshot = () => JSON.stringify([state.library, [...state.pictures.previews.keys()], [...waiting()]]);
  const before = snapshot();
  try {
    takeLibrary(await synchronise());
    state.problem = null;
    state.lastSync = Date.now();
    localStorage.setItem("lastSync", String(state.lastSync)); // the small search looks at it too
    state.syncing = false;
    // The screen is drawn again only if something changed, so that scrolling is not disturbed every few minutes.
    if (before !== snapshot() || !state.library.items.length) showLibrary();
  } catch (error) {
    state.syncing = false;
    if (String(error) === "signed-out") state.account = "disconnected";
    state.problem = String(error) === "signed-out" ? null : "sync_failed";
    showLibrary();
  }
  showHeader();
}

/** The window was closed: whatever is waiting goes to Drive, then the page itself is closed to free its memory. */
async function putAway() {
  lock();
  $("menu").hidden = true;
  $("toast").hidden = true;
  // The window may have been closed while new keys were being chosen.
  state.shortcutTaken = !(await applyShortcut());
  hurry();
  if (pending()) await sync();
  await stopRecovery();
  if (unfilled()) await fill();
  await invoke("rest");
}

// ---------------------------------------------------------------- what links are missing

/** Shows what has just been filled in. */
async function filled() {
  takeLibrary(await cached());
  redraw();
}

/** Title and picture for the links just saved here; then once more, to take in the new pictures. */
async function fill() {
  let some = false;
  await fillNew(() => state.records, async () => {
    some = true;
    await filled();
  });
  if (some) await sync();
}

function recoverySettings() {
  const left = missingCount(state.library.items, state.pictures.previews, recoveryLog(), Date.now());
  let words;
  if (progress.running) words = t("recover_running").replace("{n}", progress.current).replace("{total}", progress.total);
  else {
    const outcome = progress.stopped === "drive" ? t("sync_failed") : progress.total ? t("recover_done").replace("{n}", progress.done).replace("{total}", progress.total) : "";
    const count = left === 1 ? t("recover_one") : left ? t("recover_many").replace("{n}", left) : t("recover_none");
    words = [outcome, progress.refused ? t("recover_refused") : "", count].filter(Boolean).join(" ");
  }
  return el("div", { class: "setting", id: "recovery" },
    el("div", {}, el("h2", {}, t("recover_title")), el("p", { class: "muted small", role: "status" }, words), el("p", { class: "muted small" }, t("recover_hint"))),
    el("button", { class: "btn", disabled: progress.running || !left, onclick: startRecovery }, t("recover_button")));
}

const showRecovery = () => $("recovery")?.replaceWith(recoverySettings());

async function startRecovery() {
  const running = recover(state.library.items, state.pictures.previews, showRecovery, filled);
  showRecovery();
  await running;
  await sync();
  showRecovery();
}

// ---------------------------------------------------------------- private collections

async function checkHello() {
  const ready = await invoke("hello_ready").catch(() => false);
  if (ready === state.helloReady) return;
  state.helloReady = ready;
  showCollections();
}

let asking = false;
/** Windows asks who is there; a yes opens every private collection, as on the phone. */
async function unlock(collectionId) {
  if (!state.helloReady || asking) return;
  asking = true;
  const yes = await invoke("hello_unlock", { message: t("hello_message") }).catch(() => false);
  asking = false;
  if (!yes) return;
  state.unlocked = true;
  state.collection = collectionId;
  state.item = null;
  state.query = "";
  $("search").value = "";
  rebuild();
  show();
}

function lock() {
  if (!state.unlocked) return;
  state.unlocked = false;
  $("menu").hidden = true;
  $("toast").hidden = true;
  for (const dialog of [$("palette"), $("save"), $("confirm"), $("dialog")]) {
    dialog.classList.remove("closing");
    if (dialog.open) dialog.close();
  }
  rebuild();
  show();
}

// ---------------------------------------------------------------- a new link

function openSave(link = "", into = null) {
  if (state.account !== "connected" || document.querySelector("dialog[open]")) return;
  $("menu").hidden = true;
  $("save-heading").textContent = t("new_link");
  for (const [id, key] of [["link", "link"], ["title", "title_optional"], ["notes", "notes"], ["collection", "collection"]]) $(`save-${id}-label`).textContent = t(key);
  $("save-cancel").textContent = t("cancel");
  $("save-ok").textContent = t("save");
  $("save-form").reset();
  $("save-link").value = link;
  const open = state.library.collections.filter((c) => !c.locked);
  $("save-collection").replaceChildren(...open.map((c) => el("option", { value: c.id }, c.name)), el("option", { value: UNSORTED }, t("unsorted")));
  // The collection on screen, otherwise the one used the last time.
  const wanted = [into, state.collection, saved("lastCollection")].find((id) => id === UNSORTED || open.some((c) => c.id === id));
  $("save-collection").value = wanted ?? UNSORTED;
  noteAboutLink();
  openModal($("save"));
  $(link ? "save-title" : "save-link").focus();
}

/** Says, before saving, that the same address is already in the library. */
function noteAboutLink(refused = false) {
  const url = linkIn($("save-link").value);
  const twin = url && state.library.items.find((i) => i.url && linkIn(i.url) === url);
  const where = twin && (state.library.collections.find((c) => c.id === twin.collectionId)?.name ?? t("unsorted"));
  $("save-note").textContent = refused && !url ? t("not_a_link") : twin ? `${t("already_saved")} ${where}` : "";
}

function saveLink(event) {
  event.preventDefault();
  const collectionId = $("save-collection").value;
  const values = { link: $("save-link").value, title: $("save-title").value, notes: $("save-notes").value, collectionId };
  if (!linkIn(values.link)) return noteAboutLink(true);
  const made = newSave(values, stamp(localStorage));
  queueSave(made);
  localStorage.setItem("lastCollection", collectionId);
  want(made.record.key);
  state.records = { ...state.records, [made.name]: made.record };
  rebuild();
  closeModal($("save"), () => goTo({ item: made.record.fields }));
  sync().then(fill);
}

async function connect() {
  state.account = "connecting";
  state.problem = null;
  show();
  try {
    await invoke("sign_in");
    await forget(); // another account may be signing in: nothing read from the previous one is kept
    state.account = "connected";
    show();
    await sync();
  } catch (error) {
    state.account = "disconnected";
    state.problem = String(error) === "no-drive-permission" ? "sign_in_no_drive" : "sign_in_failed";
    show();
  }
}

async function disconnect() {
  await stopRecovery();
  await invoke("sign_out");
  await forget({ unsent: true });
  forgetWanted();
  localStorage.removeItem("recoverLog");
  state.unlocked = false;
  state.space = null;
  state.account = "disconnected";
  takeLibrary({ records: {}, files: [] });
  show();
}

// ---------------------------------------------------------------- Ctrl+K

/** Shows a collection, or a save inside its collection, in the window behind the search. */
function goTo({ item, collection }) {
  state.collection = collection?.id ?? item.collectionId;
  state.item = item?.id ?? null;
  state.tag = null;
  state.query = "";
  $("search").value = "";
  showCollections();
  showSaves(true);
  showDetails();
  const card = document.querySelector(".card.chosen");
  card?.scrollIntoView({ block: "center" });
  card?.focus();
}

const palette = finder({
  input: $("palette-search"),
  list: $("palette-results"),
  library: () => state.library,
  words: () => t,
  collections: true,
  use: (result, event) => {
    closeModal($("palette"), () => goTo(result));
    if (event.ctrlKey && result.item) openLink(result.item);
  },
});

function togglePalette() {
  const dialog = $("palette");
  if (dialog.open) return closeModal(dialog);
  if (state.account !== "connected" || document.querySelector("dialog[open]")) return;
  $("menu").hidden = true;
  $("palette-search").placeholder = t("palette_placeholder");
  $("palette-keys").textContent = t("palette_keys");
  palette.reset();
  openModal(dialog);
  $("palette-search").focus();
}

// ---------------------------------------------------------------- the global shortcut

/** Gives Windows the chosen keys (or takes them back). False means another program has them. */
async function applyShortcut(on = state.shortcutOn, keys = state.shortcutKeys) {
  try {
    return await invoke("set_search_shortcut", { keys: on ? keys : null, label: on ? shortcutLabel(keys) : null });
  } catch {
    // The page can be ready a moment before the icon: then it asks again.
    await new Promise((done) => setTimeout(done, 500));
    return applyShortcut(on, keys);
  }
}

/** The button waits for the new keys; Esc, or leaving it, keeps the old ones. */
function chooseKeys(button) {
  applyShortcut(false);
  button.textContent = t("press_keys");
  const finish = async (keys) => {
    button.removeEventListener("keydown", pressed);
    button.removeEventListener("blur", left);
    let refused = false;
    if (keys && (await applyShortcut(true, keys))) {
      state.shortcutKeys = keys;
      state.shortcutTaken = false;
      localStorage.setItem("quickKeys", keys);
    } else {
      refused = !!keys;
      state.shortcutTaken = !(await applyShortcut());
    }
    openSettings(refused ? "keys_refused" : null);
  };
  const pressed = (event) => {
    event.preventDefault();
    event.stopPropagation();
    const keys = shortcutFrom(event);
    if (event.key === "Escape") finish(null);
    else if (keys) finish(keys);
  };
  const left = () => finish(null);
  button.addEventListener("keydown", pressed);
  button.addEventListener("blur", left);
}

// The whole row of a switch can be clicked, as on the phone.
function switchRow(words, toggle) {
  return el("div", { class: "setting switch-row", onclick: (event) => { if (!toggle.contains(event.target)) toggle.click(); } }, words, toggle);
}

function shortcutSettings(note) {
  const label = shortcutLabel(state.shortcutKeys);
  const toggle = el("button", { class: "toggle", role: "switch", "aria-checked": String(state.shortcutOn), "aria-label": t("quick_search") });
  toggle.addEventListener("click", async () => {
    state.shortcutOn = !state.shortcutOn;
    localStorage.setItem("quickOn", String(state.shortcutOn));
    state.shortcutTaken = !(await applyShortcut());
    openSettings();
  });
  const hint = note ?? (!state.shortcutOn ? "quick_search_off" : state.shortcutTaken ? "quick_search_taken" : "quick_search_hint");
  const keys = el("button", { class: "btn keys-button", onclick: () => chooseKeys(keys) }, label);
  return [
    switchRow(el("div", {}, el("h2", {}, t("quick_search")), el("p", { class: "muted small", role: "status" }, t(hint))), toggle),
    state.shortcutOn
      ? el("div", { class: "setting" }, keys, el("button", { class: "btn", onclick: () => { closeModal($("dialog")); invoke("show_quick"); } }, t("try_it")))
      : null,
  ];
}

// ---------------------------------------------------------------- how full Google is

/** The bar turns orange from 80% and red from 95%, as on the phone. */
function spaceSettings() {
  const space = state.space;
  const box = el("div", { class: "space", id: "space", hidden: !space });
  if (!space) return box;
  const size = (bytes) => spaceText(bytes, state.language);
  const words = space.free === null ? t("space_used").replace("{used}", size(space.used)) : t("space_used_free").replace("{used}", size(space.used)).replace("{free}", size(space.free));
  let bar = null;
  if (space.full !== null) {
    const percent = Math.floor(space.full * 100);
    const filled = el("i");
    filled.style.width = `${space.full * 100}%`;
    bar = el("div", { class: `bar${percent >= 95 ? " full" : percent >= 80 ? " almost" : ""}`, role: "progressbar", "aria-label": t("google_space"), "aria-valuenow": String(percent), "aria-valuemin": "0", "aria-valuemax": "100" }, filled);
  }
  box.append(...[
    el("div", { class: "space-head" }, el("span", {}, t("google_space")), space.full === null ? null : el("span", {}, `${Math.floor(space.full * 100)}%`)),
    bar,
    el("p", { class: "muted small" }, words),
  ].filter(Boolean));
  return box;
}

/** Not essential: without an answer the bar keeps what it showed, or is not there. */
async function askSpace() {
  const space = readSpace(await invoke("drive_space").catch(() => null));
  if (!space || state.account !== "connected") return;
  state.space = space;
  $("space")?.replaceWith(spaceSettings());
}

// ---------------------------------------------------------------- settings

async function openSettings(note) {
  const dialog = $("dialog");
  state.version = await currentVersion().catch(() => "");
  const autostart = await invoke("plugin:autostart|is_enabled").catch(() => false);
  const choice = (chosen, onclick, ...content) => el("button", { class: "btn", "aria-pressed": String(chosen), onclick }, ...content);
  const again = (action) => () => {
    action();
    openSettings();
  };
  const toggle = el("button", { class: "toggle", role: "switch", "aria-checked": String(autostart), "aria-label": t("start_with_windows") });
  toggle.addEventListener("click", async () => {
    const on = toggle.getAttribute("aria-checked") !== "true";
    await invoke(on ? "plugin:autostart|enable" : "plugin:autostart|disable");
    toggle.setAttribute("aria-checked", String(await invoke("plugin:autostart|is_enabled")));
  });

  dialog.replaceChildren(el("div", { class: "scroll-body" }, ...[
    el("div", { class: "head" }, el("h1", {}, t("settings")), el("button", { class: "btn icon", title: t("close"), "aria-label": t("close"), onclick: () => closeModal(dialog) }, icon("close"))),
    el("h2", { class: "label" }, t("language")),
    el("div", { class: "choices cols-2" }, ...languages.map((code) =>
      choice(code === state.language, again(() => setLanguage(code)), el("span", { class: "flags" }, ...FLAGS[code].map(flagElement)), LANGUAGE_NAMES[code]),
    )),
    el("h2", { class: "label" }, t("theme")),
    el("div", { class: "choices cols-3" }, ...["system", "light", "dark"].map((theme) => choice(theme === (saved("theme") ?? "system"), again(() => setTheme(theme)), t(theme)))),
    switchRow(el("div", {}, el("h2", {}, t("start_with_windows")), el("p", { class: "muted small" }, t("start_with_windows_hint"))), toggle),
    ...shortcutSettings(note),
    updateSettings(),
    state.account === "connected" ? recoverySettings() : null,
    state.account === "connected"
      ? el("div", { class: "setting" },
        el("div", {}, el("h2", {}, t("account")), el("p", { class: "muted small" }, t("disconnect_hint"))),
        el("button", { class: "btn", onclick: () => { closeModal(dialog); disconnect(); } }, t("disconnect")))
      : null,
    state.account === "connected" ? spaceSettings() : null,
  ].filter(Boolean)));
  openModal(dialog);
}

// ---------------------------------------------------------------- updates

const currentVersion = () => window.__TAURI__.app.getVersion();
const putOffNow = () => JSON.parse(saved("updateLater") ?? "null");

/** Looks at the releases: "available", "current" or "unreachable". Asked for by the user, a version put off is offered again. */
async function checkUpdate(manual = false) {
  try {
    const release = windowsRelease(await invoke("update_releases"));
    const current = await currentVersion();
    localStorage.setItem("updateChecked", String(Date.now()));
    if (release && isNewer(release.version, current)) {
      state.update = release;
      if (manual || !isPutOff(putOffNow(), release.version, Date.now())) showUpdate();
      return "available";
    }
    state.update = null;
    $("update").hidden = true;
    return "current";
  } catch {
    return "unreachable";
  }
}

/** A notice at the bottom right: update now, later, or see what is new. */
async function showUpdate(failed = false) {
  const release = state.update;
  if (!release) return;
  const box = $("update");
  const current = await currentVersion();
  box.replaceChildren(
    el("h2", {}, t("update_title").replace("{v}", release.version)),
    el("p", { class: failed ? "" : "muted small" }, failed ? t("update_failed") : t("update_body").replace("{current}", current)),
    el("div", { class: "choices cols-2" },
      el("button", { class: "btn accent", onclick: installUpdate }, t("update_now")),
      el("button", { class: "btn", onclick: () => { localStorage.setItem("updateLater", JSON.stringify(putOff(release.version, Date.now()))); box.hidden = true; } }, t("update_later"))),
    el("button", { class: "btn small", onclick: () => invoke("open_link", { address: release.page }) }, icon("open"), el("span", {}, t("update_whats_new"))),
  );
  box.hidden = false;
}

/** What is still to be sent goes to Drive first: the app closes itself when the installer starts. */
async function installUpdate() {
  const release = state.update;
  const box = $("update");
  const line = el("span", { class: "line" }, el("i", {}));
  const words = el("span", {}, t("update_downloading").replace("{n}", 0));
  box.replaceChildren(el("h2", {}, t("update_title").replace("{v}", release.version)), words, line);
  const stop = await window.__TAURI__.event?.listen("update-progress", ({ payload }) => {
    words.textContent = t("update_downloading").replace("{n}", payload);
    line.firstChild.style.width = `${payload}%`;
  });
  try {
    await stopRecovery();
    hurry();
    if (pending()) await sync();
    await invoke("update_install", { address: release.installer, sha256: release.sha256 });
  } catch {
    showUpdate(true);
  } finally {
    stop?.();
  }
}

function updateSettings() {
  const status = state.updateStatus || t("update_version").replace("{v}", state.version ?? "");
  const button = el("button", { class: "btn", onclick: async () => {
    button.disabled = true;
    state.updateStatus = t("update_checking");
    $("updates")?.replaceWith(updateSettings());
    const result = await checkUpdate(true);
    state.updateStatus = t({ available: "update_found", current: "update_current", unreachable: "update_unreachable" }[result]).replace("{v}", state.update?.version ?? "");
    $("updates")?.replaceWith(updateSettings());
  } }, t("update_check"));
  button.disabled = state.updateStatus === t("update_checking");
  return el("div", { class: "setting", id: "updates" }, el("div", {}, el("h2", {}, t("updates")), el("p", { class: "muted small", role: "status" }, status)), button);
}

// ---------------------------------------------------------------- the width of the details

const DETAILS_MIN = 300;
const DETAILS_DEFAULT = 340;
const detailsMax = () => Math.max(DETAILS_MIN, Math.min(760, Math.floor(window.innerWidth * 0.6)));

function setDetailsWidth(width, keep = false) {
  const clamped = Math.max(DETAILS_MIN, Math.min(detailsMax(), Math.round(width)));
  document.documentElement.style.setProperty("--details", `${clamped}px`);
  $("splitter").setAttribute("aria-valuenow", String(clamped));
  if (keep) localStorage.setItem("detailsWidth", String(clamped));
}

{
  const splitter = $("splitter");
  setDetailsWidth(Number(saved("detailsWidth")) || DETAILS_DEFAULT);
  splitter.title = "↔";
  splitter.addEventListener("pointerdown", (event) => {
    event.preventDefault();
    splitter.setPointerCapture(event.pointerId);
    splitter.classList.add("dragging");
    const move = (e) => setDetailsWidth(window.innerWidth - e.clientX);
    const stop = (e) => {
      splitter.removeEventListener("pointermove", move);
      splitter.removeEventListener("pointerup", stop);
      splitter.removeEventListener("pointercancel", stop);
      splitter.classList.remove("dragging");
      setDetailsWidth(window.innerWidth - e.clientX, true);
    };
    splitter.addEventListener("pointermove", move);
    splitter.addEventListener("pointerup", stop);
    splitter.addEventListener("pointercancel", stop);
  });
  splitter.addEventListener("dblclick", () => setDetailsWidth(DETAILS_DEFAULT, true));
  splitter.addEventListener("keydown", (event) => {
    const step = { ArrowLeft: 24, ArrowRight: -24 }[event.key];
    if (!step) return;
    event.preventDefault();
    setDetailsWidth((Number(saved("detailsWidth")) || DETAILS_DEFAULT) + step, true);
  });
  window.addEventListener("resize", () => setDetailsWidth(Number(saved("detailsWidth")) || DETAILS_DEFAULT));
}

// ---------------------------------------------------------------- events

darkSystem.addEventListener("change", () => {
  if (saved("theme")) return;
  state.theme = systemTheme();
  show();
});
$("theme").addEventListener("click", () => setTheme(state.theme === "light" ? "dark" : "light"));
$("language").addEventListener("click", () => setLanguage(languages[(languages.indexOf(state.language) + 1) % languages.length]));
$("settings").addEventListener("click", () => {
  openSettings();
  if (state.account === "connected") askSpace();
});
for (const dialog of document.querySelectorAll("dialog")) dismissible(dialog);
watchScrollbars();
$("sync").addEventListener("click", sync);
$("add").addEventListener("click", () => openSave());
$("lock").addEventListener("click", lock);
$("save-form").addEventListener("submit", saveLink);
$("save-cancel").addEventListener("click", () => closeModal($("save")));
$("save-link").addEventListener("input", () => noteAboutLink());
// A link pasted or dropped on the window (not into a box) is a link to save.
const intoABox = (target) => target.closest?.("input, textarea, select");
document.addEventListener("paste", (event) => {
  const link = !intoABox(event.target) && linkIn(event.clipboardData?.getData("text/plain"));
  if (link) openSave(link);
});
document.addEventListener("dragover", (event) => {
  if (!intoABox(event.target)) event.preventDefault();
});
document.addEventListener("drop", (event) => {
  if (intoABox(event.target)) return;
  event.preventDefault();
  const link = linkIn(event.dataTransfer.getData("text/uri-list").split(/\r?\n/)[0] || event.dataTransfer.getData("text/plain"));
  if (link) openSave(link);
});
window.__TAURI__.event?.listen("lock", lock);
window.__TAURI__.event?.listen("put-away", putAway);
// Left alone for five minutes, the private collections close by themselves.
let away = null;
window.addEventListener("blur", () => (away = setTimeout(lock, 5 * 60 * 1000)));
$("search").addEventListener("input", (event) => {
  state.query = event.target.value.trim();
  showCollections();
  showSaves(true);
});

document.addEventListener("pointerdown", (event) => {
  if (!$("menu").contains(event.target)) $("menu").hidden = true;
});
// The browser's own right-click menu has no place in the app (except in the search box, to paste).
document.addEventListener("contextmenu", (event) => {
  if (event.target !== $("search")) event.preventDefault();
});

document.addEventListener("keydown", (event) => {
  const typing = event.target === $("search");
  if (event.ctrlKey && !event.altKey && event.key.toLowerCase() === "k") {
    event.preventDefault();
    togglePalette();
  } else if ($("palette").open) {
    return;
  } else if (event.key === "F5") {
    event.preventDefault();
    sync();
  } else if (event.ctrlKey && event.key.toLowerCase() === "f") {
    event.preventDefault();
    $("search").focus();
    $("search").select();
  } else if (event.ctrlKey && event.key.toLowerCase() === "n") {
    event.preventDefault();
    openSave();
  } else if (event.key === "Escape") {
    $("menu").hidden = true;
  } else if (document.querySelector("dialog[open]")) {
    return;
  } else if (event.ctrlKey && event.key.toLowerCase() === "c" && !typing && !String(getSelection())) {
    const item = state.library.items.find((i) => i.id === state.item);
    if (item?.url) copy(item.url);
  } else if (event.key === "Enter" && event.target.classList.contains("card")) {
    event.preventDefault();
    openLink(state.library.items.find((i) => i.id === event.target.dataset.id) ?? {});
  } else if (event.key.startsWith("Arrow") && !typing) {
    const cards = [...document.querySelectorAll(".card")];
    if (!cards.length) return;
    event.preventDefault();
    const columns = cards.filter((card) => card.offsetTop === cards[0].offsetTop).length;
    const step = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -columns, ArrowDown: columns }[event.key];
    const at = cards.findIndex((card) => card.dataset.id === state.item);
    const next = cards[at < 0 ? 0 : Math.max(0, Math.min(cards.length - 1, at + step))];
    next.focus();
    next.scrollIntoView({ block: "nearest" });
    select(next.dataset.id);
  }
});

window.addEventListener("focus", () => {
  clearTimeout(away);
  checkHello();
  if (Date.now() - state.lastSync > 60 * 1000) sync();
});
setInterval(sync, SYNC_EVERY);

async function start() {
  show();
  setTrayTexts();
  applyShortcut().then((ok) => (state.shortcutTaken = !ok));
  state.account = await invoke("sign_in_state");
  if (state.account === "connected") takeLibrary(await cached());
  show();
  // False when this page was opened only to set things up, with the app near the clock.
  if (!(await invoke("main_ready"))) {
    await sync();
    return invoke("rest");
  }
  await checkHello();
  // Once a day at most, and without waiting for it.
  if (checkIsDue(Date.now(), Number(saved("updateChecked")))) checkUpdate();
  await sync();
  if (unfilled()) await fill();
}
start();
