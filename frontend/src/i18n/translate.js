import { LANGUAGES, normalizeLanguage } from './constants.js';

export function interpolate(template, params) {
  if (!params) return template;
  return template.replace(/\{\{(\w+)\}\}/g, (_, key) => {
    const value = params[key];
    return value == null ? '' : String(value);
  });
}

export function translate(translations, language, key, params) {
  const lang = normalizeLanguage(language);
  const parts = key.split('.');
  let node = translations[lang] ?? translations[LANGUAGES.FRENCH];
  for (const part of parts) {
    node = node?.[part];
    if (node == null) {
      node = translations[LANGUAGES.FRENCH];
      for (const fallbackPart of parts) {
        node = node?.[fallbackPart];
        if (node == null) return key;
      }
      break;
    }
  }
  if (typeof node !== 'string') return key;
  return interpolate(node, params);
}
