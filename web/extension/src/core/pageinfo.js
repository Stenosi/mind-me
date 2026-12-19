// What a page says about itself, and which empty fields of a save it can fill. Nothing here reads or writes anything:
// the extension and the Windows app use the same rules.
import { VIDEO_LINK_MIME } from "./records.js";
import { hostOf, isMissingTitle } from "./util.js";

// ---------------------------------------------------------------- reading a page

const NAMED = { amp: "&", lt: "<", gt: ">", quot: '"', apos: "'", nbsp: " " };

export function decodeEntities(text) {
  return String(text ?? "").replace(/&(?:#x([0-9a-f]+)|#(\d+)|([a-z]+));/gi, (whole, hex, dec, name) => {
    if (hex || dec) {
      const code = hex ? parseInt(hex, 16) : parseInt(dec, 10);
      try {
        return String.fromCodePoint(code);
      } catch {
        return whole;
      }
    }
    return NAMED[name.toLowerCase()] ?? whole;
  });
}

/** The <meta property|name=... content=...> tags of a page, as { "og:title": "...", ... } (first one wins). */
export function readMeta(html) {
  const meta = {};
  for (const tag of String(html).match(/<meta\b[^>]*>/gi) ?? []) {
    const attributes = {};
    for (const [, name, double, single] of tag.matchAll(/([\w:.-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')/g)) attributes[name.toLowerCase()] = double ?? single ?? "";
    const key = attributes.property || attributes.name;
    if (key && attributes.content !== undefined && !(key.toLowerCase() in meta)) meta[key.toLowerCase()] = decodeEntities(attributes.content);
  }
  return meta;
}

const readTitleTag = (html) => decodeEntities(/<title[^>]*>([\s\S]*?)<\/title>/i.exec(html)?.[1] ?? "").replace(/\s+/g, " ").trim();

/** [address] as a full web address, also when the page wrote it relative to itself; null when it is not one. */
function webAddress(address, pageUrl) {
  if (!address) return null;
  try {
    const url = new URL(address, pageUrl);
    return /^https?:$/.test(url.protocol) ? url.href : null;
  } catch {
    return null;
  }
}

/** First line of a caption, cut at a whole word. */
export function makeTitle(caption, max = 100) {
  const line = String(caption ?? "").trim().split(/\r?\n/)[0].replace(/\s+/g, " ");
  if (line.length <= max) return line;
  const cut = line.slice(0, max);
  const space = cut.lastIndexOf(" ");
  return (space > max * 0.6 ? cut.slice(0, space) : cut).trimEnd() + "…";
}

// "@user su Instagram : "caption"" (or "on", or Threads): who made the post, and the caption between the quotes
const POST_TITLE = /^(?<who>.+?)\s+(?:su|on)\s+(?<site>Instagram|Threads)\s*:\s*[“"„«]?(?<text>[\s\S]*?)[”"»]?\s*$/i;

/** A length written like "PT1H2M3S", in milliseconds; null for anything else, and for zero. */
export function isoDurationMs(text) {
  const parts = /^P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)(?:\.\d+)?S)?$/i.exec(String(text ?? "").trim());
  if (!parts) return null;
  const [days, hours, minutes, seconds] = parts.slice(1).map((v) => Number(v ?? 0));
  return (((days * 24 + hours) * 60 + minutes) * 60 + seconds) * 1000 || null;
}

/**
 * The length of the page's video in milliseconds, or null. The page's own tags come first. Otherwise the length found
 * in the page's data is used only when every one of them agrees: a page that also lists other videos is left alone.
 */
export function readDurationMs(html, meta = readMeta(html)) {
  const tagged = Number(meta["video:duration"] ?? meta["og:video:duration"] ?? meta["music:duration"]);
  if (tagged > 0) return Math.round(tagged * 1000);
  // YouTube writes it only here, as "PT3M12S".
  const written = isoDurationMs(/<meta\b[^>]*itemprop="duration"[^>]*content="([^"]*)"/i.exec(String(html))?.[1]);
  if (written) return written;
  const values = new Set([...String(html).matchAll(/"video_duration"\s*:\s*(\d+(?:\.\d+)?)/g)].map((m) => Math.round(Number(m[1]) * 1000)));
  const [only] = values;
  return values.size === 1 && only > 0 ? only : null;
}

/**
 * What a page says about itself. Returns { status: "blocked" } when the site shows a sign-in page instead (no useful title),
 * { status: "empty" } when there is nothing to use, or { status: "ok", info: { title, description, imageUrl, siteName, author, isVideo } }.
 */
export function parsePageInfo(html, pageUrl) {
  const meta = readMeta(html);
  const rawTitle = (meta["og:title"] || meta["twitter:title"] || readTitleTag(html)).replace(/\s+/g, " ").trim();
  if (!rawTitle) return { status: "empty" };
  if (isMissingTitle(rawTitle) || /^(log ?in|accedi)\b/i.test(rawTitle)) return { status: "blocked" };

  const post = POST_TITLE.exec(rawTitle);
  const caption = post?.groups.text.trim() || "";
  const who = post?.groups.who ?? "";
  const author = who ? /@[\w.]+/.exec(who)?.[0] ?? who.trim() : null;
  const title = post ? (caption ? makeTitle(caption) : author) : makeTitle(rawTitle, 200);
  const description = post ? caption || null : meta["og:description"] || meta["description"] || null;
  const pathname = (() => { try { return new URL(pageUrl).pathname; } catch { return ""; } })();
  return {
    status: "ok",
    info: {
      title,
      description,
      imageUrl: webAddress(meta["og:image"], pageUrl) ?? webAddress(meta["twitter:image"], pageUrl),
      siteName: post?.groups.site ?? meta["og:site_name"] ?? hostOf(pageUrl),
      author: post ? author : null,
      isVideo: /\/(reel|reels|tv)\//i.test(pathname) || /^video/i.test(meta["og:type"] ?? "") || !!meta["og:video"],
      durationMs: readDurationMs(html, meta),
    },
  };
}

// ---------------------------------------------------------------- what to fill

/**
 * The save's file with the empty or generic fields filled from [info], or null when nothing needs filling. Only the changed fields
 * get a new clock value, so anything changed elsewhere in the meantime still wins on the phone.
 */
export function buildPatch(record, info, { clock, device }) {
  if (!record || record.deleted || !record.fields || record.fields.kind !== "LINK") return null;
  const f = record.fields;
  const changes = {};
  if (isMissingTitle(f.title, f.url) && info.title) changes.title = info.title;
  if (!f.description && info.description) changes.description = info.description;
  if (!f.thumbnailUrl && info.imageUrl) changes.thumbnailUrl = info.imageUrl;
  if (!f.author && info.author) changes.author = info.author;
  if (!f.siteName && info.siteName) changes.siteName = info.siteName;
  if (!f.mime && info.isVideo) changes.mime = VIDEO_LINK_MIME;
  if (!f.durationMs && info.durationMs) changes.durationMs = info.durationMs;
  const names = Object.keys(changes);
  if (names.length === 0) return null;
  const fieldRevs = { ...(record.fieldRevs || {}) };
  for (const name of names) fieldRevs[name] = clock;
  return { ...record, rev: Math.max(Number(record.rev) || 0, clock), device, fieldRevs, fields: { ...f, ...changes } };
}

export const RECOVER_PER_RUN = 20;
export const RECOVER_BATCH = 5; // pages read in a row before the longer pause
export const RECOVER_GAP_MS = 6_000;
export const RECOVER_PAUSE_MS = 40_000;
export const MAX_TRIES = 3;
export const TRY_GAP_MS = 24 * 60 * 60 * 1000;

// ---------------------------------------------------------------- which saves, and what to fill

export const isSocial = (url) => /(^|\.)(instagram\.com|threads\.(net|com))$/i.test(hostOf(url) ?? "");

/**
 * The saves that need their info, most useful first (Instagram and Threads, then the newest). [index] is the saved index of
 * the library, [previewIds] the saves that already have a picture file on Drive, [log] the attempts so far.
 */
export function pickCandidates(index, previewIds, log, now, limit = Infinity) {
  const hasPreview = new Set(previewIds);
  const found = [];
  for (const [id, entry] of Object.entries(index || {})) {
    if (!entry.u) continue; // not a link
    const bare = entry.ti || (!entry.th && !hasPreview.has(id));
    if (!(bare || entry.nd)) continue; // nothing missing
    const tries = log?.tries?.[id];
    if (tries && (tries.n >= MAX_TRIES || now - tries.last < TRY_GAP_MS)) continue;
    found.push({ id, url: entry.u, t: entry.t ?? 0, social: isSocial(entry.u), bare: !!bare });
  }
  // Saves with no title or picture come before those that only lack the length.
  found.sort((a, b) => Number(b.bare) - Number(a.bare) || Number(b.social) - Number(a.social) || b.t - a.t);
  return found.slice(0, limit);
}

export const countMissing = (index, previewIds, log, now) => pickCandidates(index, previewIds, log, now).length;
