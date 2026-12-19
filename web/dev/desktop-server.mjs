// Development only: serves the desktop app's page (desktop/web) in an ordinary browser tab, with a fake Tauri and a
// small fake Google Drive folder injected, so the look and the flows can be checked without touching a real library.
//   node dev/desktop-server.mjs     then open http://localhost:8766/index.html?lang=it&theme=light
import { createServer } from "node:http";
import { readFile } from "node:fs/promises";
import { extname, join, normalize } from "node:path";
import { fileURLToPath } from "node:url";

const here = fileURLToPath(new URL(".", import.meta.url));
const web = join(here, "..", "desktop", "web");
const types = { ".html": "text/html; charset=utf-8", ".js": "text/javascript; charset=utf-8", ".css": "text/css; charset=utf-8", ".ttf": "font/ttf", ".woff2": "font/woff2", ".svg": "image/svg+xml", ".png": "image/png", ".json": "application/json" };

createServer(async (request, response) => {
  const path = decodeURIComponent(new URL(request.url, "http://x").pathname);
  const base = path.startsWith("/dev/") ? here : web;
  const file = normalize(join(base, path.startsWith("/dev/") ? path.slice(5) : path));
  if (!file.startsWith(base)) return response.writeHead(403).end();
  try {
    let body = await readFile(file);
    if (extname(file) === ".html" && path !== "/dev/x") body = Buffer.from(body.toString("utf8").replace("<head>", '<head><script src="/dev/fake-tauri.js"></script>'));
    // the same rules as the real app (tauri.conf.json), so that what they forbid shows up here too
    const csp = "default-src 'self'; img-src 'self' data: https:; style-src 'self'; script-src 'self'; connect-src 'self'";
    response.writeHead(200, { "Content-Type": types[extname(file)] ?? "application/octet-stream", "Cache-Control": "no-store", "Content-Security-Policy": csp }).end(body);
  } catch {
    response.writeHead(404).end("not found");
  }
}).listen(8766, () => console.log("http://localhost:8766/"));
