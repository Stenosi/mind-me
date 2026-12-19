// The theme setting: "system" follows the browser/computer; "light" or "dark" is the user's choice, kept in storage.
export async function applyTheme() {
  const { theme } = await chrome.storage.local.get({ theme: "system" });
  const root = document.documentElement;
  if (theme === "light" || theme === "dark") root.dataset.theme = theme;
  else delete root.dataset.theme;
  return theme;
}

/** Keeps an open page in step when the setting is changed elsewhere (for example in the settings page). */
export function watchSettings(onChange) {
  chrome.storage.onChanged.addListener((changes, area) => {
    if (area !== "local") return;
    if (changes.theme) applyTheme();
    if (changes.language || changes.theme) onChange?.();
  });
}
