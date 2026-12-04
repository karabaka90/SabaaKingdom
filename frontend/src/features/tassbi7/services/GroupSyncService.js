/**
 * GroupSyncService — synchronise les compteurs du jour vers les groupes où le partage est ACTIVÉ.
 *
 *  - aucune requête par dhikr : modifications regroupées (debounce 4 s, attente max 10 s) ;
 *  - un seul appel `/counts/sync` : le serveur applique l'état aux groupes de la session (jamais d'identifiant client) ;
 *  - idempotent côté serveur (version = horodatage) : rejouer ou réordonner un envoi est sans effet ;
 *  - hors ligne : les données restent locales, reprise automatique au retour du réseau (backoff exponentiel) ;
 *  - jour expiré (minuit passé) : on relit l'état local (remis à zéro) et on renvoie ; jamais d'ancienne journée.
 */
export class GroupSyncService {
  /**
   * @param {Object} deps
   * @param {ReturnType<import('./Tassbi7ApiService.js').createTassbi7Api>} deps.api
   * @param {import('./DailyCounterService.js').DailyCounterService} deps.counters
   * @param {{list: () => {sharing?: boolean}[]}} deps.groupsStore
   */
  constructor({
    api,
    counters,
    groupsStore,
    debounceMs = 4000,
    maxWaitMs = 10000,
    retryBaseMs = 3000,
    retryMaxMs = 60000,
    timers = { set: (fn, ms) => setTimeout(fn, ms), clear: (id) => clearTimeout(id) },
    isOnline = () => (typeof navigator === 'undefined' ? true : navigator.onLine !== false),
    now = () => Date.now(),
  }) {
    Object.assign(this, { api, counters, groupsStore, debounceMs, maxWaitMs, retryBaseMs, retryMaxMs, timers, isOnline, now });
    this.dirty = false;
    this.syncing = false;
    this.timer = null;
    this.firstDirtyAt = 0;
    this.retries = 0;
    this.status = 'idle';
    this.listeners = new Set();
    this.cleanups = [];
  }

  hasSharingGroups() {
    return this.groupsStore.list().some((g) => g.sharing);
  }

  onStatus(listener) {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  }

  /** À appeler à chaque modification locale. Sans groupe partagé : ne fait rien (aucun appel réseau). */
  markDirty() {
    if (!this.hasSharingGroups()) return;
    if (!this.dirty) this.firstDirtyAt = this.now();
    this.dirty = true;
    this.#schedule();
  }

  /** Après activation du partage : renvoyer tout l'état du jour. */
  requestFullSync() {
    this.markDirty();
  }

  async flush({ keepalive = false } = {}) {
    this.#clearTimer();
    if (this.syncing || !this.dirty || !this.hasSharingGroups()) return 'skipped';
    if (!this.isOnline()) {
      this.#setStatus('offline');
      return 'offline';
    }
    this.syncing = true;
    this.dirty = false;
    this.#setStatus('syncing');
    try {
      const snapshot = this.counters.snapshotForSync();
      if (snapshot.entries.length > 0) {
        await this.api.syncCounts(snapshot, { keepalive });
      }
      this.retries = 0;
      this.#setStatus(this.dirty ? 'pending' : 'idle');
      return 'ok';
    } catch (e) {
      this.dirty = true;
      if (e?.code === 'DAY_EXPIRED') {
        this.counters.getState(); // force le passage de jour local, puis nouvel essai rapide
        this.#schedule(0);
        return 'day-expired';
      }
      if (e?.network || e?.status >= 500 || e?.status === 429) {
        this.retries += 1;
        this.#setStatus('offline');
        this.#schedule(Math.min(this.retryMaxMs, this.retryBaseMs * 2 ** (this.retries - 1)));
        return 'retry';
      }
      this.#setStatus('error'); // 4xx : on n'insiste pas
      this.dirty = false;
      return 'error';
    } finally {
      this.syncing = false;
      if (this.dirty && !this.timer) this.#schedule();
    }
  }

  /** Branche les événements navigateur (retour réseau, onglet masqué / fermé). */
  start(win = typeof window !== 'undefined' ? window : null) {
    if (!win) return;
    const flushNow = () => this.flush();
    const flushLeaving = () => this.flush({ keepalive: true });
    const onVisibility = () => {
      if (win.document?.visibilityState === 'hidden') flushLeaving();
    };
    win.addEventListener('online', flushNow);
    win.addEventListener('pagehide', flushLeaving);
    win.document?.addEventListener('visibilitychange', onVisibility);
    this.cleanups.push(() => {
      win.removeEventListener('online', flushNow);
      win.removeEventListener('pagehide', flushLeaving);
      win.document?.removeEventListener('visibilitychange', onVisibility);
    });
  }

  dispose() {
    this.#clearTimer();
    this.cleanups.forEach((c) => c());
    this.cleanups = [];
    this.listeners.clear();
  }

  // ------------------------------------------------------------------ internes

  #schedule(delay) {
    this.#clearTimer();
    const wait = delay ?? Math.max(0, Math.min(this.debounceMs, this.firstDirtyAt + this.maxWaitMs - this.now()));
    this.#setStatus(this.status === 'offline' ? 'offline' : 'pending');
    this.timer = this.timers.set(() => {
      this.timer = null;
      this.flush();
    }, wait);
  }

  #clearTimer() {
    if (this.timer !== null) {
      this.timers.clear(this.timer);
      this.timer = null;
    }
  }

  #setStatus(status) {
    if (this.status === status) return;
    this.status = status;
    this.listeners.forEach((l) => l(status));
  }
}
