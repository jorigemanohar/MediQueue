import axios from 'axios';
import api, { API_BASE_URL } from './api.js';

// ---- Doctor service orders (laboratory & pharmacy) ----

export async function fetchDoctorServiceOrderContext() {
  const { data } = await api.get('/doctor/service-orders/context');
  return data;
}

export async function fetchDoctorServiceOrders() {
  const { data } = await api.get('/doctor/service-orders');
  return data;
}

export async function createDoctorServiceOrder(payload) {
  const { data } = await api.post('/doctor/service-orders', payload);
  return data;
}

// ---- Laboratory / pharmacy staff console ----

export async function fetchServiceQueueBoard(scope, date) {
  const { data } = await api.get(`/${scope}/queue`, {
    params: date ? { date } : {},
  });
  return data;
}

export async function fetchServiceQueue(scope, queueId, date) {
  const { data } = await api.get(`/${scope}/queue/${queueId}`, {
    params: date ? { date } : {},
  });
  return data;
}

export async function serviceCallNext(scope, queueId) {
  const { data } = await api.post(`/${scope}/queue/${queueId}/call-next`);
  return data;
}

export async function serviceRecall(scope, queueId) {
  const { data } = await api.post(`/${scope}/queue/${queueId}/recall`);
  return data;
}

export async function serviceSkip(scope, queueId, reason) {
  const { data } = await api.post(`/${scope}/queue/${queueId}/skip`, reason ? { reason } : {});
  return data;
}

export async function serviceStart(scope, queueId) {
  const { data } = await api.post(`/${scope}/queue/${queueId}/start-service`);
  return data;
}

export async function serviceComplete(scope, queueId) {
  const { data } = await api.post(`/${scope}/queue/${queueId}/complete-service`);
  return data;
}

export async function serviceCancelToken(scope, queueId, tokenId, reason) {
  const { data } = await api.post(
    `/${scope}/queue/${queueId}/tokens/${tokenId}/cancel`,
    reason ? { reason } : {},
  );
  return data;
}

// ---- Patient service tokens ----

export async function fetchMyServiceTokens() {
  const { data } = await api.get('/patients/me/service-tokens');
  return data;
}

// ---- Public service queue display (anonymous: never sends a session token) ----

const anonymousConfig = {
  headers: { 'Content-Type': 'application/json' },
  timeout: 10000,
};

export async function fetchKioskServiceQueues() {
  const { data } = await axios.get(`${API_BASE_URL}/kiosk/service-queue/queues`, anonymousConfig);
  return data;
}

export async function fetchKioskServiceQueue(queueId, date) {
  const { data } = await axios.get(`${API_BASE_URL}/kiosk/service-queue/${queueId}`, {
    ...anonymousConfig,
    params: date ? { date } : {},
  });
  return data;
}
