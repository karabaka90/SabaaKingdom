import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import { ADHKAR_ITEMS } from '../data/adhkarCollection.js';
import { DHIKR_CATALOG } from '../data/dhikrCatalog.js';
import {
  HADITH_CATALOG,
  HADITH_COLLECTIONS,
  collectionName,
  getHadith,
  hadithNarrator,
  hadithTranslation,
  hadithsForDhikr,
  isDisplayable,
} from '../data/hadithCatalog.js';
import { tassbi7Ar, tassbi7En, tassbi7Fr } from '../data/uiStrings.js';

const REQUIRED = [
  'id', 'arabicText', 'translationFr', 'translationEn', 'narratorAr', 'narratorFr', 'narratorEn',
  'collection', 'reference', 'authenticity', 'sourceUrl', 'isExcerpt', 'recommendedDailyCount',
  'repetitionContext', 'relatedDhikrIds',
];
const ARABIC = /[\u0600-\u06FF]/;

test('chaque dhikr du catalogue possède au moins un hadith authentique affichable', () => {
  for (const d of DHIKR_CATALOG) {
    assert.ok(hadithsForDhikr(d).length >= 1, `aucun hadith pour ${d.id}`);
  }
});

test('structure : tous les champs requis, identifiants stables et uniques, pas de texte dupliqué', () => {
  const ids = new Set();
  const texts = new Set();
  for (const h of HADITH_CATALOG) {
    for (const k of REQUIRED) assert.ok(k in h, `${h.id} : champ manquant ${k}`);
    assert.match(h.id, /^hadith-(muslim|bukhari)-\d+[a-z]?$/);
    assert.ok(!ids.has(h.id), `id dupliqué ${h.id}`);
    assert.ok(!texts.has(h.arabicText), `texte dupliqué ${h.id}`);
    ids.add(h.id);
    texts.add(h.arabicText);
    assert.ok(ARABIC.test(h.arabicText) && ARABIC.test(h.narratorAr));
    assert.equal(h.authenticity, 'sahih');
    assert.ok(HADITH_COLLECTIONS[h.collection]);
    assert.equal(h.sourceUrl, `https://sunnah.com/${h.collection}:${h.reference}`, `${h.id} : lien incohérent avec la référence`);
    assert.equal(typeof h.isExcerpt, 'boolean');
    assert.ok(h.translationFr && h.translationEn);
  }
});

test('associations : hadithIds (dhikr) et relatedDhikrIds (hadith) sont exactement cohérents', () => {
  const dhikrIds = new Set(DHIKR_CATALOG.map((d) => d.id));
  for (const d of DHIKR_CATALOG) {
    for (const hid of d.hadithIds ?? []) {
      const h = getHadith(hid);
      assert.ok(h, `${d.id} référence un hadith inconnu ${hid}`);
      assert.ok(h.relatedDhikrIds.includes(d.id), `${hid} ne liste pas ${d.id}`);
    }
  }
  for (const h of HADITH_CATALOG) {
    for (const did of h.relatedDhikrIds) {
      assert.ok(dhikrIds.has(did), `${h.id} : dhikr inconnu ${did}`);
      assert.ok(DHIKR_CATALOG.find((d) => d.id === did).hadithIds.includes(h.id), `${did} ne liste pas ${h.id}`);
    }
  }
});

test('références exactes et association attendue (vérifiées sur sunnah.com le 2026-12-04)', () => {
  const expected = {
    'subhan-allah': ['hadith-muslim-2137a'],
    alhamdulillah: ['hadith-muslim-2137a', 'hadith-muslim-223'],
    'allahu-akbar': ['hadith-muslim-2137a'],
    'la-ilaha-illallah': ['hadith-muslim-2137a'],
    astaghfirullah: ['hadith-muslim-2702a'],
    'la-hawla': ['hadith-bukhari-6384'],
    'subhan-allah-wa-bihamdih': ['hadith-bukhari-6405', 'hadith-bukhari-6406'],
    'subhan-allah-al-azim': ['hadith-bukhari-6406'],
    'subhan-allah-bihamdih-al-azim': ['hadith-bukhari-6406'],
    'astaghfirullah-wa-atubu': ['hadith-bukhari-6307'],
    'salat-nabi': ['hadith-muslim-408'],
  };
  for (const [dhikrId, hadithIds] of Object.entries(expected)) {
    assert.deepEqual(DHIKR_CATALOG.find((d) => d.id === dhikrId).hadithIds, hadithIds, dhikrId);
  }
});

