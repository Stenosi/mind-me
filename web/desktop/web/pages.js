// What a public page says about a saved link, and which saves are worth asking about. The reading itself is given
// from outside ([read], see src-tauri/src/web.rs). The same sources as the phone's reader (MetadataFetcher.kt).
import { countMissing, isSocial, makeTitle, parsePageInfo, pickCandidates } from "./shared/core/pageinfo.js";
import { isMissingTitle } from "./shared/core/util.js";

/** Sites whose videos or tracks have a length worth looking for, as on the phone. */
const TIMED = /(^|\.)(youtube\.com|youtu\.be|vimeo\.com|tiktok\.com|spotify\.com)$/i;

const address = (url) => {
  try {
    const parsed = new URL(url);
    if (!/^https?:$/.test(parsed.protocol)) return null;
    parsed.protocol = "https:";
    return parsed;
  } catch {
    return null;
  }
};
const host = (url) => address(url)?.hostname.replace(/^www\./, "") ?? "";
const seconds = (value) => (Number(value) > 0 && Number(value) < 864_000 ? Math.round(Number(value) * 1000) : null);

/** Instagram and Threads show their posts only to a signed-in browser: those stay with the extension. */
export const canRead = (url) => !!address(url) && !isSocial(url);

/** The saves of the library, in the form [pickCandidates] reads. Those it cannot read are left out. */
function index(items, previews) {
  return Object.fromEntries(items.filter((item) => item.kind === "LINK" && canRead(item.url)).map((item) => [item.id, {
    u: item.url,
    t: item.createdAt,
    ti: isMissingTitle(item.title, item.url),
    th: !!item.thumbnailUrl || previews.has(item.id),
    nd: !item.durationMs && TIMED.test(host(item.url)),
  }]));
}

export const missingCount = (items, previews, log, now) => countMissing(index(items, previews), [], log, now);
export const missingSaves = (items, previews, log, now, limit) => pickCandidates(index(items, previews), [], log, now, limit);

async function json(url, read) {
  const page = await read(url);
  if (page.status !== "ok") return { page };
  try {
    return { page, data: JSON.parse(page.text) };
  } catch {
    return { page: { status: "error" } };
  }
}

const found = (info) => ({ status: "ok", info: { description: null, imageUrl: null, author: null, isVideo: false, durationMs: null, ...info } });

/** YouTube, Vimeo and TikTok answer a request made for programs (oEmbed). */
async function embed(service, url, siteName, read) {
  const { page, data } = await json(`${service}${encodeURIComponent(url)}`, read);
  if (!data?.title) return { status: page.status === "blocked" ? "blocked" : "empty" };
  return found({
    title: makeTitle(data.title, 200),
    description: data.description || null,
    imageUrl: data.thumbnail_url || null,
    author: data.author_name || null,
    siteName,
    isVideo: true,
    durationMs: seconds(data.duration),
  });
}

/** TikTok writes what it knows of a video in a block of data inside the page. */
export function tiktokInfo(html) {
  const block = /<script[^>]*id="__UNIVERSAL_DATA_FOR_REHYDRATION__"[^>]*>([\s\S]*?)<\/script>/i.exec(html)?.[1];
  let scope;
  try {
    scope = JSON.parse(block).__DEFAULT_SCOPE__;
  } catch {
    return null;
  }
  const video = (scope?.["webapp.video-detail"] ?? scope?.["webapp.reflow.video.detail"])?.itemInfo?.itemStruct;
  if (!video) return null;
  const author = video.author?.uniqueId ? `@${video.author.uniqueId}` : null;
  const title = makeTitle(video.desc) || author;
  if (!title) return null;
  return {
    title,
    description: video.desc || null,
    imageUrl: video.video?.originCover || video.video?.cover || null,
    author,
    siteName: "TikTok",
    isVideo: true,
    durationMs: seconds(video.video?.duration),
  };
}

/** { status: "ok", info }, "blocked" when the site refuses to answer, or "empty". */
export async function readLink(url, read) {
  const link = address(url);
  if (!link || isSocial(url)) return { status: "empty" };
  const site = host(url).replace(/^(m|music)\./, "");
  if (site === "youtube.com" || site === "youtu.be") {
    if (link.hostname === "music.youtube.com") link.hostname = "www.youtube.com";
    const result = await embed("https://www.youtube.com/oembed?format=json&url=", link.href, "YouTube", read);
    if (result.status !== "ok") return result;
    const page = await read(link.href);
    if (page.status === "ok") result.info.durationMs = parsePageInfo(page.text, page.url).info?.durationMs ?? null;
    return result;
  }
  if (site === "vimeo.com") return embed("https://vimeo.com/api/oembed.json?url=", link.href, "Vimeo", read);

  const page = await read(link.href);
  if (/(^|\.)tiktok\.com$/.test(site)) {
    const video = page.status === "ok" && tiktokInfo(page.text);
    // A page that is refused or says nothing: TikTok's service for programs has the title and the picture.
    return video ? found(video) : embed("https://www.tiktok.com/oembed?url=", link.href, "TikTok", read);
  }
  if (page.status !== "ok") return { status: page.status === "blocked" ? "blocked" : "empty" };
  return parsePageInfo(page.text, page.url ?? link.href);
}
