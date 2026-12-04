import axios from 'axios';

const baseURL = import.meta.env.VITE_API_BASE_URL || '/api';
/** Timeout large : génération des questions au « Commencer » peut être longue côté WebSocket ; le proxy Vite aussi. Les prefs lobby (10/20, timer…) n’appellent pas l’IA. */
const api = axios.create({ baseURL, timeout: 180000 });

/** Base64(user:password) pour HTTP Basic sur les routes dashboard (hors soumission publique des réclamations). */
export const DASHBOARD_AUTH_STORAGE_KEY = 'sabaaDashboardAuth';

/** JWT compte application (inscription / connexion utilisateur), distinct du dashboard Basic. */
export const APP_AUTH_JWT_KEY = 'sabaaAppJwt';
export const APP_AUTH_USER_KEY = 'sabaaAppUser';
/** Une fois après connexion réussie : message « Connexion réussie » dans le menu (consommé au premier affichage). */
export const APP_WELCOME_FLASH_KEY = 'sabaaAppWelcomeFlash';
/** Identifiant stable navigateur pour quota MalekGPT invité (sans JWT). */
export const MALEK_GUEST_ID_KEY = 'malekGptGuestId';
export const QURAN_GUEST_ID_KEY = 'quranGuestId';
export const QURAN_RIWAYA_KEY = 'quranRiwaya';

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

/** JWT optionnel : /auth/* (hors register/login/verify), MalekGPT /ask, module Quran /quran/*. */
function appJwtOptionalPaths(config) {
  const u = (config.url || '').split('?')[0];
  if (u.startsWith('/auth/')) {
    const publicAuth = ['/auth/register', '/auth/login', '/auth/verify'];
    return !publicAuth.includes(u);
  }
  return u === '/ask' || u.startsWith('/quran/') || u.startsWith('/academy/');
}

/** 401 → déconnexion app uniquement pour les routes /auth qui exigent vraiment une session (pas /ask). */
function appAuthStrictSession401(config) {
  const u = (config.url || '').split('?')[0];
  if (u.startsWith('/academy/')) return true;
  if (!u.startsWith('/auth/')) return false;
  const publicAuth = ['/auth/register', '/auth/login', '/auth/verify'];
  return !publicAuth.includes(u);
}

