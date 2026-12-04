/**
 * Propage le prénom/pseudonyme enregistré sur l'appareil vers les groupes déjà rejoints, afin que les autres
 * membres voient ce nom (et non le nom par défaut « Ami »).
 *
 * - n'appelle le serveur que pour les groupes dont le nom affiché diffère ;
 * - conserve l'état de partage actuel (changer le nom n'active ni ne coupe jamais le partage) ;
 * - échec réseau : silencieux, un nouvel essai a lieu à la prochaine ouverture de l'onglet Amis.
 *
 * @param {{api: {setSharing: Function}, groupsStore: {list: Function, upsert: Function}}} deps
 * @param {string} rawName
 * @returns {Promise<number>} nombre de groupes mis à jour
 */
export async function pushDisplayName({ api, groupsStore }, rawName) {
  const name = String(rawName ?? '').trim().slice(0, 24);
  if (!name) return 0;
  let updated = 0;
  for (const group of groupsStore.list()) {
    if (group.displayName === name) continue;
    try {
      await api.setSharing(group.id, { sharingEnabled: Boolean(group.sharing), displayName: name });
      groupsStore.upsert({ id: group.id, displayName: name });
      updated += 1;
    } catch {
      /* hors ligne ou groupe disparu : sans importance ici */
    }
  }
  return updated;
}
