// Small pure helpers, shared by the popup, the background page and the tests.

/** The text as an http(s) address, or null when it is not one (the same rule as the Android app). */
export function normalizeUrl(raw) {
  const text = String(raw ?? "").trim();
  if (!text || /\s/.test(text)) return null;
  let url;
  try {
    url = new URL(text);
  } catch {
    return null;
  }
  if (url.protocol !== "http:" && url.protocol !== "https:") return null;
  if (!url.hostname) return null;
  return text;
}

// Parameters that only say where a click came from, never what the page is.
const TRACKING = [/^utm_/i, /^fbclid$/i, /^gclid$/i, /^igshid$/i, /^igsh$/i, /^xtok$/i, /^mc_eid$/i, /^ref_src$/i];

/** The address without tracking parameters (the same page saved twice then has the same address). */
export function cleanUrl(raw) {
  try {
    const url = new URL(raw);
    for (const key of [...url.searchParams.keys()]) {
      if (TRACKING.some((rule) => rule.test(key))) url.searchParams.delete(key);
    }
    return url.href;
  } catch {
    return raw;
  }
}

/** Host without a leading "www.", used as a fallback site name. */
export function hostOf(url) {
  try {
    return new URL(url).hostname.replace(/^www\./, "");
  } catch {
    return null;
  }
}

/** The last part of the path, decoded (for a picture that has no other name). */
export function fileNameFromUrl(url) {
  try {
    const last = new URL(url).pathname.split("/").filter(Boolean).pop();
    return last ? decodeURIComponent(last) : null;
  } catch {
    return null;
  }
}

/** First line of a text, cut to [max] characters. */
export function firstLine(text, max = 80) {
  return String(text ?? "").trim().split(/\r?\n/)[0].slice(0, max);
}

/** An Android ARGB integer (signed) as a CSS colour. */
export function argbToCss(argb) {
  const v = argb >>> 0;
  return `rgb(${(v >> 16) & 255} ${(v >> 8) & 255} ${v & 255})`;
}

export const isHttp = (url) => /^https?:\/\//i.test(String(url ?? ""));

/** How light an Android ARGB colour looks, as CIE L* (0 black, 100 white). */
export function lightness(argb) {
  const v = argb >>> 0;
  const channel = (shift) => {
    const c = ((v >> shift) & 255) / 255;
    return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
  };
  const y = 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0);
  const f = y > 0.008856 ? Math.cbrt(y) : 7.787 * y + 16 / 116;
  return 116 * f - 16;
}

/** Icons on a collection colour turn light below this lightness (the same number as in the Android app, Theme.kt). */
export const ICON_LIGHT_BELOW_LSTAR = 60;

/** The colour for an icon drawn on a collection colour: white on dark colours, near black on light ones. */
export const onCollectionColor = (argb) => (lightness(argb) < ICON_LIGHT_BELOW_LSTAR ? "#ffffff" : "#111111");

/** Titles that only say which site was reached (a login or consent page), never what the link is about. Same list as the app. */
export const GENERIC_TITLES = [
  "tiktok - make your day", "instagram", "threads", "login • instagram", "log in • instagram",
  "before you continue to youtube", "prima di continuare su youtube", "before you continue", "prima di continuare", "youtube", "vimeo",
];

/** True for a title that says nothing about the save: empty, the address itself, or one of the generic titles. */
export function isMissingTitle(title, url = null) {
  const text = String(title ?? "").trim();
  if (!text) return true;
  if (url && text === url) return true;
  return GENERIC_TITLES.includes(text.toLowerCase());
}
