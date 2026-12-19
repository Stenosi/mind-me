import assert from "node:assert/strict";
import { readdirSync, readFileSync, statSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { test } from "node:test";
import en from "../extension/src/i18n/en.js";
import it from "../extension/src/i18n/it.js";

const root = fileURLToPath(new URL("../extension/src/", import.meta.url));

function sources(dir) {
  return readdirSync(dir).flatMap((name) => {
    const path = join(dir, name);
    if (statSync(path).isDirectory()) return name === "i18n" || name === "fonts" ? [] : sources(path);
    return /\.(js|html)$/.test(name) ? [path] : [];
  });
}

test("English and Italian have exactly the same texts, and the same placeholders", () => {
  assert.deepEqual(Object.keys(en).sort(), Object.keys(it).sort());
  const holes = (text) => (text.match(/%\d+\$[sd]/g) || []).sort().join();
  for (const key of Object.keys(en)) assert.equal(holes(en[key]), holes(it[key]), key);
  for (const key of Object.keys(it)) assert.ok(it[key].trim().length > 0, key);
});

test("every text used by the code or a page exists, and no text is left unused", () => {
  const used = new Set();
  for (const file of sources(root)) {
    const text = readFileSync(file, "utf8");
    // every quoted word inside a t(...) call, including both branches of a condition
    for (const call of text.matchAll(/\bt\(([^;\n]*)/g)) for (const m of call[1].matchAll(/"([a-z_0-9]+)"/g)) used.add(m[1]);
    for (const m of text.matchAll(/data-i18n(?:-[a-z]+)?="([a-z_0-9]+)"/g)) used.add(m[1]);
    for (const m of text.matchAll(/title: "(menu_[a-z_]+)"/g)) used.add(m[1]);
    for (const m of text.matchAll(/(?:selection|image|video): "([a-z_]+)"/g)) if (m[1] in en) used.add(m[1]);
    for (const m of text.matchAll(/problem = "([a-z_]+)"/g)) used.add(m[1]);
  }
  assert.deepEqual([...used].filter((key) => !(key in en)), []);
  // a text nobody uses is a forgotten leftover
  assert.deepEqual(Object.keys(en).filter((key) => !used.has(key)), []);
});
