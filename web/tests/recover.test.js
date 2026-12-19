import assert from "node:assert/strict";
import { beforeEach, test } from "node:test";
import { installFakeChrome, installFakeDrive } from "./helpers.js";
import {
  buildPatch, countMissing, decodeEntities, makeTitle, MAX_TRIES, parsePageInfo, pickCandidates, readMeta, recoverMissing,
  RECOVER_PER_RUN, TRY_GAP_MS,
} from "../extension/src/core/recover.js";
import { get, set } from "../extension/src/core/store.js";
import { isMissingTitle } from "../extension/src/core/util.js";

const REEL = "https://www.instagram.com/reel/AAA/";
const CAPTION = "NON MI RICONOSCO È DISCO D’ORO. L’ho scritta a 17 e a 18 l’ho cantata male e sguaiata davanti a un po’ di gente. Grazie a tutti voi, ci vediamo in tour ad aprile 🖤";

const reelHtml = (title = `@centomilacarie su Instagram : &quot;${CAPTION.replace(/’/g, "&#x2019;")}&quot;`) => `<!doctype html><html><head>
<title>Instagram</title>
<meta property="og:title" content="${title}">
<meta property="og:description" content="16K likes, 142 comments - centomilacarie su November 9, 2026: &quot;NON MI RICONOSCO È DISCO D&#x2019;ORO. L&#x2019;ho scritta a 17 e a 18 l&#x2019;ho cantata male e sguaiata davanti a un po&#x2019; di gente ma mai avrei pensato che ">
<meta property="og:image" content="https://instagram.ffco5-1.fna.fbcdn.net/v/t51.82787-15/858594030_n.jpg?stp=cmp1&amp;_nc_ht=x&amp;oh=00_abc&amp;oe=69123456">
<meta property="og:type" content="article"><meta property="og:site_name" content="Instagram">
</head><body></body></html>`;

test("entities and meta tags are read like a browser would", () => {
  assert.equal(decodeEntities("a &amp; b &quot;c&quot; &#x2019; &#8217; &unknown; &lt;"), 'a & b "c" ’ ’ &unknown; <');
  const meta = readMeta(`<meta property="og:title" content='Dog &amp; "cat"'><meta name="description" content="d"><meta property="og:title" content="second">`);
  assert.equal(meta["og:title"], 'Dog & "cat"'); // the first one wins
  assert.equal(meta.description, "d");
});

test("a signed-in Instagram reel gives title, caption, author, picture and the video mark", () => {
  const { status, info } = parsePageInfo(reelHtml(), REEL);
  assert.equal(status, "ok");
  assert.ok(info.title.startsWith("NON MI RICONOSCO È DISCO D’ORO."));
  assert.ok(info.title.length <= 101 && info.title.endsWith("…"), info.title);
  assert.equal(info.description, CAPTION); // the whole caption, not the cut and likes-filled description tag
  assert.equal(info.author, "@centomilacarie");
  assert.equal(info.siteName, "Instagram");
  assert.equal(info.isVideo, true);
  assert.equal(info.imageUrl, "https://instagram.ffco5-1.fna.fbcdn.net/v/t51.82787-15/858594030_n.jpg?stp=cmp1&_nc_ht=x&oh=00_abc&oe=69123456"); // "&" decoded, nothing cut
});

test("an English title and a short caption", () => {
  const { info } = parsePageInfo(reelHtml('@someone on Instagram: &quot;hello there&quot;'), "https://www.instagram.com/p/XYZ/");
  assert.deepEqual([info.title, info.description, info.author, info.isVideo], ["hello there", "hello there", "@someone", false]);
});

test("a sign-in page is recognised, and an empty page is not a block", () => {
  assert.deepEqual(parsePageInfo("<html><head><title>Instagram</title></head></html>", REEL), { status: "blocked" });
  assert.deepEqual(parsePageInfo("<html><head><title>Login • Instagram</title></head></html>", REEL), { status: "blocked" });
  assert.deepEqual(parsePageInfo('<meta property="og:title" content="Accedi a Instagram">', REEL), { status: "blocked" });
  assert.deepEqual(parsePageInfo("<html><body>nothing</body></html>", REEL), { status: "empty" });
});

