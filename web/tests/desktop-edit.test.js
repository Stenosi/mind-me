import { test } from "node:test";
import assert from "node:assert/strict";
import { applyEdit, collectionAndSaves, pinItem } from "../desktop/web/edit.js";
import { fileOf, pictureFiles } from "../desktop/web/library.js";

const record = () => ({
  v: 1, entity: "item", key: "a", deleted: false, rev: 100, device: "phone",
  fieldRevs: { title: 100, collectionId: 100, isPinned: 100 },
  fields: { id: "a", title: "T", collectionId: "x", isPinned: false, updatedAt: 100 },
});
const op = (more) => ({ name: "i_a.json", clock: 200, device: "pc", now: 200, ...more });

test("a change touches only its own fields", () => {
  const next = applyEdit(record(), op({ set: pinItem(true, 200) }));
  assert.equal(next.fields.title, "T");
  assert.equal(next.fields.isPinned, true);
  assert.equal(next.fieldRevs.title, 100);
  assert.equal(next.fieldRevs.isPinned, 200);
  assert.equal(next.rev, 200);
  assert.equal(next.device, "pc");
});

test("a newer change made elsewhere wins, field by field, and the result is still read again", () => {
  const there = record();
  there.rev = 300;
  there.fieldRevs.collectionId = 300;
  assert.equal(applyEdit(there, op({ set: { collectionId: "y" } })), null);
  assert.equal(applyEdit(there, op({ set: { isPinned: true } })).rev, 301);
});

test("a deletion wins over older changes only, and is not repeated", () => {
  const gone = applyEdit(record(), op({ delete: true }));
  assert.equal(gone.deleted, true);
  assert.equal(gone.rev, 200);
  assert.equal(gone.fields, undefined);
  assert.equal(applyEdit(gone, op({ delete: true })), null);
  assert.equal(applyEdit({ ...record(), rev: 300 }, op({ delete: true })), null);
});

test("a collection goes after its saves", () => {
  const records = {
    "c_x.json": { fields: { id: "x" } },
    "i_a.json": { fields: { id: "a", collectionId: "x" } },
    "i_b.json": { fields: { id: "b", collectionId: "other" } },
    "i_c.json": { deleted: true },
  };
  assert.deepEqual(collectionAndSaves(records, "x"), ["i_a.json", "c_x.json"]);
});

test("only saved files that are on Drive can be downloaded, and programs are not opened", () => {
  const id = "0f8fad5b-d9cb-469f-a165-70867728950e";
  const files = (name) => pictureFiles([{ id: "drive", name: `f_${id}_${name}` }]);
  assert.deepEqual(fileOf({ id, kind: "IMAGE" }, files("a.JPG")), { id: "drive", name: "a.JPG", canOpen: true, isImage: true });
  assert.equal(fileOf({ id, kind: "FILE" }, files("a.exe")).canOpen, false);
  assert.equal(fileOf({ id, kind: "LINK" }, files("a.pdf")), null);
  assert.equal(fileOf({ id, kind: "PDF" }, pictureFiles([])), null);
});
