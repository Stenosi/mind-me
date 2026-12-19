// The app shares its look with the Chrome extension, which can only read files inside its own folder: so the shared
// files stay there, and a copy is made here before the app is run or built. Never edit web/shared by hand.
import { cp, rm } from "node:fs/promises";
import { fileURLToPath } from "node:url";

const from = fileURLToPath(new URL("../../extension/src/ui", import.meta.url));
const to = fileURLToPath(new URL("../web/shared", import.meta.url));

await rm(to, { recursive: true, force: true });
await cp(from, to, { recursive: true });
// How a new save is written for the phone, and how a page is read: one description of each for both programs.
const core = fileURLToPath(new URL("../../extension/src/core", import.meta.url));
for (const name of ["util.js", "records.js", "draft.js", "pageinfo.js"]) await cp(`${core}/${name}`, `${to}/core/${name}`);
