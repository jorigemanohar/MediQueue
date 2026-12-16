import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import Alert from '../../components/Alert.jsx';
import { fetchMyServiceTokens } from '../../services/serviceQueueService.js';
import { getErrorMessage } from '../../utils/apiError.js';
import { formatDateLong, formatDateTime, todayIso } from '../../utils/format.js';
import { formatWait } from '../../utils/queueDisplay.js';
import {
  serviceStatusLabel,
  serviceStatusPillClass,
  serviceTypeLabel,
  serviceTypePillClass,
} from '../../utils/serviceQueueDisplay.js';

const REFRESH_INTERVAL_MS = 12000;

const SCOPES = [
  { value: 'all', label: 'All' },
  { value: 'active', label: 'Active' },
  { value: 'closed', label: 'Closed' },
];

export default function PatientServiceTokensPage() {
  const [tokens, setTokens] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [scope, setScope] = useState('all');
  const [refreshing, setRefreshing] = useState(false);
  const today = todayIso();

  const loadTokens = useCallback(async (options = {}) => {
    const silent = options?.silent === true;
    if (silent) {
      setRefreshing(true);
    } else {
      setLoading(true);
    }
    setError('');
    try {
      const data = await fetchMyServiceTokens();
      setTokens(data || []);
    } catch (err) {
      if (!silent) {
        setError(getErrorMessage(err, 'Unable to load your service tokens.'));
      }
    } finally {
      if (silent) {
        setRefreshing(false);
      } else {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    loadTokens();
  }, [loadTokens]);

  const hasActive = tokens.some((token) => token.activeInQueue);

  // Statuses and queue positions are also refreshed by notifications; polling keeps the
  // estimates current while a token is active.
  useEffect(() => {
    if (!hasActive) {
      return undefined;
    }
    const timer = window.setInterval(() => {
      loadTokens({ silent: true });
    }, REFRESH_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [hasActive, loadTokens]);

  const activeCount = tokens.filter((token) => token.activeInQueue).length;
  const closedCount = tokens.length - activeCount;
  const visibleTokens = tokens.filter((token) => {
    if (scope === 'active') {
      return token.activeInQueue;
    }
    if (scope === 'closed') {
      return !token.activeInQueue;
    }
    return true;
  });

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Patient</p>
        <h1>Service Tokens</h1>
        <p className="page-head__subtitle">
          Laboratory and pharmacy tokens issued by your doctor appear here. Follow your position
          at the service counter, see how long the wait is likely to be, and check when your
          service is completed.
        </p>
      </header>

      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">My service tokens</h2>
            <p className="card__subtitle">
              {loading
                ? 'Loading service tokens'
                : `${tokens.length} token${tokens.length === 1 ? '' : 's'} · ${activeCount} active · ${closedCount} closed`}
              {hasActive ? ' · refreshes automatically' : ''}
            </p>
          </div>
          <div className="btn-row">
            <Link to="/patient/appointments" className="btn btn--ghost btn--sm">
              My appointments
            </Link>
            <button
              type="button"
              className="btn btn--ghost btn--sm"
              onClick={() => loadTokens({ silent: true })}
              disabled={loading || refreshing}
            >
              {refreshing ? 'Refreshing…' : 'Refresh'}
            </button>
          </div>
        </div>

        {tokens.length > 0 && (
          <div className="segmented" role="group" aria-label="Service token scope">
            {SCOPES.map((item) => (
              <button
                key={item.value}
                type="button"
                className={`segmented__btn${scope === item.value ? ' segmented__btn--active' : ''}`}
                onClick={() => setScope(item.value)}
                aria-pressed={scope === item.value}
              >
                {item.label}
              </button>
            ))}
          </div>
        )}

        {loading && (
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading your service tokens…</span>
          </div>
        )}

        {!loading && error && (
          <div className="stack-sm">
            <Alert type="error">{error}</Alert>
            <div>
              <button type="button" className="btn btn--ghost btn--sm" onClick={() => loadTokens()}>
                Try again
              </button>
            </div>
          </div>
        )}

        {!loading && !error && tokens.length === 0 && (
          <p className="empty-state">
            You have no laboratory or pharmacy service tokens yet. Your doctor issues them during a
            consultation, and they will appear here as soon as they are created.
          </p>
        )}

        {!loading && !error && tokens.length > 0 && visibleTokens.length === 0 && (
          <p className="empty-state">
            {scope === 'active'
              ? 'You have no active service tokens. Open the Closed tab to see past tokens.'
              : 'No closed service tokens yet.'}
          </p>
        )}

        {!loading && !error && visibleTokens.length > 0 && (
          <div className="token-list">
            {visibleTokens.map((token) => (
              <article
                key={token.tokenId}
                className={`token-card${token.activeInQueue ? ' token-card--active' : ''}`}
              >
                <div className="token-card__main">
                  <div className="token-card__number" aria-label={`Token number ${token.tokenNumber}`}>
                    {token.tokenNumber}
                  </div>
                  <div className="token-card__info">
                    <h3 className="token-card__doctor">{token.serviceName}</h3>
                    <p className="muted">
                      {token.queueName} ({token.queueCode}) · {token.branchName},{' '}
                      {token.hospitalName}
                    </p>
                    <p className="token-card__meta">
                      <strong>{formatDateLong(token.tokenDate)}</strong>
                      {token.tokenDate === today ? ' · today' : ''}
                      {token.doctorName ? ` · Ordered by ${token.doctorName}` : ''}
                    </p>
                    {token.notes && (
                      <p className="token-card__meta">
                        <strong>Notes:</strong> {token.notes}
                      </p>
                    )}
                    {token.calledAt && (
                      <p className="token-card__meta">
                        <strong>Called:</strong> {formatDateTime(token.calledAt)}
                        {token.callCount > 1 ? ` · call #${token.callCount}` : ''}
                      </p>
                    )}
                    {token.serviceStartedAt && (
                      <p className="token-card__meta">
                        <strong>Service started:</strong> {formatDateTime(token.serviceStartedAt)}
                      </p>
                    )}
                    {token.completedAt && (
                      <p className="token-card__meta">
                        <strong>Completed:</strong> {formatDateTime(token.completedAt)}
                      </p>
                    )}
                    {token.closeReason && (
                      <p className="token-card__meta">
                        <strong>Closed:</strong> {token.closeReason}
                      </p>
                    )}

                    <p
                      className={`live-panel__position${token.activeInQueue ? ' live-panel__position--active' : ''}`}
                    >
                      {token.positionLabel}
                    </p>

                    {token.activeInQueue && (
                      <div className="live-stats">
                        <div className="live-stat">
                          <span className="live-stat__value">{token.patientsAhead}</span>
                          <span className="live-stat__label">Patients ahead</span>
                        </div>
                        <div className="live-stat">
                          <span className="live-stat__value">
                            {formatWait(token.estimatedWaitMinutes)}
                          </span>
                          <span className="live-stat__label">Estimated wait</span>
                        </div>
                        <div className="live-stat">
                          <span className="live-stat__value">{token.averageServiceMinutes} min</span>
                          <span className="live-stat__label">Average per patient</span>
                        </div>
                      </div>
                    )}

                    {token.activeInQueue && (
                      <p className="field__hint">
                        Estimates use this counter&rsquo;s usual {token.averageServiceMinutes}-minute
                        service time. Please stay near the {serviceTypeLabel(token.serviceType).toLowerCase()}{' '}
                        counter when your token is close to being called.
                      </p>
                    )}
                  </div>
                  <div className="token-card__side">
                    <span className={`pill ${serviceTypePillClass(token.serviceType)}`}>
                      {serviceTypeLabel(token.serviceType).toUpperCase()}
                    </span>
                    <span className={`pill ${serviceStatusPillClass(token.status)}`}>
                      {serviceStatusLabel(token.status).toUpperCase()}
                    </span>
                  </div>
                </div>
              </article>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
