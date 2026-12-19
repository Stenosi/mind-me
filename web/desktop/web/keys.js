// The keys of the global shortcut: read from a key press, and written for people.
const MODIFIERS = ["Control", "Alt", "Shift", "Super"];
const NAMES = { Control: "Ctrl", Super: "Win" };
const KEY = /^(Key[A-Z]|Digit\d|Numpad\d|F([1-9]|1\d|2[0-4])|Space|Enter|Insert|Delete|Home|End|PageUp|PageDown|Arrow(Up|Down|Left|Right))$/;

/** "Control+Alt+KeyK" from a key press, or null while it is not a usable shortcut: Ctrl, Alt or Win is needed. */
export function shortcutFrom(event) {
  if (!KEY.test(event.code) || !(event.ctrlKey || event.altKey || event.metaKey)) return null;
  const held = [event.ctrlKey, event.altKey, event.shiftKey, event.metaKey];
  return [...MODIFIERS.filter((_, i) => held[i]), event.code].join("+");
}

export const shortcutLabel = (keys) => keys.split("+").map((part) => NAMES[part] ?? part.replace(/^(Key|Digit|Arrow)/, "")).join("+");
