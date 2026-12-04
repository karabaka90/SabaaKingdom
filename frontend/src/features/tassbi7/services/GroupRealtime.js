/**
 * Signal temps réel des groupes (STOMP natif sur le broker Sabaa existant).
 * - Chargé à la demande (import dynamique) et UNIQUEMENT quand l'onglet « Amis » est ouvert avec au moins un groupe.
 * - Le serveur n'envoie qu'un signal « changé » sans donnée : on recharge ensuite via l'API authentifiée.
 * - Aucun polling : si la connexion échoue, l'écran reste utilisable (bouton d'actualisation, rechargement au retour).
 */
export function realtimeUrl() {
  const wsBase = import.meta.env?.VITE_WS_BASE_URL || (typeof window !== 'undefined' ? window.location.origin : '');
  return `${wsBase.replace(/^http/, 'ws').replace(/\/$/, '')}/api/tassbi7/ws`;
}

/**
 * @param {string[]} groupIds
 * @param {(groupId: string) => void} onChanged
 * @returns {Promise<{close: () => void}>}
 */
export async function connectGroupRealtime(groupIds, onChanged) {
  if (!groupIds.length || typeof WebSocket === 'undefined') return { close() {} };
  const { Client } = await import('@stomp/stompjs');
  const client = new Client({
    brokerURL: realtimeUrl(),
    reconnectDelay: 8000,
    heartbeatIncoming: 20000,
    heartbeatOutgoing: 20000,
    onConnect: () => {
      for (const id of groupIds) {
        client.subscribe(`/topic/tassbi7/group/${id}`, () => onChanged(id));
      }
    },
    // Rejet d'autorisation, session expirée… : on s'arrête, l'actualisation manuelle reste disponible.
    onStompError: () => client.deactivate(),
  });
  client.activate();
  return {
    close() {
      client.deactivate();
    },
  };
}
