// Development only: a fake `chrome` for looking at the pages in a normal tab. The scenario comes from the address:
//   mode=manual|tab|image|selection|bad   lang=en|it   theme=system|light|dark   collections=N   connected=0|1
(() => {
  const q = new URLSearchParams(location.search);
  const count = Number(q.get("collections") ?? 12);
  const icons = ["headphones", "film", "cart", "idea", "deployed_code", "game", "travel", "book", "camera", "palette", "briefcase", "unknown_key"];
  const colors = [-11779, -43638, -5013505, -11890206, -16725593, -10699200, -5054390, -34278, -855310, -3618616, -8743504, -2983745];
  const names = ["Music", "Greenbubble", "Movies & TV series", "Tech", "3D", "Recipes with a really long name that must be cut", "Travel", "Games", "Books", "Podcasts", "Design", "Work"];
  const collections = {};
  for (let i = 0; i < count; i++) {
    collections["c" + i] = { id: "c" + i, name: names[i % names.length] + (i >= names.length ? " " + i : ""), color: colors[i % colors.length], icon: icons[i % icons.length], parentId: null, isPinned: false, sortOrder: 0, createdAt: 1000 + i, rev: 1, device: "phone" };
  }
  const local = {
    language: q.get("lang") ?? "auto",
    theme: q.get("theme") ?? "system",
    connected: q.get("connected") !== "0",
    account: "me@example.com",
    collections: q.get("connected") === "0" ? {} : collections,
    outbox: q.get("pending") ? [{ id: "x", pushed: false }] : [],
    lastSync: Date.now() - 60000,
  };
  // saves that miss their info, and the state of a recovery run: missing=N  recovery=running|done|blocked
  const missing = Number(q.get("missing") ?? 7);
  local.itemIndex = {};
  for (let i = 0; i < missing; i++) local.itemIndex["m" + i] = { c: "c0", t: 1000 + i, rev: 1, u: "https://www.instagram.com/reel/" + i + "/", ti: true, th: false };
  // saved=1: the page of the tab is already in the first and third collection
  if (q.get("saved")) for (const c of ["c0", "c2"]) local.itemIndex["s" + c] = { c, t: 1, rev: 1, u: "https://example.com/articles/a-long-article-title", ti: false, th: true };
  local.previewIds = [];
  const state = q.get("recovery");
  if (state === "running") local.recovery = { running: true, startedAt: Date.now(), total: 5, current: 2 };
  if (state === "done") local.recovery = { running: false, startedAt: Date.now() - 60000, finishedAt: Date.now(), total: 5, ok: 4, empty: 1, stopped: null };
  if (state === "blocked") local.recovery = { running: false, startedAt: Date.now() - 60000, finishedAt: Date.now(), total: 5, ok: 2, empty: 0, stopped: "blocked" };
  const mode = q.get("mode") ?? "manual";
  const session = {};
  if (mode !== "manual") {
    session.intent = {
      mode: mode === "bad" ? "tab" : mode,
      tabId: mode === "bad" ? 2 : 1,
      info: { srcUrl: "http://localhost:8765/dev/sample.svg", selectionText: "A selected sentence that is saved as a text note.\nWith a second line.", pageUrl: "https://example.com/article", linkUrl: "https://example.com/a-link?utm_source=x" },
      at: Date.now(),
    };
  }
  const area = (store) => ({
    async get(defaults = {}) {
      // like Chrome: a key name, a list of key names, or an object of defaults
      const entries = typeof defaults === "string" ? [[defaults, undefined]] : Array.isArray(defaults) ? defaults.map((k) => [k, undefined]) : Object.entries(defaults);
      const out = {};
      for (const [k, d] of entries) if (k in store) out[k] = store[k]; else if (d !== undefined) out[k] = d;
      return out;
    },
    async set(values) { Object.assign(store, values); },
    async remove(key) { delete store[key]; },
  });
  window.__sent = [];
  window.chrome = {
    storage: { local: area(local), session: area(session), onChanged: { addListener() {} } },
    tabs: {
      async get(id) {
        return id === 2 ? { id, url: "chrome://extensions", title: "Extensions" } : { id, url: "https://www.example.com/articles/a-long-article-title?utm_source=newsletter", title: "A long article title that goes on and on to see how the popup wraps it", favIconUrl: "" };
      },
      create(o) { console.log("tabs.create", o); },
    },
    scripting: {
      async executeScript() {
        return [{ result: { url: "https://www.example.com/articles/a-long-article-title", title: "A long article title that goes on and on to see how the popup wraps it", description: "Description", image: "http://localhost:8765/dev/sample.svg", siteName: "Example Magazine", author: null, favicon: null, isVideo: false } }];
      },
    },
    runtime: {
      async sendMessage(message) { window.__sent.push(message); return { ok: true }; },
      openOptionsPage() { console.log("openOptionsPage"); },
      lastError: undefined,
    },
    i18n: { getUILanguage: () => "en-US" },
    commands: { async getAll() { return [{ name: "save-page", shortcut: "Alt+Shift+S" }]; } },
    identity: { getAuthToken(_o, cb) { cb("fake"); }, removeCachedAuthToken(_o, cb) { cb?.(); }, clearAllCachedAuthTokens(cb) { cb?.(); } },
  };
})();
