import axios from 'axios';

const baseURL = import.meta.env.VITE_API_BASE_URL || '/api';
/** Timeout large : génération des questions au « Commencer » peut être longue côté WebSocket ; le proxy Vite aussi. Les prefs lobby (10/20, timer…) n’appellent pas l’IA. */
const api = axios.create({ baseURL, timeout: 180000 });

/** Base64(user:password) pour HTTP Basic sur les routes dashboard (hors soumission publique des réclamations). */
export const DASHBOARD_AUTH_STORAGE_KEY = 'sabaaDashboardAuth';

/** Base64 des octets UTF-8 de `user:pass` — aligné sur Spring Security 6 (décodage UTF-8). `btoa` seul échoue avec accents. */
function encodeBasicCredentials(username, password) {
  const raw = `${username}:${password}`;
  const bytes = new TextEncoder().encode(raw);
  let binary = '';
  for (let i = 0; i < bytes.length; i += 1) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary);
}

function dashboardPathNeedsAuth(config) {
  const u = (config.url || '').split('?')[0];
  if (!u.startsWith('/dashboard')) return false;
  if (u === '/dashboard/claims' && String(config.method || 'get').toLowerCase() === 'post') return false;
  return true;
}

api.interceptors.request.use((config) => {
  if (dashboardPathNeedsAuth(config)) {
    const token = sessionStorage.getItem(DASHBOARD_AUTH_STORAGE_KEY);
    if (token) {
      config.headers.Authorization = `Basic ${token}`;
    }
  }
  return config;
});

api.interceptors.response.use(
  (r) => r,
  (error) => {
    if (error.response?.status === 401) {
      const cfg = error.config;
      if (cfg && dashboardPathNeedsAuth(cfg)) {
        sessionStorage.removeItem(DASHBOARD_AUTH_STORAGE_KEY);
        window.dispatchEvent(new Event('sabaa-dashboard-logout'));
      }
    }
    return Promise.reject(error);
  }
);

export const createSession = async (payload) => (await api.post('/sessions', payload)).data;
export const joinSession = async (sessionId, payload) => (await api.post(`/sessions/${sessionId}/join`, payload)).data;
export const getSessionLobby = async (sessionId) => (await api.get(`/sessions/${sessionId}/lobby`)).data;
export const updateSessionPreferences = async (sessionId, payload) =>
  api.post(`/sessions/${sessionId}/preferences`, payload);
export const getDashboard = async () => (await api.get('/dashboard')).data;

/** Connexion dashboard : efface l’ancien jeton, teste les identifiants, ne persiste qu’en cas de succès. */
export async function loginDashboard(username, password) {
  const user = String(username ?? '').trim();
  const pass = String(password ?? '').trim();
  sessionStorage.removeItem(DASHBOARD_AUTH_STORAGE_KEY);
  const token = encodeBasicCredentials(user, pass);
  sessionStorage.setItem(DASHBOARD_AUTH_STORAGE_KEY, token);
  try {
    const data = await getDashboard();
    return data;
  } catch (e) {
    sessionStorage.removeItem(DASHBOARD_AUTH_STORAGE_KEY);
    throw e;
  }
}
export const updateGenerationMode = async (mode) => (await api.post('/dashboard/generation-mode', { mode })).data;
export const updateBillingMode = async (mode) => (await api.post('/dashboard/billing-mode', { mode })).data;
export const submitClaim = async (payload) => (await api.post('/dashboard/claims', payload)).data;
export const markClaimRead = async (claimId) => (await api.post('/dashboard/claims/read', { claimId })).data;

/** Signalement lié à une question de la banque (ID base). Body : { questionId?, reporterEmail, reportText } */
export const submitQuestionReport = async (questionId, payload) =>
  (await api.post(`/generated-questions/${questionId}/reports`, payload)).data;

export const getGeneratedQuestionForEdit = async (questionId) =>
  (await api.get(`/dashboard/generated-questions/${questionId}`)).data;

export const correctGeneratedQuestion = async (questionId, payload) =>
  (await api.post(`/dashboard/generated-questions/${questionId}/correct`, payload)).data;

export const markQuestionReportRead = async (reportId) =>
  (await api.post(`/dashboard/question-reports/${reportId}/read`)).data;
export const getBillingMe = async (accountId) => (await api.get('/billing/me', { params: { accountId } })).data;
export const getBillingConfig = async () => (await api.get('/billing/config')).data;
export const billingLogin = async (payload) => (await api.post('/billing/login', payload)).data;
export const createSubscriptionCheckout = async (payload) => (await api.post('/billing/checkout/subscription', payload)).data;
export const createCreditsCheckout = async (payload) => (await api.post('/billing/checkout/credits', payload)).data;

/** MalekGPT — RAG sur les PDF `docs/` (peut prendre quelques secondes). */
export const askMalekGpt = async (question) => (await api.post('/ask', { question })).data;
