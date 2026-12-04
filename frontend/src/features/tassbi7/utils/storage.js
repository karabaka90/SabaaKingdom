/** Stockage local tolérant aux navigateurs qui refusent localStorage (navigation privée stricte). */
export function createSafeStorage(backing) {
  const memory = new Map();
  let store = backing;
  if (!store) {
    try {
      store = typeof localStorage !== 'undefined' ? localStorage : null;
    } catch {
      store = null;
    }
  }
  return {
    getItem(key) {
      try {
        if (store) return store.getItem(key);
      } catch {
        /* repli mémoire */
      }
      return memory.has(key) ? memory.get(key) : null;
    },
    setItem(key, value) {
      try {
        if (store) {
          store.setItem(key, value);
          return;
        }
      } catch {
        /* repli mémoire */
      }
      memory.set(key, value);
    },
    removeItem(key) {
      try {
        if (store) store.removeItem(key);
      } catch {
        /* ignore */
      }
      memory.delete(key);
    },
  };
}

export function readJson(storage, key, fallback) {
  try {
    const raw = storage.getItem(key);
    return raw ? JSON.parse(raw) : fallback;
  } catch {
    return fallback;
  }
}

export function writeJson(storage, key, value) {
  storage.setItem(key, JSON.stringify(value));
}
