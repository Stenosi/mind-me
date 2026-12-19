// Small SVG helpers: the icons of the Android app (icons.js) and its flags.
import { ICONS } from "./icons.js";

const NS = "http://www.w3.org/2000/svg";

function svg(tag, attributes = {}, children = []) {
  const element = document.createElementNS(NS, tag);
  for (const [name, value] of Object.entries(attributes)) element.setAttribute(name, String(value));
  element.append(...children);
  return element;
}

/** The icon stored under [key] in a collection. An unknown key shows the folder, like the Android app does. */
export function iconElement(key) {
  const icon = ICONS[key] ?? ICONS.folder;
  const path = svg("path", { d: icon.d, ...(icon.evenOdd ? { "fill-rule": "evenodd" } : {}) });
  return svg("svg", { viewBox: icon.view, "aria-hidden": "true" }, [path]);
}

/** Puts the icon named in every data-icon attribute of [root] into its element. */
export function applyIcons(root = document) {
  for (const holder of root.querySelectorAll("[data-icon]")) holder.replaceChildren(iconElement(holder.dataset.icon));
}

// ---------------------------------------------------------------- flags
// The same simplified flags the app draws in code (ui/components/Flags.kt), on a 150 x 100 board (3:2).

const BLUE = "#1B3A8C";
const RED = "#D8283C";
const GREEN = "#009246";
const WHITE = "#FFFFFF";
const rect = (x, y, width, height, fill) => svg("rect", { x, y, width, height, fill });
const line = (x1, y1, x2, y2, stroke, width) => svg("line", { x1, y1, x2, y2, stroke, "stroke-width": width });

function unitedKingdom() {
  const w = 150, h = 100;
  const diagonalWhite = h * 0.22, diagonalRed = h * 0.09, crossWhite = h * 0.37, crossRed = h * 0.23;
  return [
    rect(0, 0, w, h, BLUE),
    line(0, 0, w, h, WHITE, diagonalWhite), line(w, 0, 0, h, WHITE, diagonalWhite),
    line(0, 0, w, h, RED, diagonalRed), line(w, 0, 0, h, RED, diagonalRed),
    rect((w - crossWhite) / 2, 0, crossWhite, h, WHITE), rect(0, (h - crossWhite) / 2, w, crossWhite, WHITE),
    rect((w - crossRed) / 2, 0, crossRed, h, RED), rect(0, (h - crossRed) / 2, w, crossRed, RED),
  ];
}

function unitedStates() {
  const w = 150, h = 100, stripe = h / 7;
  const parts = [rect(0, 0, w, h, WHITE)];
  for (let i = 0; i < 7; i += 2) parts.push(rect(0, i * stripe, w, stripe + 0.5, RED));
  const cantonW = w * 0.45, cantonH = stripe * 4;
  parts.push(rect(0, 0, cantonW, cantonH, BLUE));
  for (let row = 0; row < 4; row++) {
    const cols = row % 2 === 0 ? 4 : 3;
    const inset = row % 2 === 0 ? cantonW * 0.12 : cantonW * 0.24;
    const step = (cantonW * 0.76) / 3;
    for (let col = 0; col < cols; col++) {
      parts.push(svg("circle", { cx: inset + col * step, cy: (cantonH * (row + 0.7)) / 4.4, r: h * 0.03, fill: WHITE }));
    }
  }
  return parts;
}

function italy() {
  const third = 150 / 3;
  return [rect(0, 0, third + 0.5, 100, GREEN), rect(third, 0, third + 0.5, 100, WHITE), rect(third * 2, 0, third + 0.5, 100, RED)];
}

const FLAGS = { uk: unitedKingdom, us: unitedStates, it: italy };

/** A flag ("uk", "us" or "it") inside a box with the app's border and slightly rounded corners. */
export function flagElement(code) {
  const holder = document.createElement("span");
  holder.className = "flag";
  holder.append(svg("svg", { viewBox: "0 0 150 100", preserveAspectRatio: "none", "aria-hidden": "true" }, FLAGS[code]()));
  return holder;
}
