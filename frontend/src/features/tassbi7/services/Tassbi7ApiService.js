export class Tassbi7ApiError extends Error {
  constructor(status, code, { network = false } = {}) {
    super(code);
    this.name = 'Tassbi7ApiError';
    this.status = status;
    this.code = code;
    this.network = network;
  }
}

/**
 * Client HTTP du module (fetch natif, aucune dépendance). Le cookie de session anonyme (HttpOnly) est géré par le
 * navigateur : le code JavaScript ne le voit jamais. Aucun identifiant de membre/session n'est envoyé.
 * La session n'est créée qu'au premier appel collectif ; l'usage individuel n'appelle jamais le backend.
 *
 * @param {{baseUrl?: string, fetchImpl?: typeof fetch}} [options]
 */
export function createTassbi7Api({
  baseUrl = import.meta.env?.VITE_API_BASE_URL || '/api',
  fetchImpl = (...args) => fetch(...args),
} = {}) {
  const root = `${String(baseUrl).replace(/\/$/, '')}/tassbi7`;
  let sessionReady = false;

  async function raw(method, path, body, { keepalive = false } = {}) {
    const headers = { 'X-Tassbi7-Client': 'web' };
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    let res;
    try {
      res = await fetchImpl(`${root}${path}`, {
        method,
        credentials: 'include',
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
        keepalive,
      });
    } catch {
      throw new Tassbi7ApiError(0, 'NETWORK', { network: true });
    }
    let data = null;
    if (res.status !== 204) {
      try {
        data = await res.json();
      } catch {
        data = null;
      }
    }
    if (!res.ok) throw new Tassbi7ApiError(res.status, data?.code ?? 'ERROR');
    return data;
  }

  async function ensureSession() {
    if (sessionReady) return;
    await raw('POST', '/session');
    sessionReady = true;
  }

  async function call(method, path, body, options) {
    await ensureSession();
    try {
      return await raw(method, path, body, options);
    } catch (e) {
      if (e instanceof Tassbi7ApiError && e.status === 401) {
        sessionReady = false; // cookie expiré ou supprimé : on recrée une session une fois
        await ensureSession();
        return raw(method, path, body, options);
      }
      throw e;
    }
  }

  return {
    ensureSession,
    createGroup: (payload) => call('POST', '/groups', payload),
    joinGroup: (payload) => call('POST', '/groups/join', payload),
    getMembers: (groupId) => call('GET', `/groups/${encodeURIComponent(groupId)}/members`),
    getCounts: (groupId) => call('GET', `/groups/${encodeURIComponent(groupId)}/counts`),
    setSharing: (groupId, payload) => call('PUT', `/groups/${encodeURIComponent(groupId)}/membership`, payload),
    leaveGroup: (groupId) => call('DELETE', `/groups/${encodeURIComponent(groupId)}/membership`),
    syncCounts: (payload, options) => call('POST', '/counts/sync', payload, options),
    deleteMyCounts: () => call('DELETE', '/me/counts'),
  };
}

export const tassbi7Api = createTassbi7Api();
