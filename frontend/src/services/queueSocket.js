import { Client } from '@stomp/stompjs';
import { getToken } from '../utils/session.js';

export function resolveWsUrl() {
  const configured = import.meta.env.VITE_WS_URL;
  if (configured) {
    return configured;
  }
  const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws';
  return `${scheme}://${window.location.host}/ws`;
}

export function queueTopic(doctorId, date) {
  return `/topic/queue/${doctorId}/${date}`;
}

export function serviceQueueTopic(queueId, date) {
  return `/topic/service-queue/${queueId}/${date}`;
}

function subscribeToTopic({
  topic,
  anonymous = false,
  onSnapshot,
  onStatus,
  onError,
}) {
  let stopped = false;
  const token = anonymous ? null : getToken();
  const client = new Client({
    brokerURL: resolveWsUrl(),
    reconnectDelay: 3000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
    connectionTimeout: 8000,
    connectHeaders: token ? { Authorization: `Bearer ${token}` } : {},
  });

  client.onConnect = () => {
    if (stopped) {
      return;
    }
    onStatus?.('connected');
    client.subscribe(topic, (message) => {
      if (stopped) {
        return;
      }
      try {
        onSnapshot?.(JSON.parse(message.body));
      } catch {
        // Ignore malformed frames; the next snapshot replaces them.
      }
    });
  };
  client.onWebSocketClose = () => {
    if (!stopped) {
      onStatus?.('reconnecting');
    }
  };
  client.onWebSocketError = () => {
    if (!stopped) {
      onStatus?.('reconnecting');
    }
  };
  client.onStompError = (frame) => {
    if (stopped) {
      return;
    }
    onStatus?.('error');
    onError?.(frame.headers?.message || 'Live queue updates could not be authorized.');
    client.deactivate();
  };

  onStatus?.('connecting');
  client.activate();

  return () => {
    stopped = true;
    onStatus?.('disconnected');
    client.deactivate();
  };
}

/**
 * Opens a STOMP-over-WebSocket subscription for one doctor's daily queue.
 * Returns a cleanup function that closes the connection.
 */
export function subscribeToQueue({
  doctorId,
  date,
  anonymous = false,
  onSnapshot,
  onStatus,
  onError,
}) {
  if (!doctorId || !date) {
    return () => {};
  }
  return subscribeToTopic({
    topic: queueTopic(doctorId, date),
    anonymous,
    onSnapshot,
    onStatus,
    onError,
  });
}

/**
 * Opens a STOMP-over-WebSocket subscription for one laboratory or pharmacy service
 * queue for a single day. Returns a cleanup function that closes the connection.
 */
export function subscribeToServiceQueue({
  queueId,
  date,
  anonymous = false,
  onSnapshot,
  onStatus,
  onError,
}) {
  if (!queueId || !date) {
    return () => {};
  }
  return subscribeToTopic({
    topic: serviceQueueTopic(queueId, date),
    anonymous,
    onSnapshot,
    onStatus,
    onError,
  });
}
