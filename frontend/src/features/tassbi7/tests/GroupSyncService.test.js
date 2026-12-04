import test from 'node:test';
import assert from 'node:assert/strict';
import { GroupSyncService } from '../services/GroupSyncService.js';
import { DailyCounterService } from '../services/DailyCounterService.js';
import { Tassbi7ApiError, createTassbi7Api } from '../services/Tassbi7ApiService.js';

function memoryStorage() {
  const m = new Map();
  return { getItem: (k) => (m.has(k) ? m.get(k) : null), setItem: (k, v) => m.set(k, v), removeItem: (k) => m.delete(k) };
}

function build({ sharing = true, api } = {}) {
  const date = { now: new Date(2026, 11, 4, 10, 0, 0) };
  const counters = new DailyCounterService({ storage: memoryStorage(), now: () => date.now, timezone: () => 'Europe/Paris' });
  const calls = [];
  const fakeApi = api ?? { syncCounts: async (payload) => { calls.push(payload); return { groupsSynced: 1 }; } };
  const timers = {
    pending: [],
    set(fn, ms) { this.pending.push({ fn, ms }); return this.pending.length; },
    clear() { this.pending = []; },
  };
  const sync = new GroupSyncService({
    api: fakeApi,
    counters,
    groupsStore: { list: () => (sharing ? [{ id: 'g1', sharing: true }] : [{ id: 'g1', sharing: false }]) },
    timers,
    isOnline: () => true,
  });
  return { sync, counters, calls, timers, date };
}

test('usage individuel : aucune requête, aucun timer, sans groupe partagé', async () => {
  const { sync, counters, calls, timers } = build({ sharing: false });
  counters.increment('subhan-allah');
  sync.markDirty();
  assert.equal(timers.pending.length, 0);
  assert.equal(await sync.flush(), 'skipped');
  assert.equal(calls.length, 0);
});

test('regroupement : 100 pressions = 1 seule requête', async () => {
  const { sync, counters, calls, timers } = build();
  for (let i = 0; i < 100; i += 1) {
    counters.increment('subhan-allah');
    sync.markDirty();
  }
  assert.equal(timers.pending.length, 1); // un seul timer en attente (debounce)
  await sync.flush();
  assert.equal(calls.length, 1);
  assert.equal(calls[0].entries[0].count, 100);
  assert.equal(calls[0].dayKey, '2026-12-04');
});

test('envoie un instantané complet (le serveur est idempotent par version)', async () => {
  const { sync, counters, calls } = build();
  counters.increment('subhan-allah', 3);
  counters.increment('alhamdulillah', 2);
  sync.markDirty();
  await sync.flush();
  assert.deepEqual(calls[0].entries.map((e) => [e.dhikrId, e.count]).sort(), [['alhamdulillah', 2], ['subhan-allah', 3]]);
  assert.ok(calls[0].entries.every((e) => e.version > 0));
});

test('reconnexion réseau : les données restent locales puis sont envoyées (backoff)', async () => {
  let online = false;
  const calls = [];
  const api = {
    syncCounts: async (p) => {
      if (!online) throw new Tassbi7ApiError(0, 'NETWORK', { network: true });
      calls.push(p);
    },
  };
  const { sync, counters, timers } = build({ api });
  counters.increment('subhan-allah', 4);
  sync.markDirty();
  assert.equal(await sync.flush(), 'retry');
  assert.equal(sync.dirty, true);
  assert.equal(timers.pending.at(-1).ms, 3000);
  assert.equal(await sync.flush(), 'retry');
  assert.equal(timers.pending.at(-1).ms, 6000); // backoff exponentiel
  online = true;
  assert.equal(await sync.flush(), 'ok');
  assert.equal(calls.length, 1);
  assert.equal(calls[0].entries[0].count, 4);
  assert.equal(sync.dirty, false);
});

test('hors ligne déclaré : pas de requête tentée', async () => {
  const { counters, calls } = build();
  const offline = new GroupSyncService({
    api: { syncCounts: async (p) => calls.push(p) },
    counters,
    groupsStore: { list: () => [{ id: 'g', sharing: true }] },
    timers: { set: () => 1, clear() {} },
    isOnline: () => false,
  });
  counters.increment('subhan-allah');
  offline.markDirty();
  assert.equal(await offline.flush(), 'offline');
  assert.equal(calls.length, 0);
});

test('jour expiré (minuit passé) : on relit le jour local et on renvoie, jamais la veille', async () => {
  const sent = [];
  let first = true;
  const { sync, counters, timers, date } = build({
    api: {
      syncCounts: async (p) => {
        sent.push(p);
        if (first) {
          first = false;
          throw new Tassbi7ApiError(409, 'DAY_EXPIRED');
        }
      },
    },
  });
  counters.increment('subhan-allah', 5);
  sync.markDirty();
  date.now = new Date(2026, 11, 5, 0, 0, 3); // minuit passé pendant l'envoi
  assert.equal(await sync.flush(), 'day-expired');
  assert.equal(timers.pending.at(-1).ms, 0);
  assert.equal(await sync.flush(), 'ok');
  assert.equal(sent.at(-1).dayKey, '2026-12-05');
  assert.equal(sent.at(-1).entries[0].count, 0);
});

test('erreur client 4xx : on n\'insiste pas', async () => {
  const { sync, counters } = build({ api: { syncCounts: async () => { throw new Tassbi7ApiError(400, 'INVALID_REQUEST'); } } });
  counters.increment('subhan-allah');
  sync.markDirty();
  assert.equal(await sync.flush(), 'error');
  assert.equal(sync.dirty, false);
});

test('API : session créée au premier appel collectif seulement, cookies inclus, en-tête client', async () => {
  const seen = [];
  const fetchImpl = async (url, init) => {
    seen.push({ url, init });
    return { ok: true, status: url.endsWith('/session') ? 200 : 201, json: async () => ({ groupId: 'g1' }) };
  };
  const api = createTassbi7Api({ baseUrl: '/api', fetchImpl });
  assert.equal(seen.length, 0); // rien tant qu'aucune fonction collective n'est utilisée
  await api.createGroup({ name: 'Amis' });
  await api.getCounts('g1');
  assert.deepEqual(seen.map((s) => s.url), ['/api/tassbi7/session', '/api/tassbi7/groups', '/api/tassbi7/groups/g1/counts']);
  assert.ok(seen.every((s) => s.init.credentials === 'include' && s.init.headers['X-Tassbi7-Client'] === 'web'));
});

test('API : session expirée (401) recréée une fois puis requête rejouée', async () => {
  let attempts = 0;
  const fetchImpl = async (url) => {
    if (url.endsWith('/session')) return { ok: true, status: 200, json: async () => ({}) };
    attempts += 1;
    if (attempts === 1) return { ok: false, status: 401, json: async () => ({ code: 'SESSION_REQUIRED' }) };
    return { ok: true, status: 200, json: async () => ({ ok: 1 }) };
  };
  const api = createTassbi7Api({ baseUrl: '/api', fetchImpl });
  assert.deepEqual(await api.getMembers('g1'), { ok: 1 });
  assert.equal(attempts, 2);
});

test('API : erreur réseau typée', async () => {
  const api = createTassbi7Api({ baseUrl: '/api', fetchImpl: async () => { throw new TypeError('Failed to fetch'); } });
  await assert.rejects(() => api.ensureSession(), (e) => e instanceof Tassbi7ApiError && e.network === true);
});
