export const SERVICE_TYPE_LABELS = {
  LABORATORY: 'Laboratory',
  PHARMACY: 'Pharmacy',
};

export function serviceTypeLabel(type) {
  return SERVICE_TYPE_LABELS[type] || type;
}

export function serviceTypePillClass(type) {
  return type === 'PHARMACY' ? 'pill--ok' : 'pill--teal';
}

export const SERVICE_STATUS_LABELS = {
  WAITING: 'Waiting',
  CALLED: 'Called',
  IN_SERVICE: 'In service',
  COMPLETED: 'Completed',
  SKIPPED: 'Skipped',
  CANCELLED: 'Cancelled',
};

export function serviceStatusLabel(status) {
  return SERVICE_STATUS_LABELS[status] || status;
}

export function serviceStatusPillClass(status) {
  switch (status) {
    case 'WAITING':
      return 'pill--info';
    case 'CALLED':
    case 'SKIPPED':
      return 'pill--warn';
    case 'IN_SERVICE':
      return 'pill--teal';
    case 'COMPLETED':
      return 'pill--ok';
    case 'CANCELLED':
      return 'pill--bad';
    default:
      return 'pill--info';
  }
}
