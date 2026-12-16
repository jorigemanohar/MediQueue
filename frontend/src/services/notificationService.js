import api from './api.js';

export const NOTIFICATIONS_CHANGED_EVENT = 'mediqueue:notifications-changed';

export async function fetchNotifications({ filter = 'all', page = 0, size = 10 } = {}) {
  const { data } = await api.get('/notifications', { params: { filter, page, size } });
  return data;
}

export async function fetchUnreadCount() {
  const { data } = await api.get('/notifications/unread-count');
  return data.unread;
}

export async function markNotificationRead(id) {
  const { data } = await api.patch(`/notifications/${id}/read`);
  return data;
}

export async function markAllNotificationsRead() {
  const { data } = await api.post('/notifications/read-all');
  return data;
}

export function announceNotificationsChanged() {
  window.dispatchEvent(new Event(NOTIFICATIONS_CHANGED_EVENT));
}
