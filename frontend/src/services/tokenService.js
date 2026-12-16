import axios from 'axios';
import api, { API_BASE_URL } from './api.js';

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

export async function fetchMyTokens({ scope = 'all', page = 0, size = 10 } = {}) {
  const { data } = await api.get('/patients/me/tokens', {
    params: cleanParams({ scope, page, size }),
  });
  return data;
}

export async function fetchMyTokenDetail(id) {
  const { data } = await api.get(`/patients/me/tokens/${id}`);
  return data;
}

// ---- Reception ----

export async function fetchReceptionTokens({
  date, doctorId, status, source, query, page = 0, size = 20,
} = {}) {
  const { data } = await api.get('/reception/tokens', {
    params: cleanParams({ date, doctorId, status, source, query, page, size }),
  });
  return data;
}

export async function fetchReceptionTokenDetail(id) {
  const { data } = await api.get(`/reception/tokens/${id}`);
  return data;
}

export async function issueWalkInToken({ patientId, doctorId }) {
  const { data } = await api.post('/reception/tokens/walk-in', { patientId, doctorId });
  return data;
}

export async function checkInByQr(qrPayload) {
  const { data } = await api.post('/reception/check-ins/qr', { qrPayload });
  return data;
}

export async function checkInManually(tokenId) {
  const { data } = await api.patch(`/reception/tokens/${tokenId}/check-in`);
  return data;
}

// ---- Self-service kiosk (anonymous: never sends a session token) ----

export async function kioskCheckIn(qrPayload) {
  const { data } = await axios.post(
    `${API_BASE_URL}/kiosk/check-in`,
    { qrPayload },
    { headers: { 'Content-Type': 'application/json' }, timeout: 10000 },
  );
  return data;
}