test('objectifs religieux : uniquement si la source cite un nombre ; jamais 70 ; jamais de blocage', () => {
  const withGoal = HADITH_CATALOG.filter((h) => h.recommendedDailyCount !== null).map((h) => [h.id, h.recommendedDailyCount]);
  assert.deepEqual(withGoal.sort(), [['hadith-bukhari-6405', 100], ['hadith-muslim-2702a', 100]]);
  assert.equal(getHadith('hadith-bukhari-6307').recommendedDailyCount, null); // « plus de soixante-dix »
  assert.ok(getHadith('hadith-bukhari-6307').arabicText.includes('أَكْثَرَ مِنْ سَبْعِينَ'));
});

test('extraits signalés ; hadith 408 : portée générale ; rapporteurs corrects', () => {
  const excerpts = HADITH_CATALOG.filter((h) => h.isExcerpt).map((h) => h.id).sort();
  assert.deepEqual(excerpts, ['hadith-bukhari-6384', 'hadith-muslim-2137a', 'hadith-muslim-223', 'hadith-muslim-2702a']);
  assert.equal(getHadith('hadith-muslim-408').scopeNote, 'general-salat');
  assert.equal(getHadith('hadith-muslim-2137a').narratorFr, 'Samura ibn Jundub');
  assert.equal(getHadith('hadith-bukhari-6384').narratorAr, 'أبو موسى الأشعري');
});

test('un hadith sans source vérifiée n\'est jamais affichable', () => {
  const h = { ...HADITH_CATALOG[0], sourceChecked: null };
  assert.equal(isDisplayable(h), false);
  assert.equal(isDisplayable(HADITH_CATALOG[0]), true);
  assert.deepEqual(hadithsForDhikr({ hadithIds: ['inconnu'] }), []);
  assert.deepEqual(hadithsForDhikr({}), []);
});

test('langue : arabe sans traduction, narrateur et recueil localisés', () => {
  const h = getHadith('hadith-muslim-408');
  assert.equal(hadithTranslation(h, 'ARABIC'), '');
  assert.match(hadithTranslation(h, 'FRENCH'), /Allah prie sur lui dix fois/);
  assert.match(hadithTranslation(h, 'ENGLISH'), /ten times/);
  assert.equal(hadithNarrator(h, 'ARABIC'), 'أبو هريرة');
  assert.equal(collectionName(h, 'ARABIC'), 'صحيح مسلم');
  assert.equal(collectionName(h, 'FRENCH'), 'Sahih Muslim');
});

test('textes d\'interface : mêmes clés dans les 3 langues, titres exigés, aucun calcul de récompense', () => {
  assert.deepEqual(Object.keys(tassbi7Fr.virtue).sort(), Object.keys(tassbi7En.virtue).sort());
  assert.deepEqual(Object.keys(tassbi7Fr.virtue).sort(), Object.keys(tassbi7Ar.virtue).sort());
  assert.equal(tassbi7Ar.virtue.title, 'فضل هذا الذكر');
  assert.equal(tassbi7Fr.virtue.title, 'Le mérite de ce dhikr');
  assert.equal(tassbi7En.virtue.title, 'The virtue of this dhikr');
  for (const v of [tassbi7Fr.virtue, tassbi7En.virtue, tassbi7Ar.virtue]) {
    assert.ok(!/hassanat|hasanat|حسنات|points?\b/i.test(JSON.stringify(v)));
  }
});

test('catalogue embarqué : aucun appel réseau dans les données', () => {
  const src = readFileSync(new URL('../data/hadithCatalog.js', import.meta.url), 'utf8');
  assert.ok(!/fetch\(|XMLHttpRequest|WebSocket/.test(src));
  assert.ok(!/^import\s/m.test(src), 'le catalogue ne dépend d\'aucun module');
});

test('adhkar : versets coraniques distingués des hadiths (sourate + versets)', () => {
  for (const item of ADHKAR_ITEMS) {
    assert.ok(['quran', 'hadith'].includes(item.sourceType), `${item.id} : sourceType manquant`);
    if (item.sourceType === 'quran') {
      assert.ok(item.quranRef && item.quranRef.surah > 0 && item.quranRef.from <= item.quranRef.to, item.id);
    } else {
      assert.equal(item.quranRef, undefined);
    }
  }
  const byId = Object.fromEntries(ADHKAR_ITEMS.map((i) => [i.id, i.quranRef]));
  assert.deepEqual([byId['ayat-al-kursi'].surah, byId['ayat-al-kursi'].from, byId['ayat-al-kursi'].to], [2, 255, 255]);
  assert.deepEqual([byId['surah-ikhlas'].surah, byId['surah-ikhlas'].to], [112, 4]);
  assert.deepEqual([byId['surah-falaq'].surah, byId['surah-falaq'].to], [113, 5]);
  assert.deepEqual([byId['surah-nas'].surah, byId['surah-nas'].to], [114, 6]);
});
