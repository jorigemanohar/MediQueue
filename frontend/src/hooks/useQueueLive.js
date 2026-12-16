import { useEffect, useRef, useState } from 'react';
import { subscribeToQueue } from '../services/queueSocket.js';

export default function useQueueLive({
  doctorId,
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
    if (!enabled || !doctorId || !date) {
      setStatus('idle');
      setSocketError('');
      return undefined;
    }
    setSocketError('');
    return subscribeToQueue({
      doctorId,
      date,
      anonymous,
      onSnapshot: (snapshot) => callbackRef.current?.(snapshot),
      onStatus: setStatus,
      onError: setSocketError,
    });
  }, [doctorId, date, enabled, anonymous]);

  return { status, socketError };
}
