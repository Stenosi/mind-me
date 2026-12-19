import en from "./en.js";
import it from "./it.js";

const dictionaries = { en, it };
let current = "en";

/** "auto" follows the browser's language; anything unknown falls back to English. */
export function resolveLanguage(preference, browserLanguage) {
  if (preference === "en" || preference === "it") return preference;
  return String(browserLanguage || "").toLowerCase().startsWith("it") ? "it" : "en";
}

/** Reads the saved language setting. Call once before showing any text. */
export async function initI18n() {
  const { language } = await chrome.storage.local.get({ language: "auto" });
  current = resolveLanguage(language, chrome.i18n.getUILanguage());
  if (typeof document !== "undefined") document.documentElement.lang = current;
  return current;
}

/** The text for [key]; %1$s, %2$d... are replaced by [values] in order. */
export function t(key, ...values) {
  const text = dictionaries[current][key] ?? dictionaries.en[key] ?? key;
  return text.replace(/%(\d+)\$[sd]/g, (_, n) => String(values[Number(n) - 1] ?? ""));
}

/** Fills every element marked data-i18n (text), data-i18n-placeholder, data-i18n-title and data-i18n-aria. */
export function applyTranslations(root = document) {
  for (const el of root.querySelectorAll("[data-i18n]")) el.textContent = t(el.dataset.i18n);
  for (const el of root.querySelectorAll("[data-i18n-placeholder]")) el.placeholder = t(el.dataset.i18nPlaceholder);
  for (const el of root.querySelectorAll("[data-i18n-title]")) el.title = t(el.dataset.i18nTitle);
  for (const el of root.querySelectorAll("[data-i18n-aria]")) el.setAttribute("aria-label", t(el.dataset.i18nAria));
}
