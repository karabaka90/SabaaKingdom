import { useCallback, useEffect, useRef, useState } from 'react';
import { connectGroupRealtime } from '../services/GroupRealtime.js';
import { pushDisplayName } from '../services/groupProfile.js';
import { useGroupsList, useTassbi7 } from '../Tassbi7Context.jsx';

const KNOWN_ERRORS = new Set(['TOO_MANY_GROUPS', 'GROUP_FULL', 'INVITE_INVALID', 'RATE_LIMITED', 'NOT_FOUND']);

/** Code d'erreur d'API -> clé de message (`tassbi7.friends.errors.<clé>`). Jamais de détail technique affiché. */
export function errorKey(e) {
  if (e?.network) return 'NETWORK';
  if (e?.status === 429) return 'RATE_LIMITED';
  return KNOWN_ERRORS.has(e?.code) ? e.code : 'generic';
}

/**
 * Groupes privés : liste locale + compteurs du jour (lus via l'API authentifiée).
 * Le temps réel (`live`) n'écoute que des signaux « changé » sans donnée et s'arrête avec l'écran.
 */
export function useGroups({ live = false } = {}) {
  const { api, groupsStore, profileStore, sync } = useTassbi7();
  const groups = useGroupsList();
  const [countsById, setCountsById] = useState({});
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [realtimeOn, setRealtimeOn] = useState(false);

  const dropGroup = useCallback(
    (id) => {
      groupsStore.remove(id);
      setCountsById((prev) => {
        const next = { ...prev };
        delete next[id];
        return next;
      });
    },
    [groupsStore],
  );

  const refreshOne = useCallback(
    async (id) => {
      try {
        const data = await api.getCounts(id);
        setCountsById((prev) => ({ ...prev, [id]: data }));
      } catch (e) {
        if (e?.status === 404) dropGroup(id); // groupe supprimé / expiré / plus membre
        else throw e;
      }
    },
    [api, dropGroup],
  );

  const refreshAll = useCallback(async () => {
    const ids = groupsStore.list().map((g) => g.id);
    if (ids.length === 0) return;
    setLoading(true);
    try {
      await Promise.all(ids.map(refreshOne));
      setError(null);
    } catch (e) {
      setError(errorKey(e));
    } finally {
      setLoading(false);
    }
  }, [groupsStore, refreshOne]);

  // Chargement initial + actualisation au retour sur l'onglet (pas de polling).
  // Avant la lecture, on aligne le nom affiché sur le prénom enregistré sur cet appareil.
  useEffect(() => {
    const name = profileStore.get().name;
    pushDisplayName({ api, groupsStore }, name).finally(() => refreshAll());
    const onVisible = () => document.visibilityState === 'visible' && refreshAll();
    document.addEventListener('visibilitychange', onVisible);
    return () => document.removeEventListener('visibilitychange', onVisible);
  }, [api, groupsStore, profileStore, refreshAll]);

  // Temps réel : uniquement si demandé, avec au moins un groupe, et après une 1re requête réussie (session créée).
  const idsKey = groups.map((g) => g.id).join(',');
  const refreshRef = useRef(refreshOne);
  refreshRef.current = refreshOne;
  useEffect(() => {
    if (!live || !idsKey) return undefined;
    let cancelled = false;
    let connection = null;
    const timers = new Map();
    const onChanged = (id) => {
      clearTimeout(timers.get(id));
      timers.set(
        id,
        setTimeout(() => refreshRef.current(id).catch(() => {}), 400),
      );
    };
    connectGroupRealtime(idsKey.split(','), onChanged)
      .then((c) => {
        if (cancelled) c.close();
        else {
          connection = c;
          setRealtimeOn(true);
        }
      })
      .catch(() => {});
    return () => {
      cancelled = true;
      connection?.close();
      timers.forEach(clearTimeout);
      setRealtimeOn(false);
    };
  }, [live, idsKey]);

  async function run(action) {
    setBusy(true);
    setError(null);
    try {
      return await action();
    } catch (e) {
      setError(errorKey(e));
      return null;
    } finally {
      setBusy(false);
    }
  }

  const createGroup = ({ name, displayName }) =>
    run(async () => {
      // Le partage des compteurs reste désactivé tant que l'utilisateur ne l'active pas explicitement.
      const g = await api.createGroup({ name, displayName: displayName || undefined, sharingEnabled: false });
      groupsStore.upsert({
        id: g.groupId,
        name: g.name,
        inviteToken: g.inviteToken,
        sharing: g.sharingEnabled,
        displayName: g.displayName,
        timezone: g.timezone,
      });
      await refreshOne(g.groupId);
      return g;
    });

  const joinGroup = ({ inviteToken, displayName, sharingEnabled }) =>
    run(async () => {
      const g = await api.joinGroup({ inviteToken, displayName: displayName || undefined, sharingEnabled });
      groupsStore.upsert({
        id: g.groupId,
        name: g.name,
        inviteToken,
        sharing: g.sharingEnabled,
        displayName: g.displayName,
        timezone: g.timezone,
      });
      if (g.sharingEnabled) sync.requestFullSync();
      await refreshOne(g.groupId).catch(() => {});
      return g;
    });

  const setSharing = (group, enabled) =>
    run(async () => {
      // Affichage immédiat. Désactivation : avant l'appel, pour qu'aucune synchronisation ne parte plus.
      groupsStore.upsert({ id: group.id, sharing: enabled });
      try {
        const name = profileStore.get().name || group.displayName;
        await api.setSharing(group.id, { sharingEnabled: enabled, displayName: name });
        groupsStore.upsert({ id: group.id, displayName: name });
      } catch (e) {
        if (enabled) groupsStore.upsert({ id: group.id, sharing: false }); // échec : on n'affiche pas un partage inexistant
        throw e;
      }
      if (enabled) sync.requestFullSync();
      await refreshOne(group.id);
      return true;
    });

  const leaveGroup = (group) =>
    run(async () => {
      groupsStore.upsert({ id: group.id, sharing: false });
      try {
        await api.leaveGroup(group.id);
      } catch (e) {
        if (e?.status !== 404) throw e;
      }
      dropGroup(group.id);
      return true;
    });

  const deleteMyCounts = () =>
    run(async () => {
      for (const g of groupsStore.list()) groupsStore.upsert({ id: g.id, sharing: false });
      await api.deleteMyCounts();
      await refreshAll();
      return true;
    });

  return {
    groups,
    countsById,
    loading,
    busy,
    error,
    realtimeOn,
    clearError: () => setError(null),
    refreshAll,
    createGroup,
    joinGroup,
    setSharing,
    leaveGroup,
    deleteMyCounts,
  };
}
