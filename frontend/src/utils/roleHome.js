export const ROLE_LABELS = {
  PATIENT: 'Patient',
  DOCTOR: 'Doctor',
  RECEPTIONIST: 'Receptionist',
  ADMIN: 'Administrator',
  LAB_STAFF: 'Laboratory Staff',
  PHARMACY_STAFF: 'Pharmacy Staff',
};

export function roleHome(role) {
  if (role === 'PATIENT') {
    return '/patient';
  }
  if (role === 'ADMIN') {
    return '/admin/users';
  }
  if (role === 'DOCTOR') {
    return '/doctor/appointments';
  }
  if (role === 'RECEPTIONIST') {
    return '/reception/appointments';
  }
  if (role === 'LAB_STAFF') {
    return '/lab/queue';
  }
  if (role === 'PHARMACY_STAFF') {
    return '/pharmacy/queue';
  }
  return '/portal';
}
