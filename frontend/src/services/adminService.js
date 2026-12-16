import api from './api.js';

export async function fetchUsers({ role, query, page = 0, size = 10 } = {}) {
  const params = { page, size };
  if (role) {
    params.role = role;
  }
  if (query && query.trim()) {
    params.query = query.trim();
  }
  const { data } = await api.get('/admin/users', { params });
  return data;
}

export async function createStaffAccount(payload) {
  const { data } = await api.post('/admin/users', payload);
  return data;
}

export async function setUserEnabled(id, enabled) {
  const { data } = await api.patch(`/admin/users/${id}/enabled`, { enabled });
  return data;
}

export async function fetchAuditLogs({ action, page = 0, size = 15 } = {}) {
  const params = { page, size };
  if (action && action.trim()) {
    params.action = action.trim();
  }
  const { data } = await api.get('/admin/audit-logs', { params });
  return data;
}

export async function fetchAnalyticsOverview({ from, to } = {}) {
  const params = {};
  if (from) {
    params.from = from;
  }
  if (to) {
    params.to = to;
  }
  const { data } = await api.get('/admin/analytics/overview', { params });
  return data;
}
