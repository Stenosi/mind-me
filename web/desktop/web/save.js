// A link saved on this computer: written the way the extension writes it, which the phone already reads.
import { draftFromText } from "./shared/core/draft.js";
import { UNSORTED_ID, buildItemRecord, itemFileName } from "./shared/core/records.js";
import { cleanUrl } from "./shared/core/util.js";

/** The address in a pasted or dropped text, without tracking parts, or null when it is not a web address. */
export function linkIn(text) {
  const draft = draftFromText(text);
  return draft ? cleanUrl(draft.url) : null;
}

/**
 * { name, record } of a new save, or null for something that is not a link. With no title the address stands in: the
 * phone then looks for the real title and picture.
 */
export function newSave({ link, title, notes, collectionId }, { id, device, clock, now }) {
  const url = linkIn(link);
  if (!url) return null;
  const draft = { ...draftFromText(url), title: title?.trim() || url, notes: notes?.trim() || null };
  return { name: itemFileName(id), record: buildItemRecord(draft, { id, collectionId: collectionId || UNSORTED_ID, device, clock, now }) };
}

/** Who makes the changes, and a clock that only goes up (as in the phone's and the extension's synchronisation). */
export function stamp(storage, now = Date.now(), seen = 0) {
  const device = storage.getItem("deviceId") ?? crypto.randomUUID();
  // [seen]: the clock of the record about to be changed, which another device may have set ahead of this PC's time.
  const clock = Math.max(now, Number(storage.getItem("clock") ?? 0) + 1, seen + 1);
  storage.setItem("deviceId", device);
  storage.setItem("clock", String(clock));
  return { id: crypto.randomUUID(), device, clock, now };
}
