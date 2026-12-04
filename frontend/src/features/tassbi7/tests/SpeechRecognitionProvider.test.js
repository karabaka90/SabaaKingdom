import test from 'node:test';
import assert from 'node:assert/strict';
import {
  createWebSpeechProvider,
  mapSpeechError,
  needsCumulativeFinals,
} from '../services/SpeechRecognitionProvider.js';

// NB : ces tests utilisent un FAUX moteur de dictée (texte simulé). Ils ne prouvent rien sur la qualité de la
// reconnaissance vocale réelle d'un navigateur, uniquement sur le comportement de l'adaptateur.
class FakeRecognition {
  static instances = [];
  constructor() {
    FakeRecognition.instances.push(this);
    this.started = false;
  }
  start() {
    this.started = true;
    this.onstart?.();
  }
  stop() {
    this.started = false;
    this.onend?.();
  }
  abort() {
    this.started = false;
    this.onend?.();
  }
}

function handlers() {
  const log = { finals: [], interims: [], errors: [], starts: 0, ends: 0 };
  return {
    log,
    h: {
      onStart: () => (log.starts += 1),
      onEnd: () => (log.ends += 1),
      onError: (e) => log.errors.push(e.code),
      onInterim: (t) => log.interims.push(t),
      onFinal: (t, meta) => log.finals.push([t, meta]),
    },
  };
}

test('navigateur incompatible : isSupported() faux, erreur « unsupported » sans exception', () => {
  const provider = createWebSpeechProvider({});
  assert.equal(provider.isSupported(), false);
  const { h, log } = handlers();
  provider.start(h);
  assert.deepEqual(log.errors, ['unsupported']);
});

test('webkitSpeechRecognition est utilisé en repli, langue arabe par défaut', () => {
  FakeRecognition.instances = [];
  const provider = createWebSpeechProvider({ webkitSpeechRecognition: FakeRecognition });
  assert.equal(provider.isSupported(), true);
  const { h } = handlers();
  provider.start(h);
  const rec = FakeRecognition.instances[0];
  assert.equal(rec.lang, 'ar-SA');
  assert.equal(rec.continuous, true);
  assert.equal(rec.interimResults, true);
});

test('refus du microphone : code « not-allowed »', () => {
  FakeRecognition.instances = [];
  const provider = createWebSpeechProvider({ SpeechRecognition: FakeRecognition });
  const { h, log } = handlers();
  provider.start(h);
  FakeRecognition.instances[0].onerror({ error: 'not-allowed' });
  FakeRecognition.instances[0].onerror({ error: 'service-not-allowed' });
  assert.deepEqual(log.errors, ['not-allowed', 'not-allowed']);
  assert.equal(mapSpeechError('network'), 'network');
  assert.equal(mapSpeechError('whatever'), 'unknown');
});

test('résultats : intermédiaires et finals distingués, indices transmis', () => {
  FakeRecognition.instances = [];
  const provider = createWebSpeechProvider({ SpeechRecognition: FakeRecognition });
  const { h, log } = handlers();
  provider.start(h);
  const rec = FakeRecognition.instances[0];
  const results = [
    Object.assign([{ transcript: 'سبحان الله' }], { isFinal: true }),
    Object.assign([{ transcript: 'الحمد' }], { isFinal: false }),
  ];
  rec.onresult({ resultIndex: 0, results });
  assert.deepEqual(log.finals, [['سبحان الله', { resultIndex: 0, sessionId: 1 }]]);
  assert.deepEqual(log.interims, ['الحمد']);
});

test('les indices repartent de 0 à chaque démarrage : sessionId distinct', () => {
  FakeRecognition.instances = [];
  const provider = createWebSpeechProvider({ SpeechRecognition: FakeRecognition });
  const { h, log } = handlers();
  const final = Object.assign([{ transcript: 'الله اكبر' }], { isFinal: true });
  provider.start(h);
  FakeRecognition.instances[0].onresult({ resultIndex: 0, results: [final] });
  provider.start(h);
  FakeRecognition.instances[1].onresult({ resultIndex: 0, results: [final] });
  assert.notEqual(log.finals[0][1].sessionId, log.finals[1][1].sessionId);
});

test('abort : plus aucun résultat ni erreur après arrêt immédiat', () => {
  FakeRecognition.instances = [];
  const provider = createWebSpeechProvider({ SpeechRecognition: FakeRecognition });
  const { h, log } = handlers();
  provider.start(h);
  const rec = FakeRecognition.instances[0];
  provider.abort();
  assert.equal(rec.onresult, null);
  assert.equal(rec.onerror, null);
  assert.equal(log.finals.length, 0);
});

test('détection de Chrome Android (finals cumulatifs)', () => {
  assert.equal(needsCumulativeFinals({ navigator: { userAgent: 'Mozilla/5.0 (Linux; Android 14) Chrome/124 Mobile' } }), true);
  assert.equal(needsCumulativeFinals({ navigator: { userAgent: 'Mozilla/5.0 (Windows NT 10.0) Chrome/124' } }), false);
  assert.equal(needsCumulativeFinals({ navigator: { userAgent: 'iPhone Safari' } }), false);
});