test("an ordinary site is read from its tags, with the title tag as a fallback", () => {
  const html = `<title>Great article &amp; more</title><meta property="og:description" content="About things"><meta property="og:image" content="https://a.com/i.jpg"><meta property="og:site_name" content="A Magazine">`;
  const { info } = parsePageInfo(html, "https://a.com/post");
  assert.deepEqual(
    [info.title, info.description, info.imageUrl, info.siteName, info.author, info.isVideo],
    ["Great article & more", "About things", "https://a.com/i.jpg", "A Magazine", null, false],
  );
});

test("titles are cut at a whole word", () => {
  assert.equal(makeTitle("short"), "short");
  assert.equal(makeTitle("first line\nsecond"), "first line");
  const cut = makeTitle("word ".repeat(40), 100);
  assert.ok(cut.endsWith("word…") && cut.length <= 101, cut); // never in the middle of a word
});

test("which titles say nothing", () => {
  assert.equal(isMissingTitle(""), true);
  assert.equal(isMissingTitle("https://a.com/x", "https://a.com/x"), true);
  assert.equal(isMissingTitle("Instagram"), true);
  assert.equal(isMissingTitle("  Threads "), true);
  assert.equal(isMissingTitle("My own title", "https://a.com/x"), false);
});

// ---------------------------------------------------------------- which saves

const NOW = Date.UTC(2026, 10, 9, 12);
const entries = {
  igEmpty: { c: "c1", t: 300, rev: 1, u: REEL, ti: true, th: false },
  igOld: { c: "c1", t: 100, rev: 1, u: "https://www.instagram.com/p/OLD/", ti: true, th: false },
  siteNoPicture: { c: "c1", t: 500, rev: 1, u: "https://a.com/x", ti: false, th: false },
  complete: { c: "c1", t: 600, rev: 1, u: "https://a.com/y", ti: false, th: true },
  hasPreviewFile: { c: "c1", t: 700, rev: 1, u: "https://a.com/z", ti: false, th: false },
  aNote: { c: "c1", t: 800, rev: 1, u: null, ti: false, th: false },
  triedToday: { c: "c1", t: 900, rev: 1, u: REEL + "t", ti: true, th: false },
  triedThrice: { c: "c1", t: 950, rev: 1, u: REEL + "u", ti: true, th: false },
};
const log = { tries: { triedToday: { n: 1, last: NOW - 3600_000 }, triedThrice: { n: MAX_TRIES, last: NOW - 3 * TRY_GAP_MS } }, day: { d: "", n: 0 } };

test("picks the saves that miss their info: Instagram and Threads first, then the newest; skips the rest", () => {
  const picked = pickCandidates(entries, ["hasPreviewFile"], log, NOW);
  assert.deepEqual(picked.map((p) => p.id), ["igEmpty", "igOld", "siteNoPicture"]);
  assert.deepEqual(pickCandidates(entries, ["hasPreviewFile"], log, NOW, 2).map((p) => p.id), ["igEmpty", "igOld"]);
  assert.equal(countMissing(entries, ["hasPreviewFile"], log, NOW), 3);
  // a day later the save tried yesterday may be tried again; one tried three times never
  const later = pickCandidates(entries, ["hasPreviewFile"], log, NOW + TRY_GAP_MS).map((p) => p.id);
  assert.ok(later.includes("triedToday") && !later.includes("triedThrice"));
});

// ---------------------------------------------------------------- filling a save

const record = (fields, extra = {}) => ({
  v: 1, entity: "item", key: "k", deleted: false, rev: 1000, device: "phone",
  fieldRevs: { title: 1000, description: 1000, thumbnailUrl: 1000, author: 1000, siteName: 1000, mime: 1000, collectionId: 1000 },
  fields: { id: "k", kind: "LINK", url: REEL, title: "Instagram", description: null, thumbnailUrl: null, author: null, siteName: null, mime: null, collectionId: "c1", createdAt: 111, updatedAt: 222, ...fields },
  ...extra,
});
const info = { title: "A title", description: "A caption", imageUrl: "https://i/x.jpg", siteName: "Instagram", author: "@me", isVideo: true };

