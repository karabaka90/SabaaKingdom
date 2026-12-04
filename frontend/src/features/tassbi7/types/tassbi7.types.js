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
 * @property {'quran'|'hadith'} [sourceType]  Nature de la source (verset coranique ou hadith)
 * @property {{surahAr: string, surahFr: string, surahEn: string, surah: number, from: number, to: number}} [quranRef]
 *
 * @typedef {Object} Hadith
 * @property {string} id                       Identifiant stable
 * @property {string} arabicText               Texte arabe (ou extrait)
 * @property {string} translationFr            Traduction du SENS
 * @property {string} translationEn            Traduction du SENS
 * @property {string} narratorAr
 * @property {string} narratorFr
 * @property {string} narratorEn
 * @property {'muslim'|'bukhari'} collection
 * @property {string} reference               Numéro dans le recueil
 * @property {'sahih'} authenticity
 * @property {string} sourceUrl                Lien de consultation uniquement
 * @property {boolean} isExcerpt               Extrait d'un hadith plus long
 * @property {number|null} recommendedDailyCount  Uniquement si la source cite un nombre précis
 * @property {'prophetic-practice'|'stated-in-hadith'|null} repetitionContext
 * @property {'general-salat'|null} scopeNote
 * @property {string[]} relatedDhikrIds
 * @property {string|null} sourceChecked       Date de vérification du texte et du numéro sur la source
 * @property {boolean} humanReviewed           Relecture par une personne qualifiée
 */
export {};
