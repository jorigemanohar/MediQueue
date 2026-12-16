import { useEffect, useRef, useState } from 'react';
import { subscribeToServiceQueue } from '../services/queueSocket.js';

export default function useServiceQueueLive({
  queueId,
  date,
  enabled = true,
  anonymous = false,
  onSnapshot,
}) {
  const [status, setStatus] = useState('idle');
  const [socketError, setSocketError] = useState('');
  const callbackRef = useRef(onSnapshot);

  useEffect(() => {
    callbackRef.current = onSnapshot;
  }, [onSnapshot]);

  useEffect(() => {
    if (!enabled || !queueId || !date) {
      setStatus('idle');
      setSocketError('');
      return undefined;
    }
    setSocketError('');
    return subscribeToServiceQueue({
      queueId,
      date,
      anonymous,
      onSnapshot: (snapshot) => callbackRef.current?.(snapshot),
      onStatus: setStatus,
      onError: setSocketError,
    });
  }, [queueId, date, enabled, anonymous]);

  return { status, socketError };
}
