// Development only: a fake `window.__TAURI__` and a fake Drive folder (in memory, reset by every reload).
(() => {
  const q = new URLSearchParams(location.search);
  // every load starts from the same fake folder: nothing is kept from the last one
  if (!q.get("keep")) { localStorage.clear(); indexedDB.deleteDatabase("mindme"); }
  if (q.get("lang")) localStorage.setItem("language", q.get("lang"));
  if (q.get("theme")) localStorage.setItem("theme", q.get("theme")); else localStorage.removeItem("theme");
  const clock = 1_700_000_000_000;
  const rec = (entity, key, fields) => ({ v: 1, entity, key, deleted: false, rev: clock, device: "phone", fieldRevs: Object.fromEntries(Object.keys(fields).map((f) => [f, clock])), fields });
  const argb = (rgb) => (0xff000000 | rgb) | 0;
  const files = new Map(); // name -> { id, record, size }
  let counter = 0;
  const put = (name, record, size = 0) => files.set(name, { id: `F${++counter}`, record, size });
  const collections = [
    ["work", "Lavoro", 0x4a90e2, "briefcase", false, true], ["music", "Musica", 0xff5c8a, "headphones", false, false],
    ["recipes", "Ricette", 0x5dba40, "restaurant", false, false], ["secret", "Segreti", 0x24272d, "cloud", true, false],
  ];
  for (const [id, name, color, icon, isPrivate, isPinned] of collections) {
    put(`c_${id}.json`, rec("collection", id, { id, name, color: argb(color), icon, parentId: null, isPinned, isPrivate, isSystem: false, sortOrder: 0, createdAt: clock }));
  }
  const items = [
    ["a", "work", "LINK", "Guida ai fogli di stile", "https://css-tricks.example/guide", null, 8, "CSS Tricks"],
    ["b", "work", "LINK", "Appunti di Rust", "https://rust.example/book", null, 6, "Rust"],
    ["c", "work", "FILE", "bilancio-2026.xlsx", null, "application/vnd.ms-excel", 7, null],
    ["d", "work", "FILE", "archivio-foto.zip", null, "application/zip", 5, null],
    ["e", "work", "FILE", "romanzo.epub", null, "application/epub+zip", 4, null],
    ["f", "music", "FILE", "logo.svg", null, "image/svg+xml", 3, null],
    ["g", "music", "FILE", "installer.apk", null, "application/vnd.android.package-archive", 2, null],
    ["h", "recipes", "LINK", "Focaccia genovese", "https://cucina.example/focaccia", null, 9, "Cucina"],
    ["s", "secret", "LINK", "Segreto", "https://segreto.example/x", null, 1, "Privato"],
  ];
  for (const [id, collectionId, kind, title, url, mime, hours, siteName] of items) {
    put(`i_${id}.json`, rec("item", id, { id, kind, url, mime, title, description: null, notes: id === "a" ? "Da rileggere con calma." : null, siteName, collectionId, isPinned: id === "b", pinnedAt: id === "b" ? clock : null, createdAt: clock - hours * 3_600_000, updatedAt: clock, durationMs: null, thumbnailUrl: null, author: null }));
  }
  // many=N: a long library, to look at scrolling and the order of a lot of saves
  for (let n = 0; n < Number(q.get("many") ?? 0); n++) {
    const id = `m${n}`, c = ["work", "music", "recipes"][n % 3], title = `${String.fromCharCode(97 + ((n * 7) % 26))}-salvataggio ${n}`;
    put(`i_${id}.json`, rec("item", id, { id, kind: "LINK", url: `https://sito${n % 9}.example/${n}`, mime: null, title, description: null, notes: null, siteName: `Sito ${n % 9}`, collectionId: c, isPinned: false, pinnedAt: null, createdAt: clock - n * 3_600_000, updatedAt: clock, durationMs: null, thumbnailUrl: null, author: null }));
  }
  put("t_t1.json", rec("tag", "t1", { id: "t1", name: "design", color: null }));
  put("t_t2.json", rec("tag", "t2", { id: "t2", name: "da leggere", color: null }));
  put("t_t3.json", rec("tag", "t3", { id: "t3", name: "nascosto", color: null }));
  for (const [item, tag] of [["a", "t1"], ["a", "t2"], ["b", "t2"], ["h", "t2"], ["s", "t3"]]) put(`l_${item}_${tag}.json`, rec("item_tag", `${item}|${tag}`, { exists: true }));
  const log = (window.__drive = { sent: [] });
  // update=new|none|fail|offline: what the list of releases says, and whether installing works
  const base = "https://github.com/Stenosi/mind-me/releases/download";
  const release = (tag, name, extra = {}) => ({ tag_name: tag, name: tag, draft: false, prerelease: false, html_url: `https://github.com/Stenosi/mind-me/releases/tag/${tag}`, body: "", assets: [{ name, browser_download_url: `${base}/${tag}/${name}`, digest: "sha256:" + "a".repeat(64) }], ...extra });
  const releases = q.get("update") === "none" ? [release("v0.12.2", "MindMe-v0.12.2.apk"), release("windows-v0.2.2", "MindMe-Windows-windows-v0.2.2-setup.exe")] : [release("v0.12.3", "MindMe-v0.12.3.apk"), release("windows-v0.2.3", "MindMe-Windows-windows-v0.2.3-setup.exe"), release("windows-v0.2.2", "MindMe-Windows-windows-v0.2.2-setup.exe")];
  const listeners = new Map();
  const emit = (name, payload) => (listeners.get(name) ?? []).forEach((fn) => fn({ payload }));
  const byId = (id) => [...files.entries()].find(([, f]) => f.id === id);
  const handlers = {
    sign_in_state: () => "connected", main_ready: () => true, hello_ready: () => true, hello_unlock: () => true,
    set_tray_texts: () => null, set_search_shortcut: () => true, rest: () => null, drive_space: () => ({ usage: "3000000000", limit: "15000000000" }),
    drive_list: () => [...files.entries()].map(([name, f]) => ({ id: f.id, name, rev: String(f.record?.rev ?? 0), size: f.size })),
    drive_record: ({ id }) => structuredClone(byId(id)[1].record),
    drive_create: ({ name, record }) => { files.set(name, { id: `F${++counter}`, record: structuredClone(record), size: 0 }); log.sent.push(["create", name, structuredClone(record)]); return null; },
    drive_update: ({ name, record }) => { files.get(name).record = structuredClone(record); log.sent.push(["update", name, structuredClone(record)]); return null; },
    "plugin:autostart|is_enabled": () => false,
    update_releases: () => { if (q.get("update") === "offline") throw new Error("offline"); return releases; },
    update_install: async (args) => {
      log.installed = args;
      for (const n of [10, 40, 75, 100]) { emit("update-progress", n); await new Promise((r) => setTimeout(r, 250)); }
      if (q.get("update") === "fail") throw new Error("checksum");
    },
    open_link: ({ address }) => { log.opened = address; },
    page_read: () => { throw new Error("offline"); },
    drive_picture: () => { throw new Error("none"); },
  };
  window.__TAURI__ = {
    core: { invoke: async (command, args) => { const handler = handlers[command]; if (!handler) throw new Error(`no ${command}`); return handler(args ?? {}); } },
    window: { getCurrentWindow: () => ({ setTheme() {} }) },
    app: { getVersion: async () => "0.2.2" },
    event: { listen: async (name, fn) => { listeners.set(name, [...(listeners.get(name) ?? []), fn]); return () => listeners.set(name, (listeners.get(name) ?? []).filter((f) => f !== fn)); } },
  };
})();
