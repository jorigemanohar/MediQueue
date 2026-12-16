export const APPOINTMENT_STATUS_LABELS = {
  BOOKED: 'Booked',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
  NO_SHOW: 'No-show',
};

export const APPOINTMENT_STATUS_OPTIONS = [
  { value: 'BOOKED', label: 'Booked' },
  { value: 'COMPLETED', label: 'Completed' },
  { value: 'CANCELLED', label: 'Cancelled' },
  { value: 'NO_SHOW', label: 'No-show' },
];

export function statusPillClass(status) {
  switch (status) {
    case 'BOOKED':
      return 'pill--info';
    case 'COMPLETED':
      return 'pill--ok';
    case 'NO_SHOW':
      return 'pill--warn';
    case 'CANCELLED':
      return 'pill--bad';
    default:
      return 'pill--info';
  }
}
