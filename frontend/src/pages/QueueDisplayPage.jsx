import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import AccessibilityControls from '../components/AccessibilityControls.jsx';
import Alert from '../components/Alert.jsx';
import BrandMark from '../components/BrandMark.jsx';
import LiveBadge from '../components/LiveBadge.jsx';
import QueueSnapshotBoard from '../components/QueueSnapshotBoard.jsx';
import SkipLink from '../components/SkipLink.jsx';
import { useTranslation } from '../context/PreferencesContext.jsx';
import useQueueLive from '../hooks/useQueueLive.js';
import useVoiceAnnouncement, { spokenToken } from '../hooks/useVoiceAnnouncement.js';
import { fetchKioskQueue, fetchKioskQueueDoctors } from '../services/queueService.js';
import { getErrorMessage } from '../utils/apiError.js';
import { formatDateLong, formatDateTime, todayIso } from '../utils/format.js';

const POLL_INTERVAL_MS = 10000;

export default function QueueDisplayPage() {
  const t = useTranslation();
  const { announce } = useVoiceAnnouncement();
  const today = todayIso();
  const [searchParams, setSearchParams] = useSearchParams();
  const [doctors, setDoctors] = useState([]);
  const [doctorsLoading, setDoctorsLoading] = useState(true);
  const [doctorsError, setDoctorsError] = useState('');
  const [snapshot, setSnapshot] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const requestedDoctorId = searchParams.get('doctorId');
  const doctor = doctors.find((item) => String(item.doctorId) === String(requestedDoctorId))
    || doctors[0]
    || null;
  const doctorId = doctor?.doctorId ?? null;

  const loadDoctors = useCallback(async () => {
    setDoctorsLoading(true);
    setDoctorsError('');
    try {
      const data = await fetchKioskQueueDoctors();
      setDoctors(data);
    } catch (err) {
      setDoctors([]);
      setDoctorsError(getErrorMessage(err, t('queueDisplay.errorDoctors')));
    } finally {
      setDoctorsLoading(false);
    }
  }, [t]);

  useEffect(() => {
    loadDoctors();
  }, [loadDoctors]);

  const loadSnapshot = useCallback(async (silent = false) => {
    if (!doctorId) {
      return;
    }
    if (!silent) {
      setLoading(true);
    }
    setError('');
    try {
      setSnapshot(await fetchKioskQueue(doctorId, today));
    } catch (err) {
      if (!silent) {
        setSnapshot(null);
        setError(getErrorMessage(err, t('queueDisplay.errorQueue')));
      }
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  }, [doctorId, today, t]);

  useEffect(() => {
    setSnapshot(null);
    setError('');
    loadSnapshot();
  }, [loadSnapshot]);

  const { status: liveStatus } = useQueueLive({
    doctorId,
    date: today,
    anonymous: true,
    enabled: Boolean(doctorId),
    onSnapshot: setSnapshot,
  });

  // Polling fallback keeps the display accurate when the WebSocket is not connected.
  useEffect(() => {
    if (!doctorId || liveStatus === 'connected') {
      return undefined;
    }
    const timer = window.setInterval(() => {
      loadSnapshot(true);
    }, POLL_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [doctorId, liveStatus, loadSnapshot]);

  const called = snapshot?.called;
  const snapshotDate = snapshot?.tokenDate;
  useEffect(() => {
    if (!called || !doctor) {
      return;
    }
    const key = `${doctorId}|${snapshotDate}|${called.tokenNumber}|${called.callCount ?? 1}`;
    announce(
      key,
      t('voice.doctorCalled', { token: spokenToken(called.tokenNumber), doctor: doctor.doctorName }),
    );
  }, [called, doctor, doctorId, snapshotDate, announce, t]);

  const handleDoctorChange = (event) => {
    const nextId = event.target.value;
    if (nextId) {
      setSearchParams({ doctorId: nextId }, { replace: true });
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
            <Link to="/" className="btn btn--ghost btn--sm">{t('nav.home')}</Link>
          </nav>
          <AccessibilityControls showVoice />
        </div>
      </header>

      <main className="display-main" id="main-content" tabIndex={-1}>
        <div className="display-head">
          <div>
            <p className="eyebrow">{t('queueDisplay.eyebrow')}</p>
            <h1>{doctor ? doctor.doctorName : t('queueDisplay.titleFallback')}</h1>
            <p className="display-subtitle">
              {doctor
                ? `${doctor.specialization} · ${doctor.departmentName} · ${doctor.branchName}, ${doctor.hospitalName}`
                : t('queueDisplay.subtitleFallback')}
            </p>
          </div>
          <div className="display-controls">
            <LiveBadge status={liveStatus} />
            <div className="field field--inline">
              <label htmlFor="display-doctor">{t('queueDisplay.doctorLabel')}</label>
              <select
                id="display-doctor"
                value={doctorId ?? ''}
                onChange={handleDoctorChange}
                disabled={doctorsLoading || doctors.length === 0}
              >
                {doctors.length === 0 && (
                  <option value="">
                    {doctorsLoading ? t('queueDisplay.loadingDoctors') : t('queueDisplay.noDoctorsOption')}
                  </option>
                )}
                {doctors.map((item) => (
                  <option key={item.doctorId} value={item.doctorId}>
                    {item.doctorName} — {item.departmentName}, {item.branchName}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>

        <Alert type="error">{doctorsError}</Alert>

        {doctorsLoading && (
          <div className="card">
            <div className="loading-row" role="status">
              <span className="spinner" aria-hidden="true" />
              <span>{t('queueDisplay.loadingDoctorsStatus')}</span>
            </div>
          </div>
        )}

        {!doctorsLoading && !doctorsError && doctors.length === 0 && (
          <div className="card">
            <p className="empty-state">{t('queueDisplay.noDoctors')}</p>
          </div>
        )}

        {!doctorsLoading && !doctorsError && doctor && loading && (
          <div className="card">
            <div className="loading-row" role="status">
              <span className="spinner" aria-hidden="true" />
              <span>{t('queueDisplay.loadingQueueStatus')}</span>
            </div>
          </div>
        )}

        {!doctorsLoading && !doctorsError && doctor && !loading && error && (
          <div className="card stack-sm">
            <Alert type="error">{error}</Alert>
            <div>
              <button type="button" className="btn btn--ghost btn--sm" onClick={() => loadSnapshot()}>
                {t('queueDisplay.tryAgain')}
              </button>
            </div>
          </div>
        )}

        {!doctorsLoading && !doctorsError && doctor && !loading && !error && snapshot && (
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
              <QueueSnapshotBoard snapshot={snapshot} maxWaiting={12} large />
            </div>

            <p className="display-note">{t('queueDisplay.note')}</p>
          </>
        )}
      </main>

      <footer className="site-footer">
        {t('common.footer.full')}
      </footer>
    </div>
  );
}