test("only empty or generic fields are filled, and only those get a new clock value", () => {
  const patched = buildPatch(record({}), info, { clock: 5000, device: "ext" });
  assert.deepEqual(
    [patched.fields.title, patched.fields.description, patched.fields.thumbnailUrl, patched.fields.author, patched.fields.mime],
    ["A title", "A caption", "https://i/x.jpg", "@me", "video/link"],
  );
  assert.deepEqual([patched.rev, patched.device, patched.fieldRevs.title, patched.fieldRevs.collectionId], [5000, "ext", 5000, 1000]);
  assert.deepEqual([patched.fields.createdAt, patched.fields.updatedAt], [111, 222]); // the dates are never touched
});

test("a title the user wrote, and a note, are left alone", () => {
  const mine = buildPatch(record({ title: "My own title", description: "mine", thumbnailUrl: "https://old", author: "@a", siteName: "S", mime: "video/link" }), info, { clock: 5000, device: "ext" });
  assert.equal(mine, null); // nothing empty: nothing to do
  const partly = buildPatch(record({ title: "My own title" }), info, { clock: 5000, device: "ext" });
  assert.equal(partly.fields.title, "My own title");
  assert.equal(partly.fieldRevs.title, 1000);
  assert.equal(partly.fields.thumbnailUrl, "https://i/x.jpg");
  assert.equal(buildPatch(record({ kind: "TEXT" }), info, { clock: 5000, device: "ext" }), null);
  assert.equal(buildPatch(record({}, { deleted: true }), info, { clock: 5000, device: "ext" }), null);
});

// ---------------------------------------------------------------- a whole run

let chromeState;
beforeEach(() => { chromeState = installFakeChrome(); });

const itemFile = (id, fields) => {
  const rec = record({ id, ...fields });
  return { id: `drive-${id}`, name: `i_${id}.json`, appProperties: { rev: "1000", device: "phone" }, body: JSON.stringify({ ...rec, key: id }) };
};

function setup(items, { fetchPage, now = NOW } = {}) {
  const drive = installFakeDrive(items);
  const fetched = [];
  const overrides = {
    fetchPage: fetchPage ?? (async (url) => { fetched.push(url); return { status: "ok", html: reelHtml(), url }; }),
    fetchPreviewJpeg: async () => new Uint8Array([1, 2, 3]),
    sleep: async () => {},
    gap: 0,
    now: () => now,
  };
  return { drive, fetched, overrides };
}
const bodyOf = (drive, name) => JSON.parse([...drive.files.values()].find((f) => f.name === name).body);

test("a run fills the empty saves, uploads their pictures, and leaves the user's title alone", async () => {
  const { drive, fetched, overrides } = setup([
    itemFile("A", { url: REEL + "a/" }),
    itemFile("B", { url: REEL + "b/", title: "My own title" }),
    itemFile("C", { url: "https://a.com/c", title: "Complete", thumbnailUrl: "https://a.com/c.jpg", description: "d", author: "x", siteName: "A", mime: null }),
  ]);
  await set({ connected: true });
  const state = await recoverMissing(overrides);
  assert.deepEqual([state.running, state.total, state.ok, state.empty, state.stopped], [false, 2, 2, 0, null]);
  assert.equal(fetched.length, 2);

  const a = bodyOf(drive, "i_A.json");
  assert.ok(a.fields.title.startsWith("NON MI RICONOSCO"));
  assert.deepEqual([a.fields.author, a.fields.siteName, a.fields.mime], ["@centomilacarie", "Instagram", "video/link"]);
  assert.ok(a.fields.thumbnailUrl.startsWith("https://instagram."));
  assert.ok(a.rev > 1000 && a.device !== "phone" && a.fieldRevs.title === a.rev && a.fieldRevs.collectionId === 1000);

  const b = bodyOf(drive, "i_B.json");
  assert.equal(b.fields.title, "My own title"); // never overwritten
  assert.ok(b.fields.thumbnailUrl); // but the empty picture is filled
  assert.equal(bodyOf(drive, "i_C.json").fields.title, "Complete");

  const names = [...drive.files.values()].map((f) => f.name);
  assert.ok(names.includes("p_A.jpg") && names.includes("p_B.jpg") && !names.includes("p_C.jpg"));
  // the file keeps its Drive id (it is replaced, not duplicated) and carries the new revision as a property
  assert.equal(names.filter((n) => n === "i_A.json").length, 1);
  assert.equal(drive.files.get("drive-A").appProperties.rev, String(a.rev));

  const log = await get("recoverLog", null);
  assert.deepEqual([log.tries.A.n, log.tries.B.n], [1, 1]);
  assert.equal(Object.values(await get("itemIndex", {})).filter((e) => e.ti || !e.th).length, 0);
});

