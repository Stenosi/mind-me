import { test } from "node:test";
import assert from "node:assert/strict";
import { INSTALLERS, checkIsDue, isNewer, isPutOff, putOff, windowsRelease } from "../desktop/web/updates.js";

const DAY = 24 * 60 * 60 * 1000;
const release = (tag, name = `MindMe-Windows-${tag}-setup.exe`, more = {}) => ({
  tag_name: tag, draft: false, prerelease: false, html_url: `https://github.com/Stenosi/mind-me/releases/tag/${tag}`, body: "notes",
  assets: [{ name, browser_download_url: `${INSTALLERS}${tag.slice(9)}/${name}`, digest: `sha256:${"A".repeat(64)}` }], ...more,
});

test("versions are compared number by number", () => {
  assert.ok(isNewer("0.2.3", "0.2.2"));
  assert.ok(isNewer("0.10.0", "0.9.9"));
  assert.ok(isNewer("1.0", "0.99.99"));
  assert.ok(!isNewer("0.2.2", "0.2.2"));
  assert.ok(!isNewer("0.2.2", "0.2.3"));
  assert.ok(!isNewer("0.2", "0.2.0"));
});

test("the newest Windows release is found among the phone's and the old ones", () => {
  const found = windowsRelease([
    release("v0.12.3", "MindMe-v0.12.3.apk"), release("windows-v0.2.2"), release("windows-v0.10.0"), release("windows-v0.9.0"),
  ]);
  assert.equal(found.version, "0.10.0");
  assert.equal(found.page, "https://github.com/Stenosi/mind-me/releases/tag/windows-v0.10.0");
  assert.equal(found.installer, `${INSTALLERS}0.10.0/MindMe-Windows-windows-v0.10.0-setup.exe`);
  assert.equal(found.sha256, "a".repeat(64));
  assert.equal(found.notes, "notes");
});

test("drafts, test releases, odd tags and releases without the installer are not offered", () => {
  assert.equal(windowsRelease([release("windows-v0.3.0", undefined, { draft: true })]), null);
  assert.equal(windowsRelease([release("windows-v0.3.0", undefined, { prerelease: true })]), null);
  assert.equal(windowsRelease([release("windows-vnext")]), null);
  assert.equal(windowsRelease([release("windows-v0.3.0", "notes.txt")]), null);
  assert.equal(windowsRelease([{ ...release("windows-v0.3.0"), assets: [{ name: "x-setup.exe", browser_download_url: "https://example.com/x-setup.exe" }] }]), null);
  assert.equal(windowsRelease([release("v0.12.3", "MindMe-v0.12.3.apk")]), null);
  assert.equal(windowsRelease(null), null);
  assert.equal(windowsRelease([]), null);
});

test("without a checksum from GitHub there is none to compare", () => {
  const plain = release("windows-v0.3.0");
  delete plain.assets[0].digest;
  assert.equal(windowsRelease([plain]).sha256, null);
  plain.assets[0].digest = "md5:123";
  assert.equal(windowsRelease([plain]).sha256, null);
});

test("it looks once a day, and a version put off waits a day", () => {
  const now = 1_700_000_000_000;
  assert.ok(checkIsDue(now, 0));
  assert.ok(checkIsDue(now, NaN));
  assert.ok(!checkIsDue(now, now - 1000));
  assert.ok(checkIsDue(now, now - DAY));
  assert.ok(checkIsDue(now, now + 5000)); // a clock set back
  const later = putOff("0.3.0", now);
  assert.ok(isPutOff(later, "0.3.0", now + 1000));
  assert.ok(!isPutOff(later, "0.3.0", now + DAY));
  assert.ok(!isPutOff(later, "0.3.1", now + 1000)); // a newer one is offered at once
  assert.ok(!isPutOff(null, "0.3.0", now));
});
