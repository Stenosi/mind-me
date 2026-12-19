import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { beforeEach, test } from "node:test";
import { filesChanged, fingerprint, rememberLoadedFiles } from "../extension/src/core/update.js";

const real = async (path) => readFileSync(new URL("../extension/" + path, import.meta.url), "utf8");

let files;
let session;
const read = async (path) => {
  if (!(path in files)) throw new Error(path);
  return files[path];
};

beforeEach(() => {
  files = {
    "manifest.json": "{}",
    "src/background.js": 'import { a } from "./core/a.js";\nimport "./core/side.js";',
    "src/core/a.js": 'import {\n  b,\n} from "../other/b.js";\nexport const a = b;',
    "src/core/side.js": "",
    "src/other/b.js": "export const b = 1;",
    "src/popup/popup.js": "// not used by the background",
  };
  session = {};
  globalThis.chrome = {
    storage: { session: { get: async (key) => (key in session ? { [key]: session[key] } : {}), set: async (values) => Object.assign(session, values) } },
  };
});

test("nothing to reload right after loading, nor after a change Chrome picks up by itself", async () => {
  await rememberLoadedFiles(read);
  assert.equal(await filesChanged(read), false);
  files["src/popup/popup.js"] = "// changed";
  assert.equal(await filesChanged(read), false);
});

test("a change to the manifest or to any file the background imports asks for a reload", async () => {
  await rememberLoadedFiles(read);
  for (const path of ["manifest.json", "src/background.js", "src/core/a.js", "src/core/side.js", "src/other/b.js"]) {
    const before = files[path];
    files[path] = before + " ";
    assert.equal(await filesChanged(read), true, path);
    files[path] = before;
  }
});

test("what is running is noted once, until Chrome empties the session", async () => {
  await rememberLoadedFiles(read);
  files["src/other/b.js"] = "export const b = 2;";
  await rememberLoadedFiles(read);
  assert.equal(await filesChanged(read), true);
  session = {};
  assert.equal(await filesChanged(read), false);
});

test("line endings do not count, and an unreadable file asks for nothing", async () => {
  await rememberLoadedFiles(read);
  files["src/background.js"] = files["src/background.js"].replaceAll("\n", "\r\n");
  assert.equal(await filesChanged(read), false);
  delete files["src/core/a.js"];
  assert.equal(await filesChanged(read), false);
});

test("every import of the real background is found", async () => {
  const seen = [];
  await fingerprint(async (path) => (seen.push(path), real(path)));
  for (const path of ["manifest.json", "src/background.js", "src/core/sync.js", "src/core/update.js", "src/i18n/it.js"]) assert.ok(seen.includes(path), path);
});
