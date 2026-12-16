export const QUEUE_EVENT_LABELS = {
  TOKEN_CALLED: 'Token called',
  TOKEN_RECALLED: 'Token recalled',
  TOKEN_SKIPPED: 'Token skipped',
  CONSULTATION_STARTED: 'Consultation started',
  CONSULTATION_COMPLETED: 'Consultation completed',
};

export function queueEventLabel(type) {
  return QUEUE_EVENT_LABELS[type] || type;
}

export function queueEventPillClass(type) {
  switch (type) {
    case 'TOKEN_CALLED':
      return 'pill--info';
    case 'TOKEN_RECALLED':
    case 'TOKEN_SKIPPED':
      return 'pill--warn';
    case 'CONSULTATION_STARTED':
      return 'pill--teal';
    case 'CONSULTATION_COMPLETED':
      return 'pill--ok';
    default:
      return 'pill--info';
  }
}

export const LIVE_STATUS_LABELS = {
  idle: 'Live updates offline',
  connecting: 'Connecting…',
  connected: 'Live',
  reconnecting: 'Reconnecting…',
  error: 'Live updates unavailable',
  disconnected: 'Disconnected',
};

export function liveStatusLabel(status) {
  return LIVE_STATUS_LABELS[status] || status;
}

export function liveStatusPillClass(status) {
  switch (status) {
    case 'connected':
      return 'pill--ok';
    case 'connecting':
    case 'reconnecting':
      return 'pill--warn';
    case 'error':
      return 'pill--bad';
    default:
      return 'pill--info';
  }
}

export function formatWait(minutes) {
  if (minutes == null) {
    return '—';
  }
  if (minutes === 0) {
    return '0 min';
  }
  if (minutes < 60) {
    return `${minutes} min`;
  }
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  return rest ? `${hours} h ${rest} min` : `${hours} h`;
}
