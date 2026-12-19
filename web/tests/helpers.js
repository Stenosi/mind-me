// A tiny stand-in for the parts of Chrome and Google Drive that the extension uses, so the logic can be tested
// without a browser.

export function installFakeChrome() {
  const local = {};
  const session = {};
  const area = (store) => ({
    async get(defaults = {}) {
      const out = {};
      for (const [key, fallback] of Object.entries(defaults)) out[key] = key in store ? structuredClone(store[key]) : fallback;
      return out;
    },
    async set(values) {
      for (const [key, value] of Object.entries(values)) store[key] = structuredClone(value);
    },
    async remove(key) { delete store[key]; },
  });
  globalThis.chrome = {
    storage: { local: area(local), session: area(session), onChanged: { addListener() {} } },
    identity: {
      getAuthToken(_options, callback) { callback("test-token"); },
      removeCachedAuthToken(_details, callback) { callback?.(); },
    },
    runtime: { lastError: undefined },
    i18n: { getUILanguage: () => "en-US" },
  };
  return { local, session };
}

/** An in-memory hidden Drive folder behind a fake fetch. Returns the folder and the log of requests. */
export function installFakeDrive(initial = []) {
  const files = new Map(); // id -> { id, name, appProperties, body }
  const log = [];
  let counter = 0;
  for (const f of initial) files.set(f.id, { appProperties: {}, ...f });

  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input));
    log.push(`${init.method || "GET"} ${url.pathname}${url.search.slice(0, 40)}`);
    const json = (data, status = 200) => new Response(JSON.stringify(data), { status, headers: { "Content-Type": "application/json" } });
    if (url.hostname !== "www.googleapis.com") return new Response("not found", { status: 404 }); // a preview picture address
    if (init.headers?.Authorization !== "Bearer test-token") return json({ error: "no auth" }, 401);

    if (url.pathname === "/drive/v3/files" && !init.method) {
      return json({ files: [...files.values()].map(({ id, name, appProperties }) => ({ id, name, appProperties })) });
    }
    const download = /^\/drive\/v3\/files\/([^/]+)$/.exec(url.pathname);
    if (download && url.searchParams.get("alt") === "media") {
      const file = files.get(download[1]);
      return file ? new Response(file.body, { status: 200 }) : json({}, 404);
    }
    if (url.pathname.startsWith("/upload/drive/v3/files")) {
      const text = await new Response(init.body).text();
      const match = /Content-Type: application\/json; charset=UTF-8\r\n\r\n(\{.*?\})\r\n--/s.exec(text);
      const meta = JSON.parse(match[1]);
      const content = text.split(/\r\n\r\n/).slice(2).join("\r\n\r\n").replace(/\r\n--mindme\w+--$/, "");
      const existing = /\/files\/([^/?]+)/.exec(url.pathname)?.[1];
      const id = existing || `file${++counter}`;
      files.set(id, { id, name: meta.name ?? files.get(id)?.name, appProperties: meta.appProperties ?? {}, parents: meta.parents, body: content });
      return json({ id });
    }
    return json({}, 404);
  };
  return { files, log };
}
