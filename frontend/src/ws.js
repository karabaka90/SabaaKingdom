import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client/dist/sockjs';

export function createSessionSocket(sessionId, onEvent) {
  const wsBase = import.meta.env.VITE_WS_BASE_URL || '';
  const client = new Client({
    webSocketFactory: () => new SockJS(`${wsBase}/ws`),
    reconnectDelay: 1200,
    onConnect: () => {
      client.subscribe(`/topic/session/${sessionId}`, (message) => {
        onEvent(JSON.parse(message.body));
      });
    },
  });
  client.activate();
  return client;
}
