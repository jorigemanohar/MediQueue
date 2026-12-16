import api from './api.js';

function cleanParams(params) {
  const result = {};
  Object.entries(params || {}).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      result[key] = value;
    }
  });
  return result;
}

// ---- Patient ----

export async function fetchMyAppointments({ scope = 'all', page = 0, size = 10 } = {}) {
  const { data } = await api.get('/patients/me/appointments', {
    params: cleanParams({ scope, page, size }),
  });
  return data;
}

export async function bookMyAppointment(payload) {
  const { data } = await api.post('/patients/me/appointments', payload);
  return data;
}

export async function cancelMyAppointment(id, reason) {
  const body = reason && reason.trim() ? { reason: reason.trim() } : {};
  const { data } = await api.patch(`/patients/me/appointments/${id}/cancel`, body);
  return data;
}

export async function rescheduleMyAppointment(id, payload) {
  const { data } = await api.patch(`/patients/me/appointments/${id}/reschedule`, payload);
  return data;
}

// ---- Doctor ----

export async function fetchDoctorAppointments({ date, status, scope = 'all', page = 0, size = 10 } = {}) {
  const { data } = await api.get('/doctor/appointments', {
    params: cleanParams({ date, status, scope, page, size }),
  });
  return data;
}

export async function updateDoctorAppointmentStatus(id, status) {
  const { data } = await api.patch(`/doctor/appointments/${id}/status`, { status });
  return data;
}

// ---- Reception ----

export async function lookupPatients({ query, page = 0, size = 5 } = {}) {
  const { data } = await api.get('/reception/patients', {
    params: cleanParams({ query, page, size }),
  });
  return data;
}

export async function fetchReceptionAppointments({
  patientId, doctorId, date, status, query, scope = 'all', page = 0, size = 10,
} = {}) {
  const { data } = await api.get('/reception/appointments', {
    params: cleanParams({ patientId, doctorId, date, status, query, scope, page, size }),
  });
  return data;
}

export async function bookForPatient(payload) {
  const { data } = await api.post('/reception/appointments', payload);
  return data;
}

export async function cancelReceptionAppointment(id, reason) {
  const body = reason && reason.trim() ? { reason: reason.trim() } : {};
  const { data } = await api.patch(`/reception/appointments/${id}/cancel`, body);
  return data;
}

export async function rescheduleReceptionAppointment(id, payload) {
  const { data } = await api.patch(`/reception/appointments/${id}/reschedule`, payload);
  return data;
}

export async function updateReceptionAppointmentStatus(id, status) {
  const { data } = await api.patch(`/reception/appointments/${id}/status`, { status });
  return data;
}
