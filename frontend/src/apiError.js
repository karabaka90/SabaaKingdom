/**
 * Message affichable à partir d'une erreur Axios / API Spring (ProblemDetail, etc.).
 */
export function extractApiError(err, fallback = 'Une erreur est survenue') {
  const data = err.response?.data;
  if (typeof data?.detail === 'string' && data.detail.length > 0) {
    return data.detail;
  }
  if (typeof data?.message === 'string' && data.message.length > 0) {
    return data.message;
  }
  if (err.message === 'Network Error') {
    return 'Impossible de joindre l’API (réseau). En local : démarre le backend (port 8080 par défaut) et vérifie le proxy Vite. En production : vérifie VITE_API_BASE_URL.';
  }
  if (err.message) {
    return err.message;
  }
  return fallback;
}