test("run again: what was completed is not touched, and a save already tried waits a day", async () => {
  const { overrides, fetched } = setup([itemFile("A", { url: REEL + "a/" })]);
  await set({ connected: true });
  await recoverMissing(overrides);
  assert.equal(fetched.length, 1);
  const second = await recoverMissing(overrides);
  assert.deepEqual([second.total, second.ok, second.stopped], [0, 0, null]);
  assert.equal(fetched.length, 1);
});

test("a sign-in page stops the run at once", async () => {
  const pages = [];
  const { drive, overrides } = setup(
    [itemFile("A", { url: REEL + "a/" }), itemFile("B", { url: REEL + "b/" }), itemFile("C", { url: REEL + "c/" })],
    { fetchPage: async (url) => { pages.push(url); return { status: "ok", html: "<title>Instagram</title>", url }; } },
  );
  await set({ connected: true });
  const state = await recoverMissing(overrides);
  assert.deepEqual([state.stopped, state.ok, pages.length], ["blocked", 0, 1]);
  assert.equal(bodyOf(drive, "i_A.json").fields.title, "Instagram"); // nothing written
  assert.equal((await get("recoverLog", null)).tries.A.n, 1); // but the attempt counts
});

test("a blocked request (429 or 403) also stops it", async () => {
  const { overrides } = setup([itemFile("A", { url: REEL + "a/" }), itemFile("B", { url: REEL + "b/" })], { fetchPage: async () => ({ status: "blocked" }) });
  await set({ connected: true });
  assert.equal((await recoverMissing(overrides)).stopped, "blocked");
});

test("a limit per press, none per day", async () => {
  const many = Array.from({ length: 30 }, (_, i) => itemFile(`I${i}`, { url: `${REEL}${i}/` }));
  const { overrides, fetched } = setup(many);
  const sleeps = [];
  overrides.sleep = async (ms) => { sleeps.push(ms); };
  overrides.gap = 10;
  overrides.pause = 600;
  await set({ connected: true });
  const first = await recoverMissing(overrides);
  assert.equal(first.total, RECOVER_PER_RUN);
  assert.equal(fetched.length, RECOVER_PER_RUN);
  // groups of RECOVER_BATCH with the long pause between them
  assert.deepEqual(sleeps, [10, 10, 10, 10, 600, 10, 10, 10, 10, 600, 10, 10, 10, 10, 600, 10, 10, 10, 10]);

  // pressing again goes on with the ones left, even after many pages the same day
  await set({ recoverLog: { tries: {}, day: { d: "2026-11-09", n: 500 } } });
  const second = await recoverMissing(overrides);
  assert.deepEqual([second.stopped, second.total], [null, RECOVER_PER_RUN]);
});

test("a page that gives nothing is counted, not fatal", async () => {
  const { overrides } = setup([itemFile("A", { url: REEL + "a/" })], { fetchPage: async (url) => ({ status: "ok", html: "<html></html>", url }) });
  await set({ connected: true });
  const state = await recoverMissing(overrides);
  assert.deepEqual([state.ok, state.empty, state.stopped], [0, 1, null]);
});

test("the picture failing does not lose the text", async () => {
  const { drive, overrides } = setup([itemFile("A", { url: REEL + "a/" })]);
  overrides.fetchPreviewJpeg = async () => { throw new Error("HTTP 403"); };
  await set({ connected: true });
  assert.equal((await recoverMissing(overrides)).ok, 1);
  assert.ok(bodyOf(drive, "i_A.json").fields.title.startsWith("NON MI"));
  assert.ok(![...drive.files.values()].some((f) => f.name === "p_A.jpg"));
});

test("reads the length written as an ISO duration, and a picture given as a relative address", () => {
  const html = '<title>Video</title><meta itemprop="duration" content="PT1H2M3S"><meta property="og:image" content="/cover.jpg">';
  const { info } = parsePageInfo(html, "https://example.com/watch/1");
  assert.equal(info.durationMs, 3_723_000);
  assert.equal(info.imageUrl, "https://example.com/cover.jpg");
});
