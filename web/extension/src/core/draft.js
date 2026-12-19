// A "draft" is what is about to be saved: built from the page, from a right-click, or from a pasted link.
//   { kind, url, title, description, thumbnailUrl, favicon, siteName, author, mime, notes }
import { cleanUrl, fileNameFromUrl, firstLine, hostOf, isHttp, normalizeUrl } from "./util.js";
import { VIDEO_LINK_MIME } from "./records.js";

/** Whatever is known before the page has been read: the tab's own title and picture. */
export function draftFromTab(tab) {
  if (!isHttp(tab?.url)) return null;
  const url = cleanUrl(tab.url);
  return {
    kind: "LINK", url, title: tab.title || url, description: null, thumbnailUrl: null,
    favicon: tab.favIconUrl || null, siteName: hostOf(url), author: null, mime: null, notes: null,
  };
}

/** The tab's draft improved with what the page says about itself (see extract.js). */
export function draftFromPage(page, tab) {
  const base = draftFromTab(tab);
  if (!base || !page) return base;
  const url = cleanUrl(page.url && isHttp(page.url) ? page.url : tab.url);
  return {
    ...base,
    url,
    title: page.title || base.title,
    description: page.description || null,
    thumbnailUrl: page.image && isHttp(page.image) ? page.image : null,
    favicon: page.favicon || base.favicon,
    siteName: page.siteName || hostOf(url),
    author: page.author || null,
    mime: page.isVideo ? VIDEO_LINK_MIME : null,
  };
}

/** A saved text improved with what its page says about itself: address, site name, icon, picture. The text itself stays as it is. */
export function draftWithPage(draft, page, tab) {
  if (!page) return draft;
  const url = isHttp(page.url) ? cleanUrl(page.url) : draft.url;
  return {
    ...draft,
    url,
    thumbnailUrl: isHttp(page.image) ? page.image : draft.thumbnailUrl,
    favicon: page.favicon || draft.favicon,
    siteName: page.siteName || hostOf(url) || draft.siteName,
    author: page.author || draft.author,
  };
}

/** A pasted link. The title is the address itself: the Android app then fetches the real title and picture. */
export function draftFromText(raw) {
  const url = normalizeUrl(raw);
  if (!url) return null;
  return {
    kind: "LINK", url, title: url, description: null, thumbnailUrl: null,
    favicon: null, siteName: hostOf(url), author: null, mime: null, notes: null,
  };
}

/**
 * The draft for a right-click. [mode] is one of link, image, video, selection; [info] is what Chrome tells us
 * (linkUrl, srcUrl, selectionText, pageUrl). Returns null when there is nothing that can be saved.
 */
export function draftFromContext(mode, info, tab) {
  const source = info.pageUrl || tab?.url || null;
  const notes = isHttp(source) ? source : null;
  switch (mode) {
    case "link": {
      const draft = draftFromText(info.linkUrl);
      return draft ? { ...draft, url: cleanUrl(draft.url), title: cleanUrl(draft.url) } : null;
    }
    case "image": {
      if (!isHttp(info.srcUrl)) return null;
      return {
        kind: "LINK", url: info.srcUrl, title: fileNameFromUrl(info.srcUrl) || info.srcUrl, description: null,
        thumbnailUrl: info.srcUrl, favicon: null, siteName: hostOf(source) || hostOf(info.srcUrl), author: null, mime: null, notes,
      };
    }
    case "video": {
      if (!isHttp(info.srcUrl)) return null;
      return {
        kind: "LINK", url: info.srcUrl, title: fileNameFromUrl(info.srcUrl) || info.srcUrl, description: null,
        thumbnailUrl: null, favicon: null, siteName: hostOf(source) || hostOf(info.srcUrl), author: null,
        mime: VIDEO_LINK_MIME, notes,
      };
    }
    case "selection": {
      // The text is the save; the page it came from is kept with it: its address, its site and (once the page has been
      // read, see draftWithPage) its icon and picture.
      const text = String(info.selectionText ?? "").trim();
      if (!text) return null;
      return {
        kind: "TEXT", url: isHttp(source) ? cleanUrl(source) : null, title: firstLine(text, 80), description: text, thumbnailUrl: null,
        favicon: tab?.favIconUrl || null, siteName: hostOf(source), author: null, mime: null, notes: null,
      };
    }
    default:
      return null;
  }
}
