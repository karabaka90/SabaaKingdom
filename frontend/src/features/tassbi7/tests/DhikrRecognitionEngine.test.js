import test from 'node:test';
import assert from 'node:assert/strict';
import { DhikrRecognitionEngine } from '../services/DhikrRecognitionEngine.js';
import { normalizeArabic, tokenize } from '../utils/arabic.js';

/** Horloge contrôlable : tout le moteur est déterministe. */
function setup(options = {}) {
  const clock = { t: 0 };
  const engine = new DhikrRecognitionEngine({ now: () => clock.t, ...options });
  const totals = {};
  const apply = (res) => {
    for (const { dhikrId, n } of res.increments) totals[dhikrId] = (totals[dhikrId] ?? 0) + n;
  };
  return {
    engine,
    clock,
    totals,
    final: (text, meta) => apply(engine.ingestFinal(text, meta)),
    tick: () => apply(engine.tick()),
    flush: () => apply(engine.flush()),
  };
}

test('normalisation : diacritiques, alef, ya, ta marbuta, tatweel, ponctuation', () => {
  assert.equal(normalizeArabic('سُبْحَانَ اللَّهِ'), 'سبحان الله');
  assert.equal(normalizeArabic('أَسْتَغْفِرُ اللّٰهَ'), 'استغفر الله');
  assert.equal(normalizeArabic('إلى الصلاة،  و… الله!'), 'الي الصلاه و الله');
  assert.equal(normalizeArabic('سبحـــان'), 'سبحان');
  assert.equal(normalizeArabic('ﷲ'), 'الله'); // forme de présentation NFKC
  assert.deepEqual(tokenize('و بحمده'), ['بحمده']);
});

test('comptage manuel du moteur : une expression connue = +1 dans sa catégorie', () => {
  const s = setup();
  s.final('الله أكبر');
  s.flush();
  assert.deepEqual(s.totals, { 'allahu-akbar': 1 });
});

test('mode intelligent : exemple du cahier des charges (+3 / +1 / +2 = 6)', () => {
  const s = setup();
  s.final('سبحان الله سبحان الله سبحان الله أستغفر الله الحمد لله الحمد لله');
  s.flush();
  assert.deepEqual(s.totals, { 'subhan-allah': 3, astaghfirullah: 1, alhamdulillah: 2 });
  assert.equal(Object.values(s.totals).reduce((a, b) => a + b, 0), 6);
});

test('répétitions identiques consécutives (avec diacritiques)', () => {
  const s = setup();
  s.final('سُبْحَانَ اللَّهِ سُبْحَانَ اللَّهِ سُبْحَانَ اللَّهِ سُبْحَانَ اللَّهِ');
  s.flush();
  assert.equal(s.totals['subhan-allah'], 4);
});

test('expression longue prioritaire : « سبحان الله وبحمده » ne compte PAS « سبحان الله »', () => {
  const s = setup();
  s.final('سبحان الله وبحمده');
  s.flush();
  assert.deepEqual(s.totals, { 'subhan-allah-wa-bihamdih': 1 });
});

test('« و » séparé par la dictée (« و بحمده ») reste une seule expression', () => {
  const s = setup();
  s.final('سبحان الله و بحمده');
  s.flush();
  assert.deepEqual(s.totals, { 'subhan-allah-wa-bihamdih': 1 });
});

test('expression composée la plus longue : « سبحان الله وبحمده سبحان الله العظيم »', () => {
  const s = setup();
  s.final('سبحان الله وبحمده سبحان الله العظيم');
  s.flush();
  assert.deepEqual(s.totals, { 'subhan-allah-bihamdih-al-azim': 1 });
});

test('expressions courtes et longues mélangées', () => {
  const s = setup();
  s.final('استغفر الله واتوب اليه استغفر الله الله اكبر سبحان الله العظيم');
  s.flush();
  assert.deepEqual(s.totals, { 'astaghfirullah-wa-atubu': 1, astaghfirullah: 1, 'allahu-akbar': 1, 'subhan-allah-al-azim': 1 });
});

test('expression répartie sur plusieurs segments finals (buffer)', () => {
  const s = setup();
  s.final('سبحان الله', { resultIndex: 0 });
  assert.deepEqual(s.totals, {}); // retenu : pourrait devenir « وبحمده »
  assert.equal(s.engine.pending, 'سبحان الله');
  s.clock.t = 600;
  s.final('وبحمده', { resultIndex: 1 });
  s.flush();
  assert.deepEqual(s.totals, { 'subhan-allah-wa-bihamdih': 1 });
});

test('expression composée répartie sur trois segments', () => {
  const s = setup();
  s.final('سبحان الله وبحمده', { resultIndex: 0 });
  s.clock.t = 400;
  s.final('سبحان الله', { resultIndex: 1 });
  s.clock.t = 800;
  s.final('العظيم', { resultIndex: 2 });
  s.flush();
  assert.deepEqual(s.totals, { 'subhan-allah-bihamdih-al-azim': 1 });
});

