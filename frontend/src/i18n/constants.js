export const UI_LANGUAGE_STORAGE_KEY = 'sabaaUiLanguage';

export const LANGUAGES = {
  FRENCH: 'FRENCH',
  ENGLISH: 'ENGLISH',
  ARABIC: 'ARABIC',
};

export const LANGUAGE_OPTIONS = [
  { value: LANGUAGES.FRENCH, label: 'Français' },
  { value: LANGUAGES.ARABIC, label: 'العربية' },
  { value: LANGUAGES.ENGLISH, label: 'English' },
];

export function normalizeLanguage(value) {
  const v = String(value || '').trim().toUpperCase();
  if (v === LANGUAGES.ENGLISH || v === LANGUAGES.ARABIC || v === LANGUAGES.FRENCH) {
    return v;
  }
  return LANGUAGES.FRENCH;
}