api.interceptors.request.use((config) => {
  if (dashboardPathNeedsAuth(config)) {
    const token = sessionStorage.getItem(DASHBOARD_AUTH_STORAGE_KEY);
    if (token) {
      config.headers.Authorization = `Basic ${token}`;
    }
  }
  if (appJwtOptionalPaths(config)) {
    const jwt = localStorage.getItem(APP_AUTH_JWT_KEY);
    if (jwt) {
      config.headers.Authorization = `Bearer ${jwt}`;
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
      if (cfg && appAuthStrictSession401(cfg)) {
        localStorage.removeItem(APP_AUTH_JWT_KEY);
        localStorage.removeItem(APP_AUTH_USER_KEY);
        window.dispatchEvent(new Event('sabaa-app-logout'));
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

export function persistAppSession(token, user) {
  localStorage.setItem(APP_AUTH_JWT_KEY, token);
  if (user) {
    localStorage.setItem(APP_AUTH_USER_KEY, JSON.stringify(user));
  }
  window.dispatchEvent(new Event('sabaa-app-login'));
}

export function clearAppSession() {
  localStorage.removeItem(APP_AUTH_JWT_KEY);
  localStorage.removeItem(APP_AUTH_USER_KEY);
}

export function getStoredAppUser() {
  try {
    const raw = localStorage.getItem(APP_AUTH_USER_KEY);
    if (!raw) return null;
    return JSON.parse(raw);
  } catch {
    return null;
  }
}

export function logoutApp() {
  clearAppSession();
  window.dispatchEvent(new Event('sabaa-app-logout'));
}

/** Inscription : envoi du code e-mail (body conforme au backend). */
export const registerAppStart = async (payload) => (await api.post('/auth/register', payload)).data;

/** Validation du code + réception du JWT. */
export const verifyAppEmail = async (payload) => (await api.post('/auth/verify', payload)).data;

/** Connexion compte application (e-mail vérifié). */
export const loginApp = async (payload) => (await api.post('/auth/login', payload)).data;

export const getAppMe = async () => (await api.get('/auth/me')).data;

export const patchAppProfile = async (payload) => (await api.patch('/auth/profile', payload)).data;

export const requestAppPasswordChange = async () => (await api.post('/auth/password-change/request')).data;

export const confirmAppPasswordChange = async (payload) =>
  (await api.post('/auth/password-change/confirm', payload)).data;

export const startAppEmailChange = async (payload) => (await api.post('/auth/email-change/start', payload)).data;

export const verifyAppEmailChangeOld = async (payload) =>
  (await api.post('/auth/email-change/verify-old', payload)).data;

export const verifyAppEmailChangeNew = async (payload) =>
  (await api.post('/auth/email-change/verify-new', payload)).data;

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
export const loadQuestionBank = async (questionsPerLanguage = 50) =>
  (await api.post('/dashboard/question-bank/load', { questionsPerLanguage })).data;
export const updateBillingMode = async (mode) => (await api.post('/dashboard/billing-mode', { mode })).data;
export const updateQuranSettings = async (payload) => (await api.post('/dashboard/quran-settings', payload)).data;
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

/** MalekGPT — RAG sur les PDF `docs/` (peut prendre quelques secondes). JWT optionnel ; quota invité via X-Malek-Guest-Id. */
export const askMalekGpt = async (question) => {
  let guestId = localStorage.getItem(MALEK_GUEST_ID_KEY);
  if (!guestId) {
    guestId =
      typeof crypto !== 'undefined' && crypto.randomUUID
        ? crypto.randomUUID()
        : `g-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`;
    localStorage.setItem(MALEK_GUEST_ID_KEY, guestId);
  }
  return (
    await api.post('/ask', { question }, { headers: { 'X-Malek-Guest-Id': guestId } })
  ).data;
};

function ensureQuranGuestId() {
  let guestId = localStorage.getItem(QURAN_GUEST_ID_KEY);
  if (!guestId) {
    guestId =
      typeof crypto !== 'undefined' && crypto.randomUUID
        ? crypto.randomUUID()
        : `q-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`;
    localStorage.setItem(QURAN_GUEST_ID_KEY, guestId);
  }
  return guestId;
}

export const getQuranSurahs = async (riwaya = 'QALUN') =>
  (await api.get('/quran/surahs', { params: { riwaya } })).data;

export const getQuranConfig = async () => (await api.get('/quran/config')).data;

export const getQuranVerses = async (surahNumber, riwaya = 'QALUN') =>
  (await api.get(`/quran/surahs/${surahNumber}/verses`, { params: { riwaya } })).data;

export const startQuranSession = async (payload) => {
  const guestId = ensureQuranGuestId();
  return (
    await api.post('/quran/start', payload, { headers: { 'X-Quran-Guest-Id': guestId } })
  ).data;
};

export const analyzeQuranSession = async (sessionId, audioBlob, durationSeconds) => {
  const guestId = ensureQuranGuestId();
  const form = new FormData();
  form.append('audio', audioBlob, 'recitation.webm');
  return (
    await api.post('/quran/analyze', form, {
      params: { sessionId, durationSeconds },
      headers: {
        'X-Quran-Guest-Id': guestId,
      },
      timeout: 180000,
    })
  ).data;
};

export const getQuranHistory = async () => (await api.get('/quran/history')).data;

export const getQuranProgress = async () => (await api.get('/quran/progress')).data;

export const getQuranStatistics = async () => (await api.get('/quran/statistics')).data;

export const getAcademyMe = async () => (await api.get('/academy/me')).data;
export const getAcademyDashboard = async () => (await api.get('/academy/dashboard')).data;
export const getAcademySettings = async () => (await api.get('/academy/settings')).data;
export const createAcademyYear = async (payload) => (await api.post('/academy/years', payload)).data;
export const updateAcademyYear = async (id, payload) => (await api.put(`/academy/years/${id}`, payload)).data;
export const activateAcademyYear = async (id) => (await api.post(`/academy/years/${id}/activate`)).data;
export const deleteAcademyYear = async (id) => api.delete(`/academy/years/${id}`);
export const createAcademyLevel = async (payload) => (await api.post('/academy/levels', payload)).data;
export const updateAcademyLevel = async (id, payload) => (await api.put(`/academy/levels/${id}`, payload)).data;
export const deleteAcademyLevel = async (id) => api.delete(`/academy/levels/${id}`);
export const createAcademySubject = async (payload) => (await api.post('/academy/subjects', payload)).data;
export const updateAcademySubject = async (id, payload) => (await api.put(`/academy/subjects/${id}`, payload)).data;
export const deleteAcademySubject = async (id) => api.delete(`/academy/subjects/${id}`);
export const getAcademyPeople = async () => (await api.get('/academy/people')).data;
export const getAcademyDemoInfo = async () => (await api.get('/academy/demo-info')).data;
export const createAcademyFamily = async (payload) => (await api.post('/academy/families', payload)).data;
export const deleteAcademyFamily = async (id) => api.delete(`/academy/families/${id}`);
export const createAcademyTeacher = async (payload) => (await api.post('/academy/teachers', payload)).data;
export const deleteAcademyTeacher = async (id) => api.delete(`/academy/teachers/${id}`);
export const createAcademyClass = async (payload) => (await api.post('/academy/classes', payload)).data;
export const deleteAcademyClass = async (id) => api.delete(`/academy/classes/${id}`);
export const createAcademyStudent = async (payload) => (await api.post('/academy/students', payload)).data;
export const deleteAcademyStudent = async (id) => api.delete(`/academy/students/${id}`);
export const getAcademyOperations = async (params = {}) =>
  (await api.get('/academy/operations', { params })).data;
export const saveAcademyAttendance = async (payload) => (await api.post('/academy/attendance', payload)).data;
export const createAcademyTimetableSlot = async (payload) => (await api.post('/academy/timetable', payload)).data;
export const deleteAcademyTimetableSlot = async (id) => api.delete(`/academy/timetable/${id}`);
export const createAcademyHomework = async (payload) => (await api.post('/academy/homework', payload)).data;
export const deleteAcademyHomework = async (id) => api.delete(`/academy/homework/${id}`);
export const provisionTeacherAccount = async (id, payload) =>
  (await api.post(`/academy/teachers/${id}/account`, payload)).data;
export const getAcademyGrades = async (params = {}) => (await api.get('/academy/grades', { params })).data;
export const createAcademyGrade = async (payload) => (await api.post('/academy/grades', payload)).data;
export const deleteAcademyGrade = async (id) => api.delete(`/academy/grades/${id}`);
