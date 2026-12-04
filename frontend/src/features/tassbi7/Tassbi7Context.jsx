import { createContext, useContext, useEffect, useReducer, useRef, useSyncExternalStore } from 'react';
import { DailyCounterService } from './services/DailyCounterService.js';
import { GroupSyncService } from './services/GroupSyncService.js';
import { tassbi7Api } from './services/Tassbi7ApiService.js';
import { PROFILE_DEFAULTS, createGroupsStore, createPersistedStore } from './services/persistedStore.js';
import { createSafeStorage } from './utils/storage.js';

const Tassbi7Context = createContext(null);

/**
 * Crée UNE FOIS les services du module (compteurs locaux, profil, groupes, synchronisation).
 * Les compteurs fonctionnent sans backend ; la synchronisation ne s'active que si un groupe partage les compteurs.
 */
export function Tassbi7Provider({ children }) {
  const ref = useRef(null);
  if (!ref.current) {
    const storage = createSafeStorage();
    const counters = new DailyCounterService({ storage });
    const groupsStore = createGroupsStore(storage);
    const profileStore = createPersistedStore('tassbi7:v1:profile', PROFILE_DEFAULTS, storage);
    const sync = new GroupSyncService({ api: tassbi7Api, counters, groupsStore });
    ref.current = { counters, groupsStore, profileStore, sync, api: tassbi7Api };
  }
  const { counters, sync } = ref.current;

  useEffect(() => {
    sync.start();
    const offCounters = counters.subscribe(() => sync.markDirty());

    // Passage à minuit : remise à zéro automatique sans rechargement de page.
    let midnightTimer;
    const arm = () => {
      midnightTimer = setTimeout(() => {
        counters.getState(); // déclenche le changement de jour et notifie les abonnés
        sync.markDirty();
        arm();
      }, counters.msUntilMidnight() + 500);
    };
    arm();
    const onVisible = () => {
      if (document.visibilityState === 'visible') counters.getState();
    };
    document.addEventListener('visibilitychange', onVisible);

    return () => {
      offCounters();
      clearTimeout(midnightTimer);
      document.removeEventListener('visibilitychange', onVisible);
      sync.flush({ keepalive: true });
      sync.dispose();
    };
  }, [counters, sync]);

  return <Tassbi7Context.Provider value={ref.current}>{children}</Tassbi7Context.Provider>;
}

export function useTassbi7() {
  const ctx = useContext(Tassbi7Context);
  if (!ctx) throw new Error('useTassbi7 must be used within Tassbi7Provider');
  return ctx;
}

/** État du jour (re-rendu à chaque changement). */
export function useDailyState() {
  const { counters } = useTassbi7();
  const [, force] = useReducer((x) => x + 1, 0);
  useEffect(() => counters.subscribe(force), [counters]);
  return counters.getState();
}

export function useProfile() {
  const { profileStore } = useTassbi7();
  const profile = useSyncExternalStore(profileStore.subscribe, profileStore.get);
  return [profile, profileStore.patch];
}

export function useGroupsList() {
  const { groupsStore } = useTassbi7();
  return useSyncExternalStore(groupsStore.subscribe, groupsStore.getSnapshot).groups;
}
