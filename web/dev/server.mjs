// Development only: serves the extension's pages in an ordinary browser tab, with a fake `chrome` object injected,
// so the look of the popup and the settings page can be checked without installing anything.
//   node dev/server.mjs            then open http://localhost:8765/src/popup/popup.html?mode=tab&lang=it&theme=dark
import { createServer } from "node:http";
import { readFile } from "node:fs/promises";
import { extname, join, normalize } from "node:path";
import { fileURLToPath } from "node:url";

const here = fileURLToPath(new URL(".", import.meta.url));
const extension = join(here, "..", "extension");
const types = { ".html": "text/html; charset=utf-8", ".js": "text/javascript; charset=utf-8", ".css": "text/css; charset=utf-8", ".ttf": "font/ttf", ".svg": "image/svg+xml", ".png": "image/png", ".json": "application/json" };

createServer(async (request, response) => {
  const path = decodeURIComponent(new URL(request.url, "http://x").pathname);
  const base = path.startsWith("/dev/") ? here : extension;
  const file = normalize(join(base, path.startsWith("/dev/") ? path.slice(5) : path));
  if (!file.startsWith(base)) return response.writeHead(403).end();
  try {
    let body = await readFile(file);
    if (extname(file) === ".html") body = Buffer.from(body.toString("utf8").replace("<head>", '<head><script src="/dev/fake-chrome.js"></script>'));
    response.writeHead(200, { "Content-Type": types[extname(file)] ?? "application/octet-stream", "Cache-Control": "no-store" }).end(body);
  } catch {
    response.writeHead(404).end("not found");
  }
}).listen(8765, () => console.log("http://localhost:8765/"));
