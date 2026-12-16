import axios from 'axios';
import api, { API_BASE_URL } from './api.js';

// ---- Doctor live queue ----

export async function fetchDoctorQueue(date) {
  const { data } = await api.get('/doctor/queue', {
    params: date ? { date } : {},
  });
  return data;
}

export async function doctorCallNext() {
  const { data } = await api.post('/doctor/queue/call-next');
  return data;
}

export async function doctorRecall() {
  const { data } = await api.post('/doctor/queue/recall');
  return data;
}

export async function doctorSkip(reason) {
  const { data } = await api.post('/doctor/queue/skip', reason ? { reason } : {});
  return data;
}

export async function doctorStartConsultation() {
  const { data } = await api.post('/doctor/queue/start-consultation');
  return data;
}

export async function doctorCompleteConsultation() {
  const { data } = await api.post('/doctor/queue/complete-consultation');
  return data;
}

// ---- Reception live queue board ----

export async function fetchReceptionQueueBoard({ date, doctorId } = {}) {
  const params = {};
  if (date) {
    params.date = date;
  }
  if (doctorId) {
    params.doctorId = doctorId;
  }
  const { data } = await api.get('/reception/queue', { params });
  return data;
}

export async function receptionCallNext(doctorId) {
  const { data } = await api.post(`/reception/queue/${doctorId}/call-next`);
  return data;
}

export async function receptionRecall(doctorId) {
  const { data } = await api.post(`/reception/queue/${doctorId}/recall`);
  return data;
}

export async function receptionSkip(doctorId, reason) {
  const { data } = await api.post(`/reception/queue/${doctorId}/skip`, reason ? { reason } : {});
  return data;
}

// ---- Patient live position ----

export async function fetchMyTokenQueue(tokenId) {
  const { data } = await api.get(`/patients/me/tokens/${tokenId}/queue`);
  return data;
}

// ---- Public waiting-room display (anonymous: never sends a session token) ----

const anonymousConfig = {
  headers: { 'Content-Type': 'application/json' },
  timeout: 10000,
};

export async function fetchKioskQueueDoctors() {
  const { data } = await axios.get(`${API_BASE_URL}/kiosk/queue/doctors`, anonymousConfig);
  return data;
}

export async function fetchKioskQueue(doctorId, date) {
  const { data } = await axios.get(`${API_BASE_URL}/kiosk/queue/${doctorId}`, {
    ...anonymousConfig,
    params: date ? { date } : {},
  });
  return data;
}
