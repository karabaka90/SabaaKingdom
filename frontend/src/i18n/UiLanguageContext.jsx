import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { LANGUAGES, LANGUAGE_OPTIONS, UI_LANGUAGE_STORAGE_KEY, normalizeLanguage } from './constants.js';
import { translate } from './translate.js';
import { translations } from './translations.js';

const UiLanguageContext = createContext(null);

function readStoredLanguage() {
  try {
    return normalizeLanguage(localStorage.getItem(UI_LANGUAGE_STORAGE_KEY));
  } catch {
    return LANGUAGES.FRENCH;
  }
}

export function UiLanguageProvider({ children }) {
  const [language, setLanguageState] = useState(readStoredLanguage);

  const setLanguage = useCallback((next) => {
    const normalized = normalizeLanguage(next);
    setLanguageState(normalized);
    try {
      localStorage.setItem(UI_LANGUAGE_STORAGE_KEY, normalized);
    } catch {
      /* ignore */
    }
  }, []);

  useEffect(() => {
    const htmlLang = language === LANGUAGES.ARABIC ? 'ar' : language === LANGUAGES.ENGLISH ? 'en' : 'fr';
    document.documentElement.lang = htmlLang;
    document.documentElement.dir = language === LANGUAGES.ARABIC ? 'rtl' : 'ltr';
  }, [language]);

  const t = useCallback(
    (key, params) => translate(translations, language, key, params),
    [language],
  );

  const value = useMemo(
    () => ({ language, setLanguage, t, languageOptions: LANGUAGE_OPTIONS }),
    [language, setLanguage, t],
  );

  return <UiLanguageContext.Provider value={value}>{children}</UiLanguageContext.Provider>;
}

export function useUiLanguage() {
  const ctx = useContext(UiLanguageContext);
  if (!ctx) {
    throw new Error('useUiLanguage must be used within UiLanguageProvider');
  }
  return ctx;
}
