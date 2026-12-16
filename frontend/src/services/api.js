import axios from 'axios';
import { clearSession, getToken } from '../utils/session.js';

export const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '');

const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
  headers: { 'Content-Type': 'application/json' },
});

api.interceptors.request.use((config) => {
  const token = getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

const CREDENTIAL_ENDPOINTS = ['/auth/login', '/auth/register'];

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const url = error?.config?.url || '';
    const isCredentialAttempt = CREDENTIAL_ENDPOINTS.some((path) => url.includes(path));
    if (status === 401 && !isCredentialAttempt) {
      clearSession();
      window.dispatchEvent(new CustomEvent('mediqueue:unauthorized'));
    }
    return Promise.reject(error);
  },
);

export default api;
