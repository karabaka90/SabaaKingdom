import axios from 'axios';

const baseURL = import.meta.env.VITE_API_BASE_URL || '/api';
/** Timeout large : génération des questions au « Commencer » peut être longue côté WebSocket ; le proxy Vite aussi. Les prefs lobby (10/20, timer…) n’appellent pas l’IA. */
const api = axios.create({ baseURL, timeout: 180000 });

export const createSession = async (payload) => (await api.post('/sessions', payload)).data;
export const joinSession = async (sessionId, payload) => (await api.post(`/sessions/${sessionId}/join`, payload)).data;
export const getSessionLobby = async (sessionId) => (await api.get(`/sessions/${sessionId}/lobby`)).data;
export const updateSessionPreferences = async (sessionId, payload) =>
  api.post(`/sessions/${sessionId}/preferences`, payload);
export const getDashboard = async () => (await api.get('/dashboard')).data;
export const updateGenerationMode = async (mode) => (await api.post('/dashboard/generation-mode', { mode })).data;
export const updateBillingMode = async (mode) => (await api.post('/dashboard/billing-mode', { mode })).data;
export const submitClaim = async (payload) => (await api.post('/dashboard/claims', payload)).data;
export const markClaimRead = async (claimId) => (await api.post('/dashboard/claims/read', { claimId })).data;
export const getBillingMe = async (accountId) => (await api.get('/billing/me', { params: { accountId } })).data;
export const getBillingConfig = async () => (await api.get('/billing/config')).data;
export const billingLogin = async (payload) => (await api.post('/billing/login', payload)).data;
export const createSubscriptionCheckout = async (payload) => (await api.post('/billing/checkout/subscription', payload)).data;
export const createCreditsCheckout = async (payload) => (await api.post('/billing/checkout/credits', payload)).data;

/** MalekGPT — RAG sur les PDF `docs/` (peut prendre quelques secondes). */
export const askMalekGpt = async (question) => (await api.post('/ask', { question })).data;
