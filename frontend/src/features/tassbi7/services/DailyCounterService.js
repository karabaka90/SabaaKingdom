import { localDayKey, localTimezone, msUntilNextLocalMidnight } from '../utils/dayKey.js';
import { createSafeStorage, readJson, writeJson } from '../utils/storage.js';

const STORAGE_KEY = 'tassbi7:v1:daily';
const UNDO_LIMIT = 100;

/**
 * Compteurs personnels du JOUR, stockés uniquement dans le navigateur (localStorage). Fonctionne hors ligne, sans backend.
 *
 *  - remise à zéro automatique au changement de jour local (à la lecture et via `msUntilMidnight`) ;
 *  - `version` = horodatage monotone (ms) par dhikr : sert à la synchronisation idempotente avec les groupes ;
 *  - pile d'annulation pour « annuler le dernier comptage » (manuel ou vocal).
 *
 * Dépendances injectées (`storage`, `now`) pour des tests déterministes.
 */
export class DailyCounterService {
  /**
   * @param {{storage?: Object, now?: () => Date, timezone?: () => string}} [options]
   */
  constructor({ storage = createSafeStorage(), now = () => new Date(), timezone = localTimezone } = {}) {
    this.storage = storage;
    this.now = now;
    this.timezone = timezone;
    this.listeners = new Set();
    /** @type {import('../types/tassbi7.types.js').DailyState} */
    this.state = this.#load();
    this.#rollover();
  }

  // ------------------------------------------------------------------ lecture

  getState() {
    this.#rollover();
    return this.state;
  }

  count(dhikrId) {
    return this.getState().counts[dhikrId] ?? 0;
  }

  total() {
    return Object.values(this.getState().counts).reduce((s, n) => s + n, 0);
  }

  canUndo() {
    return this.getState().undo.length > 0;
  }

  msUntilMidnight() {
    return msUntilNextLocalMidnight(this.now());
  }

  // ------------------------------------------------------------------ écriture

  /** Ajoute `n` (≥ 1) au dhikr. */
  increment(dhikrId, n = 1) {
    if (!dhikrId || !Number.isFinite(n) || n < 1) return this.state;
    this.#rollover();
    this.#apply(dhikrId, Math.floor(n));
    this.state.undo.push({ id: dhikrId, n: Math.floor(n) });
    this.#trimUndo();
    return this.#commit();
  }

  /** Correction manuelle (+/-) sans descendre sous zéro. Annulable. */
  adjust(dhikrId, delta) {
    if (!dhikrId || !Number.isFinite(delta) || delta === 0) return this.state;
    this.#rollover();
    const applied = this.#apply(dhikrId, Math.trunc(delta));
    if (applied !== 0) {
      this.state.undo.push({ id: dhikrId, n: applied });
      this.#trimUndo();
    }
    return this.#commit();
  }

  /** Annule le dernier comptage (ou la dernière correction). Retourne l'entrée annulée ou null. */
  undo() {
    this.#rollover();
    const last = this.state.undo.pop();
    if (!last) return null;
    this.#apply(last.id, -last.n);
    this.#commit();
    return last;
  }

  /** Remet tous les compteurs du jour à zéro (le partage en groupe reçoit les zéros à la prochaine synchronisation). */
  resetToday() {
    this.#rollover();
    const stamp = this.#nextVersion();
    for (const id of Object.keys(this.state.counts)) {
      this.state.counts[id] = 0;
      this.state.versions[id] = stamp;
    }
    this.state.undo = [];
    return this.#commit();
  }

  /** Instantané pour la synchronisation de groupe (inclut les zéros récents pour propager les annulations). */
  snapshotForSync() {
    const s = this.getState();
    const entries = Object.keys(s.versions).map((dhikrId) => ({
      dhikrId,
      count: s.counts[dhikrId] ?? 0,
      version: s.versions[dhikrId],
    }));
    return { timezone: this.timezone(), dayKey: s.dayKey, entries };
  }

  subscribe(listener) {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  }

  // ------------------------------------------------------------------ internes

  #fresh(dayKey) {
    return { dayKey, counts: {}, versions: {}, undo: [], lastVersion: 0 };
  }

  #load() {
    const saved = readJson(this.storage, STORAGE_KEY, null);
    if (
      saved &&
      typeof saved.dayKey === 'string' &&
      saved.counts && typeof saved.counts === 'object' &&
      saved.versions && typeof saved.versions === 'object'
    ) {
      return {
        dayKey: saved.dayKey,
        counts: saved.counts,
        versions: saved.versions,
        undo: Array.isArray(saved.undo) ? saved.undo : [],
        lastVersion: Number(saved.lastVersion) || 0,
      };
    }
    return this.#fresh(localDayKey(this.now()));
  }

  /** Changement de jour : compteurs à zéro. Les zéros horodatés écrasent, côté groupe, la valeur de la veille. */
  #rollover() {
    const today = localDayKey(this.now());
    if (this.state.dayKey === today) return;
    const previous = this.state;
    this.state = this.#fresh(today);
    this.state.lastVersion = previous.lastVersion;
    const stamp = this.#nextVersion();
    for (const [id, n] of Object.entries(previous.counts)) {
      if (n > 0) {
        this.state.counts[id] = 0;
        this.state.versions[id] = stamp;
      }
    }
    this.#commit();
  }

  #nextVersion() {
    const v = Math.max(this.now().getTime(), this.state.lastVersion + 1);
    this.state.lastVersion = v;
    return v;
  }

  /** Applique un delta (borné à ≥ 0) et retourne le delta réellement appliqué. */
  #apply(dhikrId, delta) {
    const before = this.state.counts[dhikrId] ?? 0;
    const after = Math.max(0, before + delta);
    this.state.counts[dhikrId] = after;
    this.state.versions[dhikrId] = this.#nextVersion();
    return after - before;
  }

  #trimUndo() {
    if (this.state.undo.length > UNDO_LIMIT) {
      this.state.undo.splice(0, this.state.undo.length - UNDO_LIMIT);
    }
  }

  #commit() {
    writeJson(this.storage, STORAGE_KEY, this.state);
    for (const l of this.listeners) l(this.state);
    return this.state;
  }
}
