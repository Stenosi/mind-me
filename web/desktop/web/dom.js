// What both windows use to draw: elements, icons, colours and the words of a save.
import { ICONS } from "./icons.js";
import { fileGroup, hostOf } from "./library.js";

/** An element; text is only ever set as text, never read as HTML. */
export function el(tag, attributes = {}, ...children) {
  const element = document.createElement(tag);
  for (const [name, value] of Object.entries(attributes)) {
    if (name.startsWith("on")) element.addEventListener(name.slice(2), value);
    else if (name === "class") element.className = value;
    else if (value !== false && value != null) element.setAttribute(name, value === true ? "" : value);
  }
  element.append(...children.filter((child) => child !== null && child !== undefined && child !== false));
  return element;
}

export function icon(name, className = "") {
  const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("aria-hidden", "true");
  if (className) svg.setAttribute("class", className);
  const path = document.createElementNS("http://www.w3.org/2000/svg", "path");
  path.setAttribute("d", ICONS[name].d);
  if (ICONS[name].evenOdd) path.setAttribute("fill-rule", "evenodd");
  svg.append(path);
  return svg;
}

export const cssColor = (argb) => `#${(argb >>> 0).toString(16).padStart(8, "0").slice(2)}`;
/** Icons on a dark colour are white, on a light one near black (as onCollectionColor in the app). */
export function inkOn(argb) {
  const channel = (v) => ((v /= 255) <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4);
  const y = 0.2126 * channel((argb >>> 16) & 255) + 0.7152 * channel((argb >>> 8) & 255) + 0.0722 * channel(argb & 255);
  return 116 * (y > 0.008856 ? Math.cbrt(y) : 7.787 * y + 16 / 116) - 16 < 60 ? "#ffffff" : "#111111";
}

/** The icon of each family of files; the others take the one of their kind. */
const GROUP_ICONS = { spreadsheet: "spreadsheet", presentation: "presentation", archive: "archive", model: "model", ebook: "ebook", code: "code", font: "font", design: "design", calendar: "calendar", contact: "contact", app: "app" };

export const KIND_ICONS = { LINK: "link", IMAGE: "image", VIDEO: "video", PDF: "document", DOCUMENT: "document", AUDIO: "audio", TEXT: "text", FILE: "file" };
export const titleOf = (item) => item.title || item.url || item.description || "";
export const sourceOf = (item) => item.siteName || hostOf(item.url) || (item.kind === "TEXT" ? "" : (item.mime ?? ""));

/** What stands in for the picture of a save: its family of file, or its kind. */
export const iconNameOf = (item, name) => GROUP_ICONS[fileGroup(item, name)] ?? KIND_ICONS[item.kind] ?? "file";
