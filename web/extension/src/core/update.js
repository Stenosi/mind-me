// Chrome does not update an extension loaded from a folder. This notices that its files on the computer are no longer the
// ones it is running, so the window can offer to reload it.
//
// Only the files whose changes need a reload count: the manifest and the background page with everything it imports.
// Chrome reads the other pages again each time they open.

const KEY = "loadedFiles";
const ENTRY = "src/background.js";
const IMPORT = /^\s*(?:import|export)\b[^"';]*?\bfrom\s*["'](\.[^"']+)["']|^\s*import\s*["'](\.[^"']+)["']/gm;

/** A file of the extension as it is on the disk now. */
async function readFile(path) {
  const answer = await fetch(chrome.runtime.getURL(path), { cache: "no-store" });
  if (!answer.ok) throw new Error(path);
  return answer.text();
}

/** One short text standing for the content of all those files. */
export async function fingerprint(read = readFile) {
  const files = new Map();
  const waiting = ["manifest.json", ENTRY];
  while (waiting.length) {
    const path = waiting.pop();
    if (files.has(path)) continue;
    const text = (await read(path)).replaceAll("\r\n", "\n");
    files.set(path, text);
    if (!path.endsWith(".js")) continue;
    for (const found of text.matchAll(IMPORT)) waiting.push(new URL(found[1] ?? found[2], "file:///" + path).pathname.slice(1));
  }
  const all = JSON.stringify([...files].sort(([a], [b]) => (a < b ? -1 : 1)));
  const hash = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(all));
  return Array.from(new Uint8Array(hash), (byte) => byte.toString(16).padStart(2, "0")).join("");
}

/**
 * Notes which files are running, once: Chrome empties the session storage when it reloads the extension and when it
 * starts, which are the moments the files are read again.
 */
export async function rememberLoadedFiles(read) {
  const { [KEY]: known } = await chrome.storage.session.get(KEY);
  if (!known) await chrome.storage.session.set({ [KEY]: await fingerprint(read) });
}

/** True when the files on the computer have changed since the extension was loaded. */
export async function filesChanged(read) {
  try {
    const { [KEY]: known } = await chrome.storage.session.get(KEY);
    if (!known) {
      await rememberLoadedFiles(read);
      return false;
    }
    return (await fingerprint(read)) !== known;
  } catch {
    return false; // a file that cannot be read just now is no reason to ask for anything
  }
}

/** Shows [notice] when there is something to reload; its button reloads the extension. */
export async function offerReload(notice) {
  notice.querySelector("button").addEventListener("click", () => chrome.runtime.reload());
  notice.hidden = !(await filesChanged());
}
