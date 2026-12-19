// "You already have this": finds the collections where a link is already saved.
import { UNSORTED_ID } from "./records.js";
import { cleanUrl } from "./util.js";

/** The same page gives the same key, whatever the protocol, "www.", the final slash or the tracking in its address. */
export function pageKey(raw) {
  try {
    const url = new URL(cleanUrl(raw));
    if (url.protocol !== "http:" && url.protocol !== "https:") return null;
    return url.host.replace(/^www\./, "") + url.pathname.replace(/\/+$/, "") + url.search + url.hash;
  } catch {
    return null;
  }
}

/**
 * The ids of the collections that already hold one of [urls], each once. Private collections are left out: the window
 * opens over any page, and what is private must not show up there (the phone leaves it out of its search too).
 */
export function savedIn(urls, { itemIndex = {}, outbox = [], collections = {} }) {
  const wanted = new Set(urls.map(pageKey).filter(Boolean));
  if (!wanted.size) return [];
  const places = [
    ...Object.values(itemIndex).map((entry) => [entry.u, entry.c]),
    // Saved here and not sent yet.
    ...outbox.filter((e) => e.record?.fields?.kind === "LINK").map((e) => [e.record.fields.url, e.record.fields.collectionId]),
  ];
  const found = new Set();
  for (const [url, id] of places) {
    if (!url || !wanted.has(pageKey(url))) continue;
    if (id === UNSORTED_ID || (collections[id] && !collections[id].isPrivate)) found.add(id);
  }
  return [...found];
}
