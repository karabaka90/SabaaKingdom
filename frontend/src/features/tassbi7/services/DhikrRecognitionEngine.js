import { DHIKR_CATALOG } from '../data/dhikrCatalog.js';
import { tokenize } from '../utils/arabic.js';

/**
 * DhikrRecognitionEngine — moteur INDÉPENDANT (aucun accès navigateur, aucune dépendance React).
 * Transforme les transcriptions finales d'un moteur de dictée en comptages d'adhkar.
 *
 * Principes :
 *  - normalisation arabe (diacritiques, alef, ya, ta marbuta, « و » conjonctif) ;
 *  - correspondance gloutonne, expression la plus LONGUE d'abord : « سبحان الله وبحمده » compte une fois dans
 *    sa catégorie et n'incrémente pas « سبحان الله » ;
 *  - un buffer retient la fin d'un segment qui pourrait n'être que le début d'une expression plus longue
 *    (« سبحان الله » … « وبحمده » dans le segment suivant) pendant `bufferTimeoutMs`, puis la valide telle quelle ;
 *  - seuls les résultats FINAUX incrémentent ; `previewInterim` ne change aucun état ;
 *  - anti double comptage technique : un même (session, indice de résultat) n'est jamais compté deux fois ; sans
 *    indice, un texte identique reçu dans `dedupeWindowMs` est un doublon (une vraie répétition prend bien plus
 *    de temps) ; mode `cumulativeFinals` pour les navigateurs qui renvoient des finals cumulatifs (Chrome Android) ;
 *  - les mots non reconnus sont ignorés.
 *
 * Mode `targeted` : seul le dhikr choisi est compté (les autres expressions sont reconnues pour être
 * « consommées » mais pas comptées).  Mode `smart` : tous les adhkar du catalogue sont comptés.
 *
 * Le temps est injecté (`now`) : comportement déterministe et testable.
 */
export class DhikrRecognitionEngine {
  /**
   * @param {Object} [options]
   * @param {import('../types/tassbi7.types.js').DhikrDefinition[]} [options.catalog]
   * @param {'smart'|'targeted'} [options.mode]
   * @param {string|null} [options.targetId]
   * @param {number} [options.bufferTimeoutMs]
   * @param {number} [options.dedupeWindowMs]
   * @param {boolean} [options.cumulativeFinals]
   * @param {() => number} [options.now]
   */
  constructor({
    catalog = DHIKR_CATALOG,
    mode = 'smart',
    targetId = null,
    bufferTimeoutMs = 1500,
    dedupeWindowMs = 250,
    cumulativeFinals = false,
    now = () => Date.now(),
  } = {}) {
    this.mode = mode;
    this.targetId = targetId;
    this.bufferTimeoutMs = bufferTimeoutMs;
    this.dedupeWindowMs = dedupeWindowMs;
    this.cumulativeFinals = cumulativeFinals;
    this.now = now;

    // Index des expressions : tableau de { tokens, dhikrId } trié par longueur décroissante.
    const seen = new Set();
    this.phrases = [];
    for (const d of catalog) {
      for (const variant of d.variants) {
        const tokens = tokenize(variant);
        const key = tokens.join(' ');
        if (tokens.length === 0 || seen.has(key)) continue;
        seen.add(key);
        this.phrases.push({ tokens, dhikrId: d.id });
      }
    }
    this.phrases.sort((a, b) => b.tokens.length - a.tokens.length);

    // Préfixes propres : une fin de segment qui en est un peut devenir une expression plus longue.
    this.prefixes = new Set();
    for (const p of this.phrases) {
      for (let len = 1; len < p.tokens.length; len += 1) {
        this.prefixes.add(p.tokens.slice(0, len).join(' '));
      }
    }
    this.reset();
  }

  setMode(mode, targetId = null) {
    this.mode = mode;
    this.targetId = targetId;
  }

  reset() {
    this.carry = [];
    this.carryAt = 0;
    this.seenFinals = new Set();
    this.lastText = '';
    this.lastTextAt = -Infinity;
    this.prevFinalTokens = [];
  }

  /** Tokens en attente (début possible d'une expression plus longue). */
  get pending() {
    return this.carry.join(' ');
  }