test("buffer expiré : l'expression incomplète est validée telle quelle", () => {
  const s = setup({ bufferTimeoutMs: 1500 });
  s.final('سبحان الله');
  s.clock.t = 1000;
  s.tick();
  assert.deepEqual(s.totals, {}); // pas encore
  s.clock.t = 1600;
  s.tick();
  assert.deepEqual(s.totals, { 'subhan-allah': 1 });
  s.clock.t = 3000;
  s.tick();
  assert.deepEqual(s.totals, { 'subhan-allah': 1 }); // pas de double validation
});

test('un nouveau segment tardif valide d\'abord le buffer expiré', () => {
  const s = setup();
  s.final('سبحان الله', { resultIndex: 0 });
  s.clock.t = 5000;
  s.final('وبحمده', { resultIndex: 1 }); // trop tard pour compléter : « وبحمده » seul est ignoré
  s.flush();
  assert.deepEqual(s.totals, { 'subhan-allah': 1 });
});

test('mots non reconnus ignorés', () => {
  const s = setup();
  s.final('مرحبا يا اصدقاء سبحان الله كيف حالكم');
  s.flush();
  assert.deepEqual(s.totals, { 'subhan-allah': 1 });
  const none = setup();
  none.final('كلام عشوائي لا علاقة له');
  none.flush();
  assert.deepEqual(none.totals, {});
});

test('double comptage technique : même (session, indice) ignoré, même si le texte change', () => {
  const s = setup();
  s.final('الحمد لله رب العالمين', { resultIndex: 3, sessionId: 1 });
  s.flush();
  s.final('الحمد لله رب العالمين', { resultIndex: 3, sessionId: 1 });
  s.final('الحمد لله', { resultIndex: 3, sessionId: 1 });
  s.flush();
  assert.deepEqual(s.totals, { alhamdulillah: 1 });
  // nouvelle session de reconnaissance : mêmes indices, mais événements distincts
  s.final('الحمد لله رب العالمين', { resultIndex: 3, sessionId: 2 });
  s.flush();
  assert.equal(s.totals.alhamdulillah, 2);
});

test('sans indice : doublon immédiat ignoré, vraie répétition comptée', () => {
  const s = setup({ dedupeWindowMs: 250 });
  s.final('الله اكبر');
  s.clock.t = 100; // événement technique dupliqué
  s.final('الله اكبر');
  s.flush();
  assert.equal(s.totals['allahu-akbar'], 1);
  s.clock.t = 2000; // l'utilisateur répète réellement
  s.final('الله اكبر');
  s.flush();
  assert.equal(s.totals['allahu-akbar'], 2);
});

test('finals cumulatifs (Chrome Android) : seul le delta est compté', () => {
  const cumulative = setup({ cumulativeFinals: true });
  cumulative.final('سبحان الله', { resultIndex: 0 });
  cumulative.clock.t = 10;
  cumulative.final('سبحان الله سبحان الله', { resultIndex: 1 });
  cumulative.clock.t = 20;
  cumulative.final('سبحان الله سبحان الله سبحان الله', { resultIndex: 2 });
  cumulative.flush();
  assert.equal(cumulative.totals['subhan-allah'], 3);

  const independent = setup({ cumulativeFinals: false });
  independent.final('سبحان الله', { resultIndex: 0 });
  independent.final('سبحان الله', { resultIndex: 1 });
  independent.final('سبحان الله', { resultIndex: 2 });
  independent.flush();
  assert.equal(independent.totals['subhan-allah'], 3); // ici trois vraies répétitions
});

test('mode ciblé : seul le dhikr sélectionné est compté', () => {
  const s = setup({ mode: 'targeted', targetId: 'subhan-allah' });
  s.final('سبحان الله الحمد لله سبحان الله الله اكبر');
  s.flush();
  assert.deepEqual(s.totals, { 'subhan-allah': 2 });
});

test('mode ciblé : « سبحان الله وبحمده » ne compte pas comme « سبحان الله »', () => {
  const s = setup({ mode: 'targeted', targetId: 'subhan-allah' });
  s.final('سبحان الله وبحمده');
  s.flush();
  assert.deepEqual(s.totals, {});
  s.final('سبحان الله وبحمده سبحان الله');
  s.flush();
  assert.deepEqual(s.totals, { 'subhan-allah': 1 });
});

test('les adhkar plus longs du catalogue sont reconnus', () => {
  const s = setup();
  s.final('لا حول ولا قوة إلا بالله');
  s.final('لا اله الا الله وحده لا شريك له', { resultIndex: 1 });
  s.final('اللهم صل وسلم على نبينا محمد', { resultIndex: 2 });
  s.final('صلى الله عليه وسلم', { resultIndex: 3 });
  s.flush();
  assert.deepEqual(s.totals, { 'la-hawla': 1, 'la-ilaha-illallah': 1, 'salat-nabi': 2 });
});

test("l'aperçu intermédiaire n'incrémente rien", () => {
  const s = setup();
  const preview = s.engine.previewInterim('سبحان الله سبحان الله');
  assert.deepEqual(preview, [{ dhikrId: 'subhan-allah', n: 2 }]);
  s.flush();
  assert.deepEqual(s.totals, {});
});

test('flush est idempotent', () => {
  const s = setup();
  s.final('الحمد لله');
  s.flush();
  s.flush();
  s.flush();
  assert.equal(s.totals.alhamdulillah, 1);
});
