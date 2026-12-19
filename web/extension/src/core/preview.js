// The preview picture of a save, kept on Drive as p_<id>.jpg so the phone can show it even when the site's own
// address has expired. Runs in the background page (it needs fetch without page restrictions and OffscreenCanvas).

const MAX_SIDE = 1280;
const MAX_DOWNLOAD = 12 * 1024 * 1024;

/** Downloads the picture, shrinks it to at most 1280 px on the long side and returns it as JPEG bytes. */
export async function fetchPreviewJpeg(url) {
  const response = await fetch(url, { credentials: "omit", referrerPolicy: "no-referrer", signal: AbortSignal.timeout(15000) });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  const blob = await response.blob();
  if (blob.size === 0 || blob.size > MAX_DOWNLOAD) throw new Error("picture size");
  const bitmap = await createImageBitmap(blob);
  const scale = Math.min(1, MAX_SIDE / Math.max(bitmap.width, bitmap.height));
  const width = Math.max(1, Math.round(bitmap.width * scale));
  const height = Math.max(1, Math.round(bitmap.height * scale));
  const canvas = new OffscreenCanvas(width, height);
  const context = canvas.getContext("2d");
  context.fillStyle = "#ffffff"; // transparent pictures get a white background in JPEG
  context.fillRect(0, 0, width, height);
  context.drawImage(bitmap, 0, 0, width, height);
  bitmap.close();
  const out = await canvas.convertToBlob({ type: "image/jpeg", quality: 0.85 });
  return new Uint8Array(await out.arrayBuffer());
}
