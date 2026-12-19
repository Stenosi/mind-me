// What the extension remembers, in chrome.storage.local.
//
//   deviceId     who made a change (the same idea as the Android app's device id)
//   clock        the last logical clock value handed out
//   connected    true once the user has connected Google Drive
//   account      the e-mail of that account, for showing it
//   collections  the collections read from Drive: { id: collection }
//   outbox       saves not yet sent: [{ id, record, pushed, previewUrl, previewState, tries }]
//   lastSync     when the last synchronisation finished (ms), lastError, needsSignIn
//   language     "auto" | "en" | "it"          theme   "system" | "light" | "dark"

export const get = async (key, fallback) => (await chrome.storage.local.get({ [key]: fallback }))[key];
export const set = (values) => chrome.storage.local.set(values);

// Every change to a stored list goes through one queue, so two saves (or a save and a sync) never overwrite each other.
let queue = Promise.resolve();

/** Reads [key], applies [change] to the value and stores the result. Returns the new value. */
export function mutate(key, fallback, change) {
  const run = async () => {
    const next = change(await get(key, fallback));
    await set({ [key]: next });
    return next;
  };
  const result = queue.then(run, run);
  queue = result.catch(() => {});
  return result;
}

export async function deviceId() {
  const existing = await get("deviceId", null);
  if (existing) return existing;
  const created = crypto.randomUUID();
  await set({ deviceId: created });
  return created;
}

/**
 * The next logical clock value: the computer's time in milliseconds, or one more than the last value if that is not later.
 * It always goes up, so two changes from this device are never mixed up (see the Android app's SyncTracker).
 */
export async function nextClock(seenAtLeast = 0) {
  const next = await mutate("clock", 0, (last) => Math.max(Date.now(), last + 1, seenAtLeast + 1));
  return next;
}
