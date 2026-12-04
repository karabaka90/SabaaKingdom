import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, resolve } from 'node:path';
import { DHIKR_CATALOG } from '../data/dhikrCatalog.js';
import { DhikrRecognitionEngine } from '../services/DhikrRecognitionEngine.js';
import { ADHKAR_CATEGORIES, ADHKAR_ITEMS, hasUnreviewedAdhkar, itemsForCategory } from '../data/adhkarCollection.js';

const here = dirname(fileURLToPath(import.meta.url));

test('catalogue du compteur : champs obligatoires et identifiants uniques', () => {
  const ids = new Set();
  for (const d of DHIKR_CATALOG) {
    assert.match(d.id, /^[a-z0-9-]+$/);
    assert.ok(!ids.has(d.id), `doublon ${d.id}`);
    ids.add(d.id);
    for (const field of ['ar', 'translit', 'fr', 'en', 'category']) assert.ok(d[field], `${d.id}.${field}`);
    assert.ok(d.variants.length > 0);
    assert.ok(d.goal === null || Number.isInteger(d.goal));
  }
  // Les 11 expressions exigées sont chacune reconnues comme UN seul dhikr (et le bon).
  const expected = {
    'سبحان الله': 'subhan-allah',
    'الحمد لله': 'alhamdulillah',
    'الله أكبر': 'allahu-akbar',
    'أستغفر الله': 'astaghfirullah',
    'لا إله إلا الله': 'la-ilaha-illallah',
    'لا حول ولا قوة إلا بالله': 'la-hawla',
    'سبحان الله وبحمده': 'subhan-allah-wa-bihamdih',
    'سبحان الله العظيم': 'subhan-allah-al-azim',
    'سبحان الله وبحمده سبحان الله العظيم': 'subhan-allah-bihamdih-al-azim',
    'أستغفر الله وأتوب إليه': 'astaghfirullah-wa-atubu',
    'اللهم صل وسلم على نبينا محمد': 'salat-nabi',
  };
  for (const [phrase, id] of Object.entries(expected)) {
    const engine = new DhikrRecognitionEngine({ now: () => 0 });
    const a = engine.ingestFinal(phrase, { resultIndex: 0 });
    const b = engine.flush();
    assert.deepEqual([...a.increments, ...b.increments], [{ dhikrId: id, n: 1 }], phrase);
  }  assert.equal(DHIKR_CATALOG.length, 11);
});

test('les identifiants du front sont EXACTEMENT ceux acceptés par le backend (liste blanche Java)', () => {
  const java = readFileSync(resolve(here, '../../../../../backend/src/main/java/com/sabaa/quiz/tassbi7/Tassbi7Text.java'), 'utf8');
  const block = java.slice(java.indexOf('DHIKR_IDS'), java.indexOf(');', java.indexOf('DHIKR_IDS')));
  const backendIds = [...block.matchAll(/"([a-z0-9-]+)"/g)].map((m) => m[1]).sort();
  assert.deepEqual(backendIds, DHIKR_CATALOG.map((d) => d.id).sort());
});

test('collection : 8 catégories, chaque catégorie contient au moins une invocation', () => {
  assert.equal(ADHKAR_CATEGORIES.length, 8);
  for (const c of ADHKAR_CATEGORIES) {
    assert.ok(itemsForCategory(c.id).length > 0, `catégorie vide : ${c.id}`);
  }
});

test('collection : jamais de référence ou de répétition inventée (champs vérifiables)', () => {
  const ids = new Set();
  for (const item of ADHKAR_ITEMS) {
    assert.ok(!ids.has(item.id), `doublon ${item.id}`);
    ids.add(item.id);
    assert.ok(item.ar.length > 0);
    assert.ok(item.reference && item.reference.trim().length > 5, `référence manquante : ${item.id}`);
    assert.ok(item.repeat === null || (Number.isInteger(item.repeat) && item.repeat > 0), `répétition invalide : ${item.id}`);
    assert.ok(item.categories.every((c) => ADHKAR_CATEGORIES.some((cat) => cat.id === c)));
    assert.equal(typeof item.reviewed, 'boolean');
  }
});

test('validation humaine : le bandeau « en relecture » reste actif tant que tout n\'est pas validé', () => {
  assert.equal(hasUnreviewedAdhkar(), ADHKAR_ITEMS.some((i) => i.reviewed === false));
});
