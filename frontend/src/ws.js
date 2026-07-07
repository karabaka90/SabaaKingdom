import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client/dist/sockjs';

/**
 * WebSocket STOMP pour une session quiz.
 * Met en file les envois tant que la souscription n'est pas active (évite de perdre session.next au 1er clic).
 */
export function createSessionSocket(sessionId, onEvent, { onReady } = {}) {
  const wsBase = import.meta.env.VITE_WS_BASE_URL || '';
  const pendingPublishes = [];
  let stompReady = false;

  const client = new Client({
    webSocketFactory: () => new SockJS(`${wsBase}/ws`),
    reconnectDelay: 1200,
    onConnect: () => {
      client.subscribe(`/topic/session/${sessionId}`, (message) => {
        onEvent(JSON.parse(message.body));
      });
      stompReady = true;
      const queue = pendingPublishes.splice(0, pendingPublishes.length);
      for (const { destination, body } of queue) {
        client.publish({ destination, body: JSON.stringify(body) });
      }
      onReady?.();
    },
    onDisconnect: () => {
      stompReady = false;
    },
  });
  client.activate();

  return {
    publish(destination, body) {
      if (stompReady && client.connected) {
        client.publish({ destination, body: JSON.stringify(body) });
        return true;
      }
      pendingPublishes.push({ destination, body });
      return false;
    },
    isReady() {
      return stompReady && client.connected;
    },
    deactivate() {
      stompReady = false;
      pendingPublishes.length = 0;
      client.deactivate();
    },
  };
}
