/**
 * Types partagés (JSDoc : le projet est en JavaScript).
 *
 * @typedef {Object} DhikrDefinition
 * @property {string} id            Identifiant stable (partagé avec le backend)
 * @property {string} ar            Texte arabe (avec diacritiques)
 * @property {string} translit      Translittération
 * @property {string} fr            Traduction française
 * @property {string} en            Traduction anglaise
 * @property {string} category      'general' | 'istighfar' | 'salat-nabi'
 * @property {number|null} goal     Objectif facultatif (uniquement si établi par une source)
 * @property {string[]} variants    Variantes de reconnaissance vocale
 *
 * @typedef {Object} DailyState
 * @property {string} dayKey                  yyyy-MM-dd (jour local)
 * @property {Object<string, number>} counts  dhikrId -> compteur du jour
 * @property {Object<string, number>} versions dhikrId -> horodatage (ms) de la dernière modification
 * @property {{id: string, n: number}[]} undo Pile d'annulation
 * @property {number} lastVersion
 *
 * @typedef {Object} RecognitionResult
 * @property {{dhikrId: string, n: number}[]} increments  Comptages définitifs produits par ce segment
 * @property {boolean} ignored                              Segment ignoré (doublon technique)
 *
 * @typedef {Object} SpeechRecognitionProvider
 * @property {() => boolean} isSupported
 * @property {(handlers: SpeechHandlers, options?: {lang?: string}) => void} start
 * @property {() => void} stop     Arrêt gracieux
 * @property {() => void} abort    Arrêt immédiat
 *
 * @typedef {Object} SpeechHandlers
 * @property {(text: string) => void} onInterim
 * @property {(text: string, meta: {resultIndex: number, sessionId: number}) => void} onFinal
 * @property {(error: {code: string, message?: string}) => void} onError  code: 'not-allowed' | 'unsupported' | 'network' | 'no-speech' | 'aborted' | 'audio-capture' | 'unknown'
 * @property {() => void} onStart
 * @property {() => void} onEnd
 *
 * @typedef {Object} AdhkarItem
 * @property {string} id
 * @property {string} ar
 * @property {{fr?: string, en?: string}} translations
 * @property {number|null} repeat       null si aucun nombre n'est établi
 * @property {string} reference         Référence religieuse (ne jamais inventer)
 * @property {string[]} categories
 * @property {boolean} reviewed         Validation humaine effectuée
 */
export {};
