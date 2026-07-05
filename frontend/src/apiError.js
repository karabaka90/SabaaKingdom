/**
 * Message affichable à partir d'une erreur Axios / API Spring (ProblemDetail, etc.).
 */
export function extractApiError(err, fallback = 'Une erreur est survenue') {
  const data = err.response?.data;
  if (typeof data === 'string' && data.trim().length > 0) {
    return data.trim();
  }
  if (typeof data?.detail === 'string' && data.detail.length > 0) {
    return data.detail;
  }
  if (typeof data?.message === 'string' && data.message.length > 0) {
    return data.message;
  }
  if (typeof data?.error === 'string' && data.error.length > 0 && err.response?.status >= 400) {
    return data.error;
  }
  if (err.message === 'Network Error') {
    return 'Impossible de joindre l’API (réseau). En local : démarre le backend (port 8080 par défaut) et vérifie le proxy Vite. En production : vérifie VITE_API_BASE_URL.';
  }
  if (err.message) {
    return err.message;
  }
  return fallback;
}

/** Erreurs API connues (message backend FR) → clé i18n + code stable. */
const KNOWN_API_ERRORS = {
  "Limite gratuite atteinte aujourd'hui. Passe en Pro ou reviens demain.": {
    key: 'home.billingFreeLimit',
    code: 'BILLING_FREE_DAILY_LIMIT',
  },
};

/**
 * Résout une erreur API en message traduit (si connue) pour l'UI.
 * @returns {{ message: string, code: string | null }}
 */
export function resolveApiError(err, t, fallbackKey = 'home.errorDefault') {
  const raw = extractApiError(err, '');
  const known = KNOWN_API_ERRORS[raw];
  if (known) {
    return { message: t(known.key), code: known.code };
  }
  return { message: raw || t(fallbackKey), code: null };
}
