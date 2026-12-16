import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import Alert from '../../components/Alert.jsx';
import LiveBadge from '../../components/LiveBadge.jsx';
import useQueueLive from '../../hooks/useQueueLive.js';
import { fetchMyTokenQueue } from '../../services/queueService.js';
import { fetchMyTokenDetail, fetchMyTokens } from '../../services/tokenService.js';
import { getErrorMessage } from '../../utils/apiError.js';
import {
  formatDateLong,
  formatDateTime,
  formatTime,
  todayIso,
} from '../../utils/format.js';
import { formatWait } from '../../utils/queueDisplay.js';
import {
  checkInMethodLabel,
  qrAvailabilityMessage,
  tokenSourceLabel,
  tokenStatusLabel,
  tokenStatusPillClass,
} from '../../utils/tokenDisplay.js';

const PAGE_SIZE = 10;

const SCOPES = [
  { value: 'upcoming', label: 'Upcoming' },
  { value: 'past', label: 'Past' },
  { value: 'all', label: 'All' },
];

export default function PatientTokensPage() {
  const [scope, setScope] = useState('upcoming');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [selectedId, setSelectedId] = useState(null);
  const [detail, setDetail] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  const [liveQueue, setLiveQueue] = useState(null);
  const [liveError, setLiveError] = useState('');
  const selectedIdRef = useRef(null);
  selectedIdRef.current = selectedId;

  const today = todayIso();

  const loadTokens = useCallback(async (options = {}) => {
    const silent = options?.silent === true;
    if (!silent) {
      setLoading(true);
    }
    setError('');
    try {
      const data = await fetchMyTokens({ scope, page, size: PAGE_SIZE });
      if (data.content.length === 0 && page > 0) {
        setPage(data.totalPages > 0 ? Math.min(page - 1, data.totalPages - 1) : 0);
        return;
      }
      setPageData(data);
    } catch (err) {
      if (!silent) {
        setError(getErrorMessage(err, 'Unable to load your tokens.'));
      }
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  }, [scope, page]);

  useEffect(() => {
    loadTokens();
  }, [loadTokens]);

  const loadDetail = useCallback(async (tokenId, options = {}) => {
    const silent = options?.silent === true;
    if (!silent) {
      setDetailLoading(true);
    }
    setDetailError('');
    try {
      const data = await fetchMyTokenDetail(tokenId);
      if (selectedIdRef.current === tokenId) {
        setDetail(data);
      }
    } catch (err) {
      if (!silent && selectedIdRef.current === tokenId) {
        setDetail(null);
        setDetailError(getErrorMessage(err, 'Unable to load this token.'));
      }
    } finally {
      if (!silent) {
        setDetailLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    if (selectedId == null) {
      setDetail(null);
      setDetailError('');
      return;
    }
    loadDetail(selectedId);
  }, [selectedId, loadDetail]);

  const loadLiveQueue = useCallback(async (tokenId, options = {}) => {
    const silent = options?.silent === true;
    try {
      const data = await fetchMyTokenQueue(tokenId);
      if (selectedIdRef.current === tokenId) {
        setLiveQueue(data);
        setLiveError('');
      }
    } catch (err) {
      if (!silent && selectedIdRef.current === tokenId) {
        setLiveQueue(null);
        setLiveError(getErrorMessage(err, 'Unable to load live queue information.'));
      }
    }
  }, []);

  useEffect(() => {
    if (selectedId == null) {
      setLiveQueue(null);
      setLiveError('');
      return;
    }
    setLiveQueue(null);
    setLiveError('');
    loadLiveQueue(selectedId);
  }, [selectedId, loadLiveQueue]);

  const handleQueueSnapshot = useCallback(() => {
    const tokenId = selectedIdRef.current;
    if (tokenId == null) {
      return;
    }
    loadLiveQueue(tokenId, { silent: true });
    loadDetail(tokenId, { silent: true });
    loadTokens({ silent: true });
  }, [loadLiveQueue, loadDetail, loadTokens]);

  const { status: liveStatus, socketError: liveSocketError } = useQueueLive({
    doctorId: liveQueue?.doctorId ?? null,
    date: liveQueue?.tokenDate ?? null,
    enabled: Boolean(liveQueue) && liveQueue.tokenDate === today,
    onSnapshot: handleQueueSnapshot,
  });

  const handleScopeChange = (nextScope) => {
    if (nextScope === scope) {
      return;
    }
    setScope(nextScope);
    setPage(0);
    setSelectedId(null);
    setDetail(null);
  };

  const selectToken = (tokenId) => {
    if (tokenId === selectedId) {
      return;
    }
    setSelectedId(tokenId);
  };

  const tokens = pageData?.content || [];
  const selectedToken = detail?.token || null;
  const waitingChips = (liveQueue?.snapshot?.queue || []).filter((item) => !item.called);

  const livePanel = liveQueue ? (
    <div className="subcard live-panel" aria-live="polite">
      <div className="live-panel__head">
        <h3 className="card__title card__title--sm">Live queue</h3>
        {liveQueue.tokenDate === today ? (
          <LiveBadge status={liveStatus} />
        ) : (
          <span className="pill pill--info">{formatDateLong(liveQueue.tokenDate)}</span>
        )}
      </div>

      {liveSocketError && <Alert type="error">{liveSocketError}</Alert>}

      <p
        className={`live-panel__position${liveQueue.inLiveQueue ? ' live-panel__position--active' : ''}`}
      >
        {liveQueue.positionLabel}
      </p>

      {liveQueue.inLiveQueue && (
        <div className="live-stats">
          <div className="live-stat">
            <span className="live-stat__value">{liveQueue.tokenNumber}</span>
            <span className="live-stat__label">Your token</span>
          </div>
          <div className="live-stat">
            <span className="live-stat__value">{liveQueue.patientsAhead}</span>
            <span className="live-stat__label">Patients ahead</span>
          </div>
          <div className="live-stat">
            <span className="live-stat__value">{formatWait(liveQueue.estimatedWaitMinutes)}</span>
            <span className="live-stat__label">Estimated wait</span>
          </div>
        </div>
      )}

      <div className="live-panel__row">
        <div className={`live-token${liveQueue.snapshot?.nowServing ? '' : ' live-token--empty'}`}>
          <span className="live-token__label">Now serving</span>
          <span className="live-token__value">
            {liveQueue.snapshot?.nowServing?.tokenNumber || '—'}
          </span>
        </div>
        <div
          className={`live-token live-token--called${liveQueue.snapshot?.called ? '' : ' live-token--empty'}`}
        >
          <span className="live-token__label">Called now</span>
          <span className="live-token__value">
            {liveQueue.snapshot?.called?.tokenNumber || '—'}
          </span>
        </div>
      </div>

      {waitingChips.length > 0 && (
        <div>
          <p className="live-token__label">Waiting next</p>
          <ol className="queue-chips">
            {waitingChips.slice(0, 10).map((item) => (
              <li
                key={`${item.sequenceNumber}-${item.tokenNumber}`}
                className={`queue-chip${item.tokenNumber === liveQueue.tokenNumber ? ' queue-chip--mine' : ''}`}
              >
                {item.tokenNumber}
              </li>
            ))}
          </ol>
        </div>
      )}

      <p className="field__hint">
        {liveQueue.tokenDate === today
          ? `Position updates live as the queue moves. Estimates use the doctor's usual ${liveQueue.averageConsultationMinutes}-minute consultation — no need to refresh.`
          : `This token is for ${formatDateLong(liveQueue.tokenDate)}. Live position tracking runs on that day.`}
      </p>
    </div>
  ) : null;

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Patient</p>
        <h1>My Tokens</h1>
        <p className="page-head__subtitle">
          Every appointment automatically receives a daily token number for its doctor. Open a
          waiting token to show its secure QR code at reception or the self-service kiosk, and
          follow your live position in the queue on the day of your visit.
        </p>
      </header>

      <div className="token-layout">
        <div className="card">
          <div className="card__header card__header--row">
            <div>
              <h2 className="card__title">Digital tokens</h2>
              <p className="card__subtitle">
                {pageData
                  ? `${pageData.totalElements} token${pageData.totalElements === 1 ? '' : 's'} in this view`
                  : 'Loading tokens'}
              </p>
            </div>
            <Link to="/patient/find-care" className="btn btn--primary btn--sm">
              Book new appointment
            </Link>
          </div>

          <div className="segmented" role="group" aria-label="Token scope">
            {SCOPES.map((item) => (
              <button
                key={item.value}
                type="button"
                className={`segmented__btn${scope === item.value ? ' segmented__btn--active' : ''}`}
                onClick={() => handleScopeChange(item.value)}
                aria-pressed={scope === item.value}
              >
                {item.label}
              </button>
            ))}
          </div>

          {loading && (
            <div className="loading-row" role="status">
              <span className="spinner" aria-hidden="true" />
              <span>Loading your tokens…</span>
            </div>
          )}

          {!loading && error && (
            <div className="stack-sm">
              <Alert type="error">{error}</Alert>
              <div>
                <button type="button" className="btn btn--ghost btn--sm" onClick={loadTokens}>
                  Try again
                </button>
              </div>
            </div>
          )}

          {!loading && !error && tokens.length === 0 && (
            <p className="empty-state">
              {scope === 'upcoming'
                ? 'You have no upcoming tokens. A token is issued automatically as soon as you book an appointment.'
                : 'No tokens match this view yet.'}
            </p>
          )}

          {!loading && !error && tokens.length > 0 && (
            <div className="token-list">
              {tokens.map((token) => {
                const active = token.id === selectedId;
                return (
                  <article
                    key={token.id}
                    className={`token-card${active ? ' token-card--active' : ''}`}
                  >
                    <div className="token-card__main">
                      <div className="token-card__number" aria-label={`Token number ${token.tokenNumber}`}>
                        {token.tokenNumber}
                      </div>
                      <div className="token-card__info">
                        <h3 className="token-card__doctor">{token.doctorName}</h3>
                        <p className="muted">
                          {token.doctorSpecialization} · {token.departmentName}
                        </p>
                        <p className="muted">
                          {token.branchName}, {token.hospitalName}
                        </p>
                        <p className="token-card__meta">
                          <strong>{formatDateLong(token.tokenDate)}</strong>
                          {' · '}
                          {token.source === 'WALK_IN'
                            ? 'Walk-in'
                            : `Appointment ${formatTime(token.appointmentStartTime)} – ${formatTime(token.appointmentEndTime)}`}
                        </p>
                        {token.checkedInAt && (
                          <p className="token-card__meta">
                            <strong>Checked in:</strong> {formatDateTime(token.checkedInAt)}
                          </p>
                        )}
                        {token.closeReason && (
                          <p className="token-card__meta">
                            <strong>Closed:</strong> {token.closeReason}
                          </p>
                        )}
                      </div>
                      <div className="token-card__side">
                        <span className={`pill ${tokenStatusPillClass(token.status)}`}>
                          {tokenStatusLabel(token.status).toUpperCase()}
                        </span>
                        <button
                          type="button"
                          className={`btn btn--sm ${active ? 'btn--primary' : 'btn--ghost'}`}
                          onClick={() => selectToken(token.id)}
                          aria-pressed={active}
                        >
                          {token.status === 'WAITING' ? 'Show QR' : 'Details'}
                        </button>
                      </div>
                    </div>
                  </article>
                );
              })}
            </div>
          )}

          {pageData && pageData.totalPages > 1 && (
            <div className="pager">
              <span className="pager__info">
                Page {pageData.number + 1} of {pageData.totalPages} · {pageData.totalElements}{' '}
                token{pageData.totalElements === 1 ? '' : 's'}
              </span>
              <div className="btn-row">
                <button
                  type="button"
                  className="btn btn--ghost btn--sm"
                  disabled={pageData.first || loading}
                  onClick={() => setPage(page - 1)}
                >
                  Previous
                </button>
                <button
                  type="button"
                  className="btn btn--ghost btn--sm"
                  disabled={pageData.last || loading}
                  onClick={() => setPage(page + 1)}
                >
                  Next
                </button>
              </div>
            </div>
          )}
        </div>

        <aside className="card token-detail-card" aria-live="polite">
          <h2 className="card__title">Token pass</h2>

          {selectedId == null && (
            <p className="empty-state">
              Select a token from the list to view its status, QR code and check-in details.
            </p>
          )}

          {selectedId != null && detailLoading && (
            <div className="loading-row" role="status">
              <span className="spinner" aria-hidden="true" />
              <span>Loading token…</span>
            </div>
          )}

          {selectedId != null && !detailLoading && detailError && (
            <div className="stack-sm">
              <Alert type="error">{detailError}</Alert>
              <div>
                <button
                  type="button"
                  className="btn btn--ghost btn--sm"
                  onClick={() => loadDetail(selectedId)}
                >
                  Try again
                </button>
              </div>
            </div>
          )}

          {selectedId != null && !detailLoading && !detailError && selectedToken && (
            <div className="token-pass">
              <div className="token-pass__head">
                <div>
                  <p className="token-pass__label">Token number</p>
                  <p className="token-pass__number">{selectedToken.tokenNumber}</p>
                </div>
                <span className={`pill ${tokenStatusPillClass(selectedToken.status)}`}>
                  {tokenStatusLabel(selectedToken.status).toUpperCase()}
                </span>
              </div>

              {liveError && <Alert type="error">{liveError}</Alert>}

              {liveQueue?.inLiveQueue && livePanel}

              {detail.qrImageDataUrl ? (
                <div className="qr-panel">
                  <img
                    className="qr-image"
                    src={detail.qrImageDataUrl}
                    alt={`QR code for token ${selectedToken.tokenNumber}`}
                  />
                  <p className="field__hint field__hint--center">
                    Show this QR to reception or scan it at the self-service kiosk on{' '}
                    {formatDateLong(selectedToken.tokenDate)}.
                  </p>
                  {selectedToken.tokenDate > today && (
                    <Alert type="info">
                      Check-in is not open yet. The kiosk and reception will accept this QR from{' '}
                      {formatDateLong(selectedToken.tokenDate)}.
                    </Alert>
                  )}
                  <details className="qr-payload-wrap">
                    <summary>Demo: text payload encoded in this QR</summary>
                    <code className="qr-payload">{detail.qrPayload}</code>
                    <p className="field__hint">
                      This signed payload is what a QR scanner reads. For the prototype you can
                      paste it into the reception scanner or the kiosk page instead of using a
                      camera.
                    </p>
                  </details>
                </div>
              ) : (
                <p className="qr-unavailable">{qrAvailabilityMessage(selectedToken.status)}</p>
              )}

              <dl className="detail-list">
                <div><dt>Date</dt><dd>{formatDateLong(selectedToken.tokenDate)}</dd></div>
                <div><dt>Source</dt><dd>{tokenSourceLabel(selectedToken.source)}</dd></div>
                {selectedToken.appointmentId && (
                  <div>
                    <dt>Appointment slot</dt>
                    <dd>
                      {formatTime(selectedToken.appointmentStartTime)} –{' '}
                      {formatTime(selectedToken.appointmentEndTime)}
                    </dd>
                  </div>
                )}
                <div><dt>Doctor</dt><dd>{selectedToken.doctorName}</dd></div>
                <div><dt>Department</dt><dd>{selectedToken.departmentName}</dd></div>
                <div>
                  <dt>Location</dt>
                  <dd>{selectedToken.branchName}, {selectedToken.hospitalName}</dd>
                </div>
                {selectedToken.checkedInAt && (
                  <div>
                    <dt>Checked in at</dt>
                    <dd>{formatDateTime(selectedToken.checkedInAt)}</dd>
                  </div>
                )}
                {selectedToken.closedAt && (
                  <div>
                    <dt>Closed at</dt>
                    <dd>{formatDateTime(selectedToken.closedAt)}</dd>
                  </div>
                )}
                {selectedToken.closeReason && (
                  <div>
                    <dt>Close reason</dt>
                    <dd>{selectedToken.closeReason}</dd>
                  </div>
                )}
              </dl>

              {detail.checkIn && (
                <div className="subcard token-pass__checkin">
                  <h3 className="card__title card__title--sm">Check-in record</h3>
                  <dl className="detail-list">
                    <div>
                      <dt>Method</dt>
                      <dd>{checkInMethodLabel(detail.checkIn.method)}</dd>
                    </div>
                    <div>
                      <dt>Time</dt>
                      <dd>{formatDateTime(detail.checkIn.checkedInAt)}</dd>
                    </div>
                    <div>
                      <dt>Recorded by</dt>
                      <dd>{detail.checkIn.checkedInByName || 'Self-service kiosk'}</dd>
                    </div>
                  </dl>
                </div>
              )}

              {!liveQueue?.inLiveQueue && livePanel}
            </div>
          )}
        </aside>
      </div>
    </section>
  );
}
