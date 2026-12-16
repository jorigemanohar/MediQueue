import { useCallback, useEffect, useState } from 'react';
import {
  NOTIFICATIONS_CHANGED_EVENT,
  fetchUnreadCount,
} from '../services/notificationService.js';

const POLL_INTERVAL_MS = 25000;

export default function useUnreadNotifications() {
  const [unread, setUnread] = useState(0);

  const refresh = useCallback(async () => {
    try {
      const count = await fetchUnreadCount();
      setUnread(Number.isFinite(count) ? count : 0);
    } catch {
      // The badge is best-effort; the notification page surfaces real errors.
    }
  }, []);

  useEffect(() => {
    refresh();
    const intervalId = window.setInterval(refresh, POLL_INTERVAL_MS);
    const handleChanged = () => {
      refresh();
    };
    const handleVisibility = () => {
      if (document.visibilityState === 'visible') {
        refresh();
      }
    };
    window.addEventListener(NOTIFICATIONS_CHANGED_EVENT, handleChanged);
    document.addEventListener('visibilitychange', handleVisibility);
    return () => {
      window.clearInterval(intervalId);
      window.removeEventListener(NOTIFICATIONS_CHANGED_EVENT, handleChanged);
      document.removeEventListener('visibilitychange', handleVisibility);
    };
  }, [refresh]);

  return { unread, refresh };
}