  /**
   * Traite un résultat FINAL. Retourne les incréments définitifs produits.
   * @param {string} text
   * @param {{resultIndex?: number|null, sessionId?: number}} [meta]
   * @returns {import('../types/tassbi7.types.js').RecognitionResult}
   */
  ingestFinal(text, { resultIndex = null, sessionId = 0 } = {}) {
    const t = this.now();
    const out = new Map();

    // Un buffer trop ancien est validé tel quel avant de traiter le nouveau segment.
    this.#collect(this.#expireCarry(t), out);

    if (resultIndex !== null && resultIndex !== undefined) {
      const key = `${sessionId}:${resultIndex}`;
      if (this.seenFinals.has(key)) return this.#result(out, true);
      this.seenFinals.add(key);
      if (this.seenFinals.size > 500) {
        this.seenFinals = new Set([...this.seenFinals].slice(-100));
      }
    } else {
      const norm = tokenize(text).join(' ');
      if (norm && norm === this.lastText && t - this.lastTextAt < this.dedupeWindowMs) {
        return this.#result(out, true);
      }
      this.lastText = norm;
      this.lastTextAt = t;
    }

    let tokens = tokenize(text);
    if (this.cumulativeFinals && this.prevFinalTokens.length > 0) {
      const prev = this.prevFinalTokens;
      const startsWithPrev = tokens.length >= prev.length && prev.every((tok, i) => tokens[i] === tok);
      if (startsWithPrev) {
        this.prevFinalTokens = tokens;
        tokens = tokens.slice(prev.length); // seul le delta est nouveau
        if (tokens.length === 0) return this.#result(out, true);
      } else {
        this.prevFinalTokens = tokens;
      }
    } else if (this.cumulativeFinals) {
      this.prevFinalTokens = tokens;
    }

    const all = this.carry.concat(tokens);
    const { matches, rest } = this.#parse(all, false);
    this.#collect(matches, out);
    this.carry = rest;
    this.carryAt = t;
    return this.#result(out, false);
  }

  /** Valide le buffer s'il est plus ancien que `bufferTimeoutMs` (à appeler périodiquement). */
  tick() {
    const out = new Map();
    this.#collect(this.#expireCarry(this.now()), out);
    return this.#result(out, false);
  }

  /** Force la validation du buffer (arrêt du micro, fermeture du module). */
  flush() {
    const out = new Map();
    if (this.carry.length > 0) {
      const { matches } = this.#parse(this.carry, true);
      this.#collect(matches, out);
      this.carry = [];
    }
    return this.#result(out, false);
  }

  /**
   * Aperçu NON définitif d'un texte intermédiaire (affichage temporaire). Ne modifie aucun état.
   * @returns {{dhikrId: string, n: number}[]}
   */
  previewInterim(text) {
    const { matches } = this.#parse(this.carry.concat(tokenize(text)), true);
    const out = new Map();
    this.#collect(matches, out);
    return [...out.entries()].map(([dhikrId, n]) => ({ dhikrId, n }));
  }

  // ------------------------------------------------------------------ internes

  #expireCarry(t) {
    if (this.carry.length === 0 || t - this.carryAt < this.bufferTimeoutMs) return [];
    const { matches } = this.#parse(this.carry, true);
    this.carry = [];
    return matches;
  }

  /**
   * Parcours glouton, plus longue expression d'abord.
   * Si `force` est faux, une fin de liste qui pourrait devenir une expression plus longue est retenue (`rest`).
   */
  #parse(tokens, force) {
    const matches = [];
    let i = 0;
    while (i < tokens.length) {
      // Le reste du segment pourrait être le DÉBUT d'une expression plus longue : on attend la suite.
      if (!force && this.prefixes.has(tokens.slice(i).join(' '))) {
        return { matches, rest: tokens.slice(i) };
      }
      const best = this.#longestAt(tokens, i);
      if (best) {
        matches.push(best.dhikrId);
        i += best.tokens.length;
      } else {
        i += 1; // mot non reconnu : ignoré
      }
    }
    return { matches, rest: [] };
  }

  #longestAt(tokens, i) {
    for (const p of this.phrases) {
      if (i + p.tokens.length > tokens.length) continue;
      let ok = true;
      for (let k = 0; k < p.tokens.length; k += 1) {
        if (tokens[i + k] !== p.tokens[k]) {
          ok = false;
          break;
        }
      }
      if (ok) return p;
    }
    return null;
  }

  #collect(matches, out) {
    for (const dhikrId of matches) {
      if (this.mode === 'targeted' && dhikrId !== this.targetId) continue;
      out.set(dhikrId, (out.get(dhikrId) ?? 0) + 1);
    }
  }

  #result(out, ignored) {
    return { increments: [...out.entries()].map(([dhikrId, n]) => ({ dhikrId, n })), ignored };
  }
}
