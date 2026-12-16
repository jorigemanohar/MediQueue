import api from './api.js';

export async function fetchMyProfile() {
  const { data } = await api.get('/patients/me');
  return data;
}

export async function updateMyProfile(payload) {
  const { data } = await api.put('/patients/me', payload);
  return data;
}

export async function changeMyPassword(payload) {
  const { data } = await api.put('/patients/me/password', payload);
  return data;
}
