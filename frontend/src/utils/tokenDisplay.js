export const TOKEN_STATUS_LABELS = {
  WAITING: 'Waiting',
  CHECKED_IN: 'Checked in',
  IN_CONSULTATION: 'In consultation',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
  NO_SHOW: 'No-show',
  SKIPPED: 'Skipped',
};

export const TOKEN_STATUS_OPTIONS = [
  { value: 'WAITING', label: 'Waiting' },
  { value: 'CHECKED_IN', label: 'Checked in' },
  { value: 'IN_CONSULTATION', label: 'In consultation' },
  { value: 'COMPLETED', label: 'Completed' },
  { value: 'CANCELLED', label: 'Cancelled' },
  { value: 'NO_SHOW', label: 'No-show' },
  { value: 'SKIPPED', label: 'Skipped' },
];

export const TOKEN_SOURCE_LABELS = {
  APPOINTMENT: 'Appointment',
  WALK_IN: 'Walk-in',
};

export const TOKEN_SOURCE_OPTIONS = [
  { value: 'APPOINTMENT', label: 'Appointment' },
  { value: 'WALK_IN', label: 'Walk-in' },
];

export const CHECK_IN_METHOD_LABELS = {
  RECEPTION_QR: 'Reception QR scan',
  RECEPTION_MANUAL: 'Reception manual check-in',
  KIOSK_QR: 'Self-service kiosk',
  WALK_IN: 'Walk-in registration',
};

export function tokenStatusPillClass(status) {
  switch (status) {
    case 'WAITING':
      return 'pill--info';
    case 'CHECKED_IN':
    case 'COMPLETED':
      return 'pill--ok';
    case 'IN_CONSULTATION':
      return 'pill--teal';
    case 'CANCELLED':
      return 'pill--bad';
    case 'NO_SHOW':
    case 'SKIPPED':
      return 'pill--warn';
    default:
      return 'pill--info';
  }
}

export function tokenStatusLabel(status) {
  return TOKEN_STATUS_LABELS[status] || status;
}

export function checkInMethodLabel(method) {
  return CHECK_IN_METHOD_LABELS[method] || method;
}

export function tokenSourceLabel(source) {
  return TOKEN_SOURCE_LABELS[source] || source;
}

export function qrAvailabilityMessage(status) {
  switch (status) {
    case 'CANCELLED':
      return 'This token was cancelled, so its QR code is no longer issued.';
    case 'CHECKED_IN':
      return 'This token has already been checked in. The QR code cannot be reused.';
    case 'COMPLETED':
      return 'This token was completed. The QR code is no longer available.';
    case 'NO_SHOW':
      return 'This token was closed as a no-show.';
    case 'SKIPPED':
      return 'This token was skipped and is closed.';
    case 'IN_CONSULTATION':
      return 'This patient is already in consultation.';
    default:
      return 'A QR code is not available for this token.';
  }
}
