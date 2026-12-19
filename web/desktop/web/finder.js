// The list under a search box, used by the small window and by Ctrl+K inside the app.
import { KIND_ICONS, cssColor, el, icon, inkOn, sourceOf, titleOf } from "./dom.js";
import { findEverything } from "./library.js";
import { places, settle } from "./motion.js";
import { iconElement } from "./shared/svg.js";

/** [use] receives what was chosen ({item} or {collection}) and the key press or click that chose it. */
export function finder({ input, list, library, words, collections = false, use }) {
  let found = [];
  let chosen = 0;

  function row(result, index) {
    const { item, collection = library().collections.find((c) => c.id === item.collectionId) } = result;
    const tile = el("span", { class: "tile" }, item ? icon(KIND_ICONS[item.kind] ?? "file") : iconElement(collection.icon));
    tile.style.background = collection ? cssColor(collection.color) : "var(--surface-muted)";
    if (collection) tile.style.color = inkOn(collection.color);
    const title = item ? titleOf(item) : collection.name;
    const under = item ? [sourceOf(item), collection?.name ?? words()("unsorted")].filter(Boolean).join(" · ") : `${words()("collection")} · ${collection.count}`;
    return el(
      "button",
      { class: "row", "data-key": item?.id ?? collection.id, type: "button", role: "option", tabindex: "-1", "aria-selected": String(index === chosen), onclick: (event) => use(result, event) },
      tile,
      el("span", { class: "words" }, el("strong", {}, title), el("span", {}, under)),
    );
  }

  function show(moving = false) {
    const before = moving ? places(list) : null;
    found = findEverything(library(), input.value.trim(), collections);
    chosen = Math.max(0, Math.min(chosen, found.length - 1));
    const empty = library().items.length ? "no_results" : "quick_connect";
    list.replaceChildren(...(found.length ? found.map(row) : [el("p", { class: "muted" }, words()(empty))]));
    if (moving) settle(list, before);
  }

  function choose(index) {
    chosen = (index + found.length) % found.length;
    const rows = [...list.querySelectorAll(".row:not(.ghost)")];
    rows.forEach((child, i) => child.setAttribute("aria-selected", String(i === chosen)));
    rows[chosen].scrollIntoView({ block: "nearest" });
  }

  input.addEventListener("input", () => {
    chosen = 0;
    list.scrollTop = 0;
    show(true);
  });
  input.addEventListener("keydown", (event) => {
    if (!found.length) return;
    if (event.key === "ArrowDown" || event.key === "ArrowUp") choose(chosen + (event.key === "ArrowDown" ? 1 : -1));
    else if (event.key === "Enter") use(found[chosen], event);
    else return;
    event.preventDefault();
  });

  return {
    /** Starts again with an empty search. */
    reset() {
      input.value = "";
      chosen = 0;
      show();
      list.scrollTop = 0;
    },
    chosen: () => found[chosen],
    /** The same search on a library that changed meanwhile. */
    again: () => show(true),
  };
}
