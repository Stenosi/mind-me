// The options page: the same settings as in the popup, on a page of their own.
import { applyTranslations, initI18n } from "../i18n/index.js";
import { applyTheme, watchSettings } from "../ui/theme.js";
import { mountSettings } from "../settings/settings.js";

await initI18n();
await applyTheme();
const root = document.getElementById("root");
root.hidden = true; // shown only once everything (the pressed buttons too) is in place
const settings = mountSettings(root);
applyTranslations();
await settings.refresh();
root.hidden = false;

// A change of language (made here or elsewhere) redraws all the texts.
watchSettings(async () => {
  await initI18n();
  applyTranslations();
  await settings.refresh();
});
