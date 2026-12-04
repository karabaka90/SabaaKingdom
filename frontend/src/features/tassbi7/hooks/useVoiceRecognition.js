import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { DhikrRecognitionEngine } from '../services/DhikrRecognitionEngine.js';
import { createWebSpeechProvider, needsCumulativeFinals } from '../services/SpeechRecognitionProvider.js';

const TICK_MS = 400;
const RESTART_DELAY_MS = 250;
const MAX_QUICK_RESTARTS = 5;
const QUICK_WINDOW_MS = 10000;

/**
 * Pilote le micro : activation UNIQUEMENT sur appel explicite de `start()` (clic), arrêt immédiat via `stop()`,
 * arrêt automatique quand l'onglet est masqué ou que le composant est démonté (sortie du module).
 * Aucun audio ni transcription n'est stocké : tout reste en mémoire le temps de l'écran.
 *
 * @param {{
 *   counters: import('../services/DailyCounterService.js').DailyCounterService,
 *   mode: 'smart'|'targeted',
 *   targetId: string|null,
 *   provider?: import('../types/tassbi7.types.js').SpeechRecognitionProvider,
 * }} options
 */
export function useVoiceRecognition({ counters, mode, targetId, provider: injectedProvider }) {
  const provider = useMemo(() => injectedProvider ?? createWebSpeechProvider(), [injectedProvider]);
  const engine = useMemo(() => new DhikrRecognitionEngine({ cumulativeFinals: needsCumulativeFinals() }), []);
  const supported = provider.isSupported();

  const [status, setStatus] = useState(supported ? 'idle' : 'unsupported'); // idle|listening|denied|unsupported|error
  const [errorCode, setErrorCode] = useState(null);
  const [interim, setInterim] = useState('');
  const [lastFinal, setLastFinal] = useState('');
  const [preview, setPreview] = useState([]);
  const [detected, setDetected] = useState([]); // [{dhikrId, n}] pour la session en cours (mémoire uniquement)

  const wantRef = useRef(false);
  const restartsRef = useRef([]);
  const restartTimer = useRef(null);
  const tickTimer = useRef(null);
  const handlersRef = useRef(null);

  useEffect(() => {
    engine.setMode(mode, targetId);
  }, [engine, mode, targetId]);

  const applyResult = useCallback(
    (res) => {
      if (!res.increments.length) return;
      // Effet de bord HORS de l'updater React (qui peut être rejoué en StrictMode : pas de double comptage).
      for (const { dhikrId, n } of res.increments) counters.increment(dhikrId, n);
      setDetected((prev) => {
        const next = new Map(prev.map((d) => [d.dhikrId, d.n]));
        for (const { dhikrId, n } of res.increments) next.set(dhikrId, (next.get(dhikrId) ?? 0) + n);
        return [...next.entries()].map(([dhikrId, n]) => ({ dhikrId, n }));
      });
    },
    [counters],
  );

  const clearTimers = useCallback(() => {
    clearTimeout(restartTimer.current);
    clearInterval(tickTimer.current);
    restartTimer.current = null;
    tickTimer.current = null;
  }, []);

  const finish = useCallback(
    (nextStatus = 'idle', code = null) => {
      wantRef.current = false;
      clearTimers();
      provider.abort(); // arrêt immédiat
      applyResult(engine.flush()); // valide ce qui est déjà complet (ex. expression en attente)
      setInterim('');
      setPreview([]);
      setStatus(nextStatus);
      setErrorCode(code);
    },
    [applyResult, clearTimers, engine, provider],
  );

  const begin = useCallback(() => {
    provider.start(handlersRef.current);
  }, [provider]);

  handlersRef.current = {
    onStart: () => setStatus('listening'),
    onInterim: (text) => {
      setInterim(text);
      setPreview(text ? engine.previewInterim(text) : []);
    },
    onFinal: (text, meta) => {
      restartsRef.current = []; // la session produit des résultats : pas une boucle de redémarrage
      setLastFinal(text);
      setInterim('');
      applyResult(engine.ingestFinal(text, meta));
    },
    onError: ({ code }) => {
      if (code === 'not-allowed') finish('denied', code);
      else if (code === 'audio-capture' || code === 'unsupported') finish('error', code);
      else if (code === 'network') finish('error', code);
      // no-speech / aborted / unknown : la fin de session déclenche un redémarrage si l'utilisateur écoute encore
    },
    onEnd: () => {
      if (!wantRef.current) return;
      const now = Date.now();
      restartsRef.current = restartsRef.current.filter((t) => now - t < QUICK_WINDOW_MS).concat(now);
      if (restartsRef.current.length > MAX_QUICK_RESTARTS) {
        finish('error', 'interrupted'); // boucle d'interruptions : on s'arrête proprement
        return;
      }
      restartTimer.current = setTimeout(() => {
        if (wantRef.current) begin();
      }, RESTART_DELAY_MS);
    },
  };

  const start = useCallback(() => {
    if (!provider.isSupported()) {
      setStatus('unsupported');
      return false;
    }
    if (wantRef.current) return true;
    wantRef.current = true;
    restartsRef.current = [];
    engine.reset();
    engine.setMode(mode, targetId);
    setDetected([]);
    setLastFinal('');
    setErrorCode(null);
    setStatus('listening');
    begin();
    // Valide périodiquement une expression en attente de complément (buffer expiré).
    tickTimer.current = setInterval(() => applyResult(engine.tick()), TICK_MS);
    return true;
  }, [applyResult, begin, engine, mode, provider, targetId]);

  const stop = useCallback(() => finish('idle'), [finish]);

  /** Correction manuelle d'une détection (+1 / −1) ; met aussi à jour le compteur du jour. */
  const correct = useCallback(
    (dhikrId, delta) => {
      counters.adjust(dhikrId, delta);
      setDetected((prev) =>
        prev.map((d) => (d.dhikrId === dhikrId ? { ...d, n: Math.max(0, d.n + delta) } : d)),
      );
    },
    [counters],
  );

  const dismissDetected = useCallback(() => {
    setDetected([]);
    setLastFinal('');
  }, []);

  // Arrêt si l'onglet est masqué (écran verrouillé, changement d'application).
  useEffect(() => {
    const onHidden = () => {
      if (document.visibilityState === 'hidden' && wantRef.current) finish('idle', 'interrupted');
    };
    document.addEventListener('visibilitychange', onHidden);
    return () => document.removeEventListener('visibilitychange', onHidden);
  }, [finish]);

  // Sortie du module : micro coupé, aucun résidu.
  useEffect(
    () => () => {
      wantRef.current = false;
      clearTimeout(restartTimer.current);
      clearInterval(tickTimer.current);
      provider.abort();
    },
    [provider],
  );

  return {
    supported,
    status,
    listening: status === 'listening',
    errorCode,
    interim,
    lastFinal,
    preview,
    detected,
    start,
    stop,
    correct,
    dismissDetected,
  };
}
