import { createSafeStorage, readJson, writeJson } from '../utils/storage.js';

/**
 * Petit store observable persistant (localStorage), compatible `useSyncExternalStore`.
 * Utilisé pour le profil (pseudonyme, préférences) et la liste locale des groupes.
 */
export function createPersistedStore(key, initial, storage = createSafeStorage()) {
  let value = { ...initial, ...readJson(storage, key, {}) };
  const listeners = new Set();
  return {
    get: () => value,
    patch(partial) {
      value = { ...value, ...partial };
      writeJson(storage, key, value);
      listeners.forEach((l) => l());
    },
    subscribe(listener) {
      listeners.add(listener);
      return () => listeners.delete(listener);
    },
  };
}

export const PROFILE_DEFAULTS = {
  name: '',
  selectedDhikrId: 'subhan-allah',
  mode: 'targeted', // 'targeted' | 'smart'
  vibrate: true,
  voiceNoticeAck: false,
  virtueCollapsed: true, // carte « mérite du dhikr » fermée par défaut (référence seule), développée au clic
  goalOverrides: {},
};

/**
 * Liste locale des groupes rejoints : { id, name, inviteToken, sharing, displayName }.
 * Le token d'invitation n'est conservé que pour pouvoir re-partager le lien ; il n'est jamais journalisé.
 */
export function createGroupsStore(storage = createSafeStorage()) {
  const store = createPersistedStore('tassbi7:v1:groups', { groups: [] }, storage);
  return {
    subscribe: store.subscribe,
    getSnapshot: store.get,
    list: () => store.get().groups,
    upsert(group) {
      const rest = store.get().groups.filter((g) => g.id !== group.id);
      const previous = store.get().groups.find((g) => g.id === group.id);
      store.patch({ groups: [...rest, { ...previous, ...group }] });
    },
    remove(id) {
      store.patch({ groups: store.get().groups.filter((g) => g.id !== id) });
    },
    clear() {
      store.patch({ groups: [] });
    },
  };
}
