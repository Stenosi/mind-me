// Runs INSIDE the page (chrome.scripting.executeScript), so it must not use anything from outside this function.
// It only reads what the page already shows to the user: its title, description and picture tags.
export function extractPage() {
  const meta = (...keys) => {
    for (const key of keys) {
      const element = document.querySelector(`meta[property="${key}"], meta[name="${key}"]`);
      const value = element && element.content ? element.content.trim() : "";
      if (value) return value;
    }
    return null;
  };
  const absolute = (ref) => {
    try {
      return ref ? new URL(ref, document.baseURI).href : null;
    } catch {
      return null;
    }
  };
  const iconHref = document.querySelector('link[rel~="icon" i]')?.getAttribute("href");
  const host = location.hostname;
  const isVideo =
    (meta("og:type") || "").includes("video") ||
    !!meta("og:video", "og:video:url") ||
    /(^|\.)(youtube\.com|youtu\.be|tiktok\.com|vimeo\.com|twitch\.tv)$/.test(host) ||
    (host.endsWith("instagram.com") && /\/(reel|tv)\b/.test(location.pathname));
  return {
    url: location.href,
    title: meta("og:title", "twitter:title") || document.title.trim() || null,
    description: meta("og:description", "twitter:description", "description"),
    image: absolute(meta("og:image", "og:image:url", "twitter:image")),
    siteName: meta("og:site_name"),
    author: meta("author"),
    favicon: absolute(iconHref) || location.origin + "/favicon.ico",
    isVideo,
  };
}
