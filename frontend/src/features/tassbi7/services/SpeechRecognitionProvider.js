/**
 * SpeechRecognitionProvider — contrat d'un moteur de dictée.
 *
 * Aujourd'hui : `WebSpeechProvider` (Web Speech API du navigateur, aucun coût, rien n'est envoyé au backend Sabaa).
 * Plus tard : un moteur local open source (ex. WASM) pourra implémenter la même interface SANS toucher au reste :
 *
 *   interface SpeechRecognitionProvider {
 *     isSupported(): boolean
 *     start(handlers: SpeechHandlers, options?: { lang?: string }): void
 *     stop(): void    // arrêt gracieux (les résultats en cours peuvent encore arriver)
 *     abort(): void   // arrêt immédiat
 *   }
 *
 * Aucune implémentation locale n'est fournie à ce stade (hors périmètre).
 * @typedef {import('../types/tassbi7.types.js').SpeechRecognitionProvider} SpeechRecognitionProvider
 */

export const SPEECH_LANG_DEFAULT = 'ar-SA';

function getRecognitionConstructor(win) {
  if (!win) return null;
  return win.SpeechRecognition || win.webkitSpeechRecognition || null;
}

/** Chrome Android renvoie des résultats finaux cumulatifs en mode continu : le moteur doit en tenir compte. */
export function needsCumulativeFinals(win = typeof window !== 'undefined' ? window : null) {
  const ua = win?.navigator?.userAgent ?? '';
  return /Android/i.test(ua) && /Chrome/i.test(ua);
}

/** Convertit une erreur SpeechRecognition en code stable. */
export function mapSpeechError(errorName) {
  switch (errorName) {
    case 'not-allowed':
    case 'service-not-allowed':
      return 'not-allowed';
    case 'audio-capture':
      return 'audio-capture';
    case 'network':
      return 'network';
    case 'no-speech':
      return 'no-speech';
    case 'aborted':
      return 'aborted';
    case 'language-not-supported':
      return 'unsupported';
    default:
      return 'unknown';
  }
}

/**
 * Fournisseur Web Speech API. `win` est injectable (tests, SSR).
 * @param {Window|Object|null} [win]
 * @returns {SpeechRecognitionProvider}
 */
export function createWebSpeechProvider(win = typeof window !== 'undefined' ? window : null) {
  const Ctor = getRecognitionConstructor(win);
  let recognition = null;
  let sessionId = 0;

  return {
    isSupported() {
      return Boolean(Ctor);
    },

    start(handlers, { lang = SPEECH_LANG_DEFAULT } = {}) {
      if (!Ctor) {
        handlers.onError({ code: 'unsupported' });
        handlers.onEnd();
        return;
      }
      this.abort();
      sessionId += 1; // les indices de résultats repartent de 0 à chaque démarrage
      const mySession = sessionId;
      const rec = new Ctor();
      recognition = rec;
      rec.lang = lang;
      rec.continuous = true;
      rec.interimResults = true;
      rec.maxAlternatives = 1;

      rec.onstart = () => handlers.onStart();
      rec.onresult = (event) => {
        let interim = '';
        for (let i = event.resultIndex; i < event.results.length; i += 1) {
          const res = event.results[i];
          const text = res?.[0]?.transcript ?? '';
          if (res.isFinal) {
            handlers.onFinal(text, { resultIndex: i, sessionId: mySession });
          } else {
            interim += `${text} `;
          }
        }
        handlers.onInterim(interim.trim());
      };
      rec.onerror = (event) => handlers.onError({ code: mapSpeechError(event?.error), message: event?.message });
      rec.onend = () => {
        if (recognition === rec) recognition = null;
        handlers.onEnd();
      };
      try {
        rec.start();
      } catch (e) {
        // InvalidStateError : déjà démarré
        handlers.onError({ code: 'unknown', message: String(e?.message ?? e) });
        handlers.onEnd();
      }
    },

    stop() {
      try {
        recognition?.stop();
      } catch {
        /* ignore */
      }
    },

    abort() {
      const rec = recognition;
      recognition = null;
      if (!rec) return;
      rec.onresult = null;
      rec.onerror = null;
      try {
        rec.abort();
      } catch {
        /* ignore */
      }
    },
  };
}
