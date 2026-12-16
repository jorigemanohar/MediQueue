import api from './api';

export async function fetchHealth() {
  const response = await api.get('/health');
  return response.data;
}
