// Knowing whether there is a newer Windows version, from the list of releases of the repository (the phone's releases are
// there too: tags like v0.12.2; the Windows ones are windows-v0.2.3 and carry the installer). Nothing here reads anything.

export const PREFIX = "windows-v";
/** Where the installer of a Windows release lives (the same rule as in src-tauri/src/update.rs). */
export const INSTALLERS = "https://github.com/Stenosi/mind-me/releases/download/windows-v";
const DAY = 24 * 60 * 60 * 1000;

const parts = (version) => String(version).split(".").map((n) => Number(n));

/** Whether version [a] is newer than [b] ("0.10.0" is newer than "0.9.9"). */
export function isNewer(a, b) {
  const [x, y] = [parts(a), parts(b)];
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const [p, q] = [x[i] ?? 0, y[i] ?? 0];
    if (p !== q) return p > q;
  }
  return false;
}

/** The checksum GitHub gives a file ("sha256:…"), without the name of the method; null if it gave none. */
const checksum = (digest) => (/^sha256:[0-9a-f]{64}$/i.test(digest ?? "") ? digest.slice(7).toLowerCase() : null);

/**
 * The newest release for Windows in [releases] (what GitHub's list gives): { version, page, installer, sha256, notes }, or
 * null. Releases of the phone, drafts, test releases and ones without an installer are left out.
 */
export function windowsRelease(releases) {
  let best = null;
  for (const release of Array.isArray(releases) ? releases : []) {
    const tag = String(release?.tag_name ?? "");
    if (release?.draft || release?.prerelease || !tag.startsWith(PREFIX)) continue;
    const version = tag.slice(PREFIX.length);
    if (!/^\d+(\.\d+){0,3}$/.test(version)) continue;
    const installer = (release.assets ?? []).find((asset) => /-setup\.exe$/.test(asset?.name ?? "") && String(asset.browser_download_url ?? "").startsWith(INSTALLERS));
    if (!installer) continue;
    if (!best || isNewer(version, best.version)) {
      best = { version, page: release.html_url, installer: installer.browser_download_url, sha256: checksum(installer.digest), notes: release.body ?? "" };
    }
  }
  return best;
}

/** At most one look a day, by itself (a clock set back counts as due). */
export const checkIsDue = (now, last) => !last || now < last || now - last >= DAY;

/** "Later" puts a version off for a day; a newer version is offered at once. */
export const putOff = (version, now) => ({ version, until: now + DAY });
export const isPutOff = (later, version, now) => !!later && later.version === version && now < later.until;
