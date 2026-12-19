// Google Drive's hidden app folder (appDataFolder), through the REST API.
// The sign-in is Chrome's own (chrome.identity), which keeps the token and renews it.

const API = "https://www.googleapis.com/drive/v3";
const UPLOAD = "https://www.googleapis.com/upload/drive/v3";

export class DriveError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

/** A token for the signed-in account. With [interactive] Chrome may ask the user to choose an account and agree. */
export function getToken(interactive = false) {
  return new Promise((resolve, reject) => {
    chrome.identity.getAuthToken({ interactive }, (token) => {
      const problem = chrome.runtime.lastError;
      if (problem || !token) reject(new DriveError(401, problem?.message || "No token"));
      else resolve(token);
    });
  });
}

export const dropToken = (token) => new Promise((resolve) => chrome.identity.removeCachedAuthToken({ token }, resolve));

/** One authorised call. A token that has expired is replaced once, then the call is repeated (as the Android app does). */
async function call(url, init = {}, interactive = false) {
  let token = await getToken(interactive);
  const send = (t) => fetch(url, { ...init, headers: { ...init.headers, Authorization: `Bearer ${t}` } });
  let response = await send(token);
  if (response.status === 401) {
    await dropToken(token);
    token = await getToken(interactive);
    response = await send(token);
  }
  if (!response.ok) throw new DriveError(response.status, (await response.text()).slice(0, 300) || `HTTP ${response.status}`);
  return response;
}

/** The e-mail of the signed-in account. */
export async function accountEmail() {
  const response = await call(`${API}/about?fields=user(emailAddress,displayName)`);
  const { user } = await response.json();
  return user?.emailAddress || user?.displayName || null;
}

/** Every file in the hidden folder: { id, name, size, appProperties }. */
export async function listAll() {
  const files = [];
  let page = "";
  do {
    const query = "?spaces=appDataFolder&pageSize=1000&fields=nextPageToken,files(id,name,size,appProperties)" + (page ? `&pageToken=${encodeURIComponent(page)}` : "");
    const json = await (await call(API + "/files" + query)).json();
    files.push(...(json.files || []));
    page = json.nextPageToken || "";
  } while (page);
  return files;
}

export async function downloadJson(id) {
  return (await call(`${API}/files/${id}?alt=media`)).json();
}

/** Creates the file, or replaces the content of [existingId]. */
export async function upload({ name, body, mime, props = {}, existingId = null }) {
  const meta = { name, appProperties: props };
  if (!existingId) meta.parents = ["appDataFolder"];
  const boundary = "mindme" + crypto.randomUUID().replaceAll("-", "");
  const form = new Blob([
    `--${boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${JSON.stringify(meta)}\r\n`,
    `--${boundary}\r\nContent-Type: ${mime}\r\n\r\n`,
    body,
    `\r\n--${boundary}--`,
  ]);
  const url = existingId ? `${UPLOAD}/files/${existingId}?uploadType=multipart&fields=id` : `${UPLOAD}/files?uploadType=multipart&fields=id`;
  const response = await call(url, {
    method: existingId ? "PATCH" : "POST",
    headers: { "Content-Type": `multipart/related; boundary=${boundary}` },
    body: form,
  });
  return (await response.json()).id;
}
