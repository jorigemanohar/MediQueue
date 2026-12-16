import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import AccessibilityControls from '../components/AccessibilityControls.jsx';
import Alert from '../components/Alert.jsx';
import BrandMark from '../components/BrandMark.jsx';
import LiveBadge from '../components/LiveBadge.jsx';
import ServiceSnapshotBoard from '../components/ServiceSnapshotBoard.jsx';
import SkipLink from '../components/SkipLink.jsx';
import { useTranslation } from '../context/PreferencesContext.jsx';
import useServiceQueueLive from '../hooks/useServiceQueueLive.js';
import useVoiceAnnouncement, { spokenToken } from '../hooks/useVoiceAnnouncement.js';
import {
  fetchKioskServiceQueue,
  fetchKioskServiceQueues,
} from '../services/serviceQueueService.js';
import { getErrorMessage } from '../utils/apiError.js';
import { formatDateLong, formatDateTime, todayIso } from '../utils/format.js';
import { serviceTypeLabel } from '../utils/serviceQueueDisplay.js';

const POLL_INTERVAL_MS = 10000;

export default function ServiceQueueDisplayPage() {
  const t = useTranslation();
  const { announce } = useVoiceAnnouncement();
  const today = todayIso();
  const [searchParams, setSearchParams] = useSearchParams();
  const [queues, setQueues] = useState([]);
  const [queuesLoading, setQueuesLoading] = useState(true);
  const [queuesError, setQueuesError] = useState('');
  const [snapshot, setSnapshot] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const serviceTypeText = useCallback((type) => {
    const key = `serviceDisplay.type.${type}`;
    const translated = t(key);
    return translated === key ? serviceTypeLabel(type) : translated;
  }, [t]);

  const requestedQueueId = searchParams.get('queueId');
  const queue = queues.find((item) => String(item.queueId) === String(requestedQueueId))
    || queues[0]
    || null;
  const queueId = queue?.queueId ?? null;

  const loadQueues = useCallback(async () => {
    setQueuesLoading(true);
    setQueuesError('');
    try {
      const data = await fetchKioskServiceQueues();
      setQueues(data);
    } catch (err) {
      setQueues([]);
      setQueuesError(getErrorMessage(err, t('serviceDisplay.errorCounters')));
    } finally {
      setQueuesLoading(false);
    }
  }, [t]);

  useEffect(() => {
    loadQueues();
  }, [loadQueues]);

  const loadSnapshot = useCallback(async (silent = false) => {
    if (!queueId) {
      return;
    }
    if (!silent) {
      setLoading(true);
    }
    setError('');
    try {
      setSnapshot(await fetchKioskServiceQueue(queueId, today));
    } catch (err) {
      if (!silent) {
        setSnapshot(null);
        setError(getErrorMessage(err, t('serviceDisplay.errorQueue')));
      }
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  }, [queueId, today, t]);

  useEffect(() => {
    setSnapshot(null);
    setError('');
    loadSnapshot();
  }, [loadSnapshot]);

  const { status: liveStatus } = useServiceQueueLive({
    queueId,
    date: today,
    anonymous: true,
    enabled: Boolean(queueId),
    onSnapshot: setSnapshot,
  });

  // Polling fallback keeps the display accurate when the WebSocket is not connected.
  useEffect(() => {
    if (!queueId || liveStatus === 'connected') {
      return undefined;
    }
    const timer = window.setInterval(() => {
      loadSnapshot(true);
    }, POLL_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [queueId, liveStatus, loadSnapshot]);

  const called = snapshot?.called;
  const snapshotDate = snapshot?.tokenDate;
  useEffect(() => {
    if (!called || !queue) {
      return;
    }
    const key = `${queueId}|${snapshotDate}|${called.tokenNumber}|${called.callCount ?? 1}`;
    announce(
      key,
      t('voice.serviceCalled', {
        token: spokenToken(called.tokenNumber),
        counter: serviceTypeText(queue.serviceType),
      }),
    );
  }, [called, queue, queueId, snapshotDate, announce, t, serviceTypeText]);

  const handleQueueChange = (event) => {
    const nextId = event.target.value;
    if (nextId) {
      setSearchParams({ queueId: nextId }, { replace: true });
    }
  };

  return (
    <div className="display-page">
      <SkipLink />
      <header className="display-topbar">
        <Link to="/" className="brand">
          <BrandMark />
          <span className="brand-name">MediQueue</span>
        </Link>
        <div className="topbar__tools">
          <nav className="topnav" aria-label={t('nav.display')}>
            <Link to="/kiosk" className="btn btn--ghost btn--sm">{t('nav.kioskCheckIn')}</Link>
            <Link to="/queue-display" className="btn btn--ghost btn--sm">{t('nav.doctorQueues')}</Link>
            <Link to="/" className="btn btn--ghost btn--sm">{t('nav.home')}</Link>
          </nav>
          <AccessibilityControls showVoice />
        </div>
      </header>

      <main className="display-main" id="main-content" tabIndex={-1}>
        <div className="display-head">
          <div>
            <p className="eyebrow">{t('serviceDisplay.eyebrow')}</p>
            <h1>{queue ? queue.queueName : t('serviceDisplay.titleFallback')}</h1>
            <p className="display-subtitle">
              {queue
                ? t('serviceDisplay.subtitle', {
                  type: serviceTypeText(queue.serviceType),
                  code: queue.queueCode,
                  branch: queue.branchName,
                  hospital: queue.hospitalName,
                })
                : t('serviceDisplay.subtitleFallback')}
            </p>
          </div>
          <div className="display-controls">
            <LiveBadge status={liveStatus} />
            <div className="field field--inline">
              <label htmlFor="display-service-queue">{t('serviceDisplay.counterLabel')}</label>
              <select
                id="display-service-queue"
                value={queueId ?? ''}
                onChange={handleQueueChange}
                disabled={queuesLoading || queues.length === 0}
              >
                {queues.length === 0 && (
                  <option value="">
                    {queuesLoading ? t('serviceDisplay.loadingCounters') : t('serviceDisplay.noCountersOption')}
                  </option>
                )}
                {queues.map((item) => (
                  <option key={item.queueId} value={item.queueId}>
                    {item.queueName} ({item.queueCode}) — {serviceTypeText(item.serviceType)},{' '}
                    {item.branchName}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>

        <Alert type="error">{queuesError}</Alert>

        {queuesLoading && (
          <div className="card">
            <div className="loading-row" role="status">
              <span className="spinner" aria-hidden="true" />
              <span>{t('serviceDisplay.loadingCountersStatus')}</span>
            </div>
          </div>
        )}

        {!queuesLoading && !queuesError && queues.length === 0 && (
          <div className="card">
            <p className="empty-state">{t('serviceDisplay.noCounters')}</p>
          </div>
        )}

        {!queuesLoading && !queuesError && queue && loading && (
          <div className="card">
            <div className="loading-row" role="status">
              <span className="spinner" aria-hidden="true" />
              <span>{t('serviceDisplay.loadingQueueStatus')}</span>
            </div>
          </div>
        )}

        {!queuesLoading && !queuesError && queue && !loading && error && (
          <div className="card stack-sm">
            <Alert type="error">{error}</Alert>
            <div>
              <button type="button" className="btn btn--ghost btn--sm" onClick={() => loadSnapshot()}>
                {t('queueDisplay.tryAgain')}
              </button>
            </div>
          </div>
        )}

        {!queuesLoading && !queuesError && queue && !loading && !error && snapshot && (
          <>
            <div className="display-meta">
              <span className="pill pill--info">{formatDateLong(snapshot.tokenDate)}</span>
              <span className="muted">
                {t('queueDisplay.updated', {
                  time: formatDateTime(snapshot.serverTime),
                  mode: liveStatus === 'connected'
                    ? t('queueDisplay.streamingLive')
                    : t('queueDisplay.reconnecting'),
                })}
              </span>
            </div>

            <div className="card display-board-card">
              <ServiceSnapshotBoard snapshot={snapshot} maxWaiting={12} large />
            </div>

            <p className="display-note">{t('serviceDisplay.note')}</p>
          </>
        )}
      </main>

      <footer className="site-footer">
        {t('common.footer.full')}
      </footer>
    </div>
  );
}
