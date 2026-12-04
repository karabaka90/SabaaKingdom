import test from 'node:test';
import assert from 'node:assert/strict';
import { DailyCounterService } from '../services/DailyCounterService.js';
import { createSafeStorage } from '../utils/storage.js';

function memoryStorage(initial = {}) {
  const data = new Map(Object.entries(initial));
  return {
    getItem: (k) => (data.has(k) ? data.get(k) : null),
    setItem: (k, v) => data.set(k, v),
    removeItem: (k) => data.delete(k),
    raw: data,
  };
}

function make(date = new Date(2026, 11, 4, 10, 0, 0), storage = memoryStorage()) {
  const clock = { date };
  const service = new DailyCounterService({ storage, now: () => clock.date, timezone: () => 'Europe/Paris' });
  return { service, clock, storage };
}

test('comptage manuel : chaque pression incrémente le dhikr sélectionné', () => {
  const { service } = make();
  service.increment('subhan-allah');
  service.increment('subhan-allah');
  service.increment('alhamdulillah');
  assert.equal(service.count('subhan-allah'), 2);
  assert.equal(service.count('alhamdulillah'), 1);
  assert.equal(service.total(), 3);
});

test('annuler le dernier comptage (manuel puis vocal en lot)', () => {
  const { service } = make();
  service.increment('subhan-allah');
  service.increment('alhamdulillah', 3); // lot vocal
  assert.equal(service.undo().id, 'alhamdulillah');
  assert.equal(service.count('alhamdulillah'), 0);
  assert.equal(service.undo().id, 'subhan-allah');
  assert.equal(service.undo(), null);
  assert.equal(service.total(), 0);
});

test('correction manuelle : jamais sous zéro, annulable', () => {
  const { service } = make();
  service.increment('subhan-allah', 2);
  service.adjust('subhan-allah', -5);
  assert.equal(service.count('subhan-allah'), 0);
  service.undo();
  assert.equal(service.count('subhan-allah'), 2);
});

test('persistance locale : rechargement du navigateur', () => {
  const { service, storage } = make();
  service.increment('allahu-akbar', 7);
  const reloaded = new DailyCounterService({ storage, now: () => new Date(2026, 11, 4, 11, 0), timezone: () => 'Europe/Paris' });
  assert.equal(reloaded.count('allahu-akbar'), 7);
});

test('passage à minuit : les compteurs repartent à zéro', () => {
  const { service, clock } = make(new Date(2026, 11, 4, 23, 59, 30));
  service.increment('subhan-allah', 10);
  clock.date = new Date(2026, 11, 5, 0, 0, 5);
  assert.equal(service.count('subhan-allah'), 0);
  assert.equal(service.total(), 0);
  assert.equal(service.getState().dayKey, '2026-12-05');
  assert.equal(service.canUndo(), false);
});

test('minuit : les zéros horodatés sont envoyés pour écraser la veille côté groupe', () => {
  const { service, clock } = make(new Date(2026, 11, 4, 23, 59, 30));
  service.increment('subhan-allah', 10);
  const before = service.snapshotForSync().entries[0].version;
  clock.date = new Date(2026, 11, 5, 0, 0, 5);
  const snap = service.snapshotForSync();
  assert.equal(snap.dayKey, '2026-12-05');
  assert.deepEqual(snap.entries.map((e) => [e.dhikrId, e.count]), [['subhan-allah', 0]]);
  assert.ok(snap.entries[0].version > before);
});

test('rechargement le lendemain : état périmé jamais repris', () => {
  const storage = memoryStorage();
  const a = new DailyCounterService({ storage, now: () => new Date(2026, 11, 4, 22, 0), timezone: () => 'Europe/Paris' });
  a.increment('subhan-allah', 5);
  const b = new DailyCounterService({ storage, now: () => new Date(2026, 11, 6, 8, 0), timezone: () => 'Europe/Paris' });
  assert.equal(b.total(), 0);
  assert.equal(b.getState().dayKey, '2026-12-06');
});

test('versions strictement croissantes même si l\'horloge recule (idempotence de synchronisation)', () => {
  const { service, clock } = make();
  service.increment('subhan-allah');
  const v1 = service.snapshotForSync().entries[0].version;
  clock.date = new Date(2026, 11, 4, 9, 0, 0); // horloge en arrière
  service.increment('subhan-allah');
  const v2 = service.snapshotForSync().entries[0].version;
  assert.ok(v2 > v1);
});

test('abonnement aux changements', () => {
  const { service } = make();
  let calls = 0;
  const off = service.subscribe(() => (calls += 1));
  service.increment('subhan-allah');
  service.undo();
  off();
  service.increment('subhan-allah');
  assert.equal(calls, 2);
});

test('stockage indisponible : repli mémoire, le compteur fonctionne toujours', () => {
  const broken = {
    getItem() {
      throw new Error('denied');
    },
    setItem() {
      throw new Error('denied');
    },
    removeItem() {},
  };
  const service = new DailyCounterService({ storage: createSafeStorage(broken), now: () => new Date(2026, 11, 4), timezone: () => 'UTC' });
  service.increment('subhan-allah', 3);
  assert.equal(service.count('subhan-allah'), 3);
});

test('mode hors ligne : aucun appel réseau pendant le comptage', () => {
  const originalFetch = globalThis.fetch;
  let fetched = 0;
  globalThis.fetch = () => {
    fetched += 1;
    return Promise.reject(new Error('offline'));
  };
  try {
    const { service } = make();
    for (let i = 0; i < 50; i += 1) service.increment('subhan-allah');
    assert.equal(service.total(), 50);
    assert.equal(fetched, 0);
  } finally {
    globalThis.fetch = originalFetch;
  }
});
