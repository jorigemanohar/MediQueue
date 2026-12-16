import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import LiveBadge from '../../components/LiveBadge.jsx';
import ServiceSnapshotBoard from '../../components/ServiceSnapshotBoard.jsx';
import useServiceQueueLive from '../../hooks/useServiceQueueLive.js';
import {
  fetchServiceQueue,
  fetchServiceQueueBoard,
  serviceCallNext,
  serviceCancelToken,
  serviceComplete,
  serviceRecall,
  serviceSkip,
  serviceStart,
} from '../../services/serviceQueueService.js';
import { getErrorMessage } from '../../utils/apiError.js';
import { formatDateLong, formatDateTime, todayIso } from '../../utils/format.js';
import {
  serviceStatusLabel,
  serviceStatusPillClass,
  serviceTypeLabel,
} from '../../utils/serviceQueueDisplay.js';

const CONFIG = {
  LABORATORY: {
    scope: 'lab',
    eyebrow: 'Laboratory staff',
    title: 'Laboratory Service Queue',
    noun: 'laboratory',
  },
  PHARMACY: {
    scope: 'pharmacy',
    eyebrow: 'Pharmacy staff',
    title: 'Pharmacy Service Queue',
    noun: 'pharmacy',
  },
};

const REFRESH_INTERVAL_MS = 15000;

export default function ServiceQueueConsolePage({ serviceType = 'LABORATORY' }) {
  const config = CONFIG[serviceType] || CONFIG.LABORATORY;
  const { scope } = config;
  const today = todayIso();

  const [date, setDate] = useState(today);
  const [board, setBoard] = useState(null);
  const [selectedQueueId, setSelectedQueueId] = useState(null);
  const [loadingBoard, setLoadingBoard] = useState(true);
  const [error, setError] = useState('');

  const [view, setView] = useState(null);
  const [liveSnapshot, setLiveSnapshot] = useState(null);
  const [loadingQueue, setLoadingQueue] = useState(false);
  const [queueError, setQueueError] = useState('');

  const [busy, setBusy] = useState(null);
  const [actionError, setActionError] = useState('');
  const [notice, setNotice] = useState('');
  const [skipOpen, setSkipOpen] = useState(false);
  const [skipReason, setSkipReason] = useState('');
  const [cancelTarget, setCancelTarget] = useState(null);
  const [cancelReason, setCancelReason] = useState('');

  const loadBoard = useCallback(async (options = {}) => {
    const silent = options?.silent === true;
    if (!silent) {
      setLoadingBoard(true);
    }
    setError('');
    try {
      const data = await fetchServiceQueueBoard(scope, date);
      setBoard(data);
      const queues = data.queues || [];
      setSelectedQueueId((current) => {
        if (current != null && queues.some((queue) => queue.queueId === current)) {
          return current;
        }
        return queues.length > 0 ? queues[0].queueId : null;
      });
    } catch (err) {
      if (!silent) {
        setBoard(null);
        setError(getErrorMessage(err, `Unable to load ${config.noun} service queues.`));
      }
    } finally {
      if (!silent) {
        setLoadingBoard(false);
      }
    }
  }, [scope, date, config.noun]);

  const loadQueue = useCallback(async (options = {}) => {
    if (selectedQueueId == null) {
      setView(null);
      setQueueError('');
      return;
    }
    const silent = options?.silent === true;
    if (!silent) {
      setLoadingQueue(true);
    }
    setQueueError('');
    try {
      const data = await fetchServiceQueue(scope, selectedQueueId, date);
      setView(data);
      setLiveSnapshot(data.snapshot);
    } catch (err) {
      if (!silent) {
        setView(null);
        setQueueError(getErrorMessage(err, 'Unable to load this service queue.'));
      }
    } finally {
      if (!silent) {
        setLoadingQueue(false);
      }
    }
  }, [scope, selectedQueueId, date]);

  useEffect(() => {
    setView(null);
    setLiveSnapshot(null);
    setNotice('');
    setActionError('');
    setQueueError('');
    setSkipOpen(false);
    setSkipReason('');
    setCancelTarget(null);
    setCancelReason('');
    loadBoard();
  }, [loadBoard]);

  useEffect(() => {
    loadQueue();
  }, [loadQueue]);

  const handleSnapshot = useCallback((snapshot) => {
    setLiveSnapshot(snapshot);
    loadQueue({ silent: true });
    loadBoard({ silent: true });
  }, [loadQueue, loadBoard]);

  const { status: liveStatus, socketError } = useServiceQueueLive({
    queueId: view?.queueId ?? null,
    date: view?.tokenDate ?? null,
    enabled: Boolean(view?.queueId && view?.tokenDate),
    onSnapshot: handleSnapshot,
  });

  useEffect(() => {
    if (selectedQueueId == null) {
      return undefined;
    }
    const timer = window.setInterval(() => {
      if (busy === null) {
        loadBoard({ silent: true });
        loadQueue({ silent: true });
      }
    }, REFRESH_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [selectedQueueId, busy, loadBoard, loadQueue]);

  const applyView = (data) => {
    setView(data);
    setLiveSnapshot(data.snapshot);
  };

  const selectQueue = (nextId) => {
    if (nextId === selectedQueueId) {
      return;
    }
    setSelectedQueueId(nextId);
    setView(null);
    setLiveSnapshot(null);
    setQueueError('');
    setNotice('');
    setActionError('');
    setSkipOpen(false);
    setSkipReason('');
    setCancelTarget(null);
    setCancelReason('');
  };

  const refreshAll = () => {
    loadBoard();
    if (selectedQueueId != null) {
      loadQueue();
    }
  };

  const runAction = async (key, action, describe) => {
    setBusy(key);
    setActionError('');
    setNotice('');
    try {
      const data = await action();
      applyView(data);
      setNotice(describe(data));
      setSkipOpen(false);
      setSkipReason('');
      setCancelTarget(null);
      setCancelReason('');
      loadBoard({ silent: true });
    } catch (err) {
      setActionError(getErrorMessage(err, 'Unable to update the service queue.'));
      loadQueue({ silent: true });
      loadBoard({ silent: true });
    } finally {
      setBusy(null);
    }
  };

  const handleCallNext = () => runAction(
    'call-next',
    () => serviceCallNext(scope, view.queueId),
    (data) => (data.called
      ? `Called token ${data.called.tokenNumber} (${data.called.patientName}) — ${data.called.serviceName}.`
      : 'Called the next patient.'),
  );

  const handleRecall = () => runAction(
    'recall',
    () => serviceRecall(scope, view.queueId),
    (data) => (data.called
      ? `Recalled token ${data.called.tokenNumber} — call #${data.called.callCount}.`
      : 'Patient recalled.'),
  );

  const handleSkip = () => runAction(
    'skip',
    () => serviceSkip(scope, view.queueId, skipReason.trim() || undefined),
    () => 'Token skipped and closed. The queue is released for the next patient.',
  );

  const handleStart = () => runAction(
    'start',
    () => serviceStart(scope, view.queueId),
    (data) => (data.inService
      ? `Service started for token ${data.inService.tokenNumber} (${data.inService.patientName}).`
      : 'Service started.'),
  );

  const handleComplete = () => runAction(
    'complete',
    () => serviceComplete(scope, view.queueId),
    (data) => {
      const completed = (data.recentlyClosed || [])
        .find((entry) => entry.status === 'COMPLETED');
      return completed
        ? `Service completed for token ${completed.tokenNumber} (${completed.patientName}). The patient has been notified.`
        : 'Service completed. The patient has been notified.';
    },
  );

  const openSkip = () => {
    setNotice('');
    setActionError('');
    setCancelTarget(null);
    setCancelReason('');
    setSkipOpen(true);
  };

  const openCancel = (entry) => {
    setNotice('');
    setActionError('');
    setSkipOpen(false);
    setSkipReason('');
    setCancelTarget({ tokenId: entry.tokenId, tokenNumber: entry.tokenNumber });
    setCancelReason('');
  };

  const handleCancel = () => runAction(
    'cancel',
    () => serviceCancelToken(scope, view.queueId, cancelTarget.tokenId, cancelReason.trim() || undefined),
    (data) => {
      const cancelled = (data.recentlyClosed || [])
        .find((entry) => entry.tokenId === cancelTarget?.tokenId);
      const label = cancelled?.tokenNumber || cancelTarget?.tokenNumber || 'the token';
      return `Cancelled token ${label}. The patient has been notified.`;
    },
  );

  const isToday = view?.tokenDate === today;
  const locked = loadingQueue || busy !== null;
  const queues = board?.queues || [];

  let guidance = '';
  if (view && isToday) {
    if (view.inService) {
      guidance = `Token ${view.inService.tokenNumber} is in service. Complete the service before calling the next patient.`;
    } else if (view.called) {
      guidance = `Token ${view.called.tokenNumber} is called. Start the service, recall the patient, or skip the token if they do not respond.`;
    } else if (view.waitingQueue.length === 0) {
      guidance = 'No patients are waiting. Service tokens appear here as soon as a doctor raises a laboratory or pharmacy order.';
    } else {
      guidance = 'Ready to call the next patient in this service queue.';
    }
  }

  const boardSnapshot = liveSnapshot || view?.snapshot || null;

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">{config.eyebrow}</p>
        <h1>{config.title}</h1>
        <p className="page-head__subtitle">
          Call the next patient, recall or skip a called token, then start and complete the
          {` ${config.noun} `}service. Every action is saved to PostgreSQL and pushed to patients
          and waiting-room displays in real time.
        </p>
      </header>

      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">
              {view
                ? `${view.queueName} · ${formatDateLong(view.tokenDate)}`
                : `${serviceTypeLabel(serviceType)} service queues`}
            </h2>
            <p className="card__subtitle">
              {view
                ? `${view.queueCode} · ${view.branchName} · ${view.hospitalName} · about ${view.averageServiceMinutes} min per patient`
                : `Queues at your hospital branches for ${formatDateLong(date)}`}
            </p>
          </div>
          <div className="queue-toolbar">
            <LiveBadge status={liveStatus} />
            <div className="field field--inline">
              <label htmlFor={`${scope}-queue-date`}>Date</label>
              <input
                id={`${scope}-queue-date`}
                type="date"
                value={date}
                onChange={(event) => setDate(event.target.value || today)}
                disabled={busy !== null}
              />
            </div>
            {queues.length > 0 && (
              <div className="field field--inline">
                <label htmlFor={`${scope}-queue-select`}>Queue</label>
                <select
                  id={`${scope}-queue-select`}
                  value={selectedQueueId ?? ''}
                  onChange={(event) => selectQueue(Number(event.target.value))}
                  disabled={busy !== null || loadingBoard}
                >
                  {queues.map((queue) => (
                    <option key={queue.queueId} value={queue.queueId}>
                      {queue.queueName} — {queue.branchName} ({queue.waiting} waiting)
                    </option>
                  ))}
                </select>
              </div>
            )}
            <button
              type="button"
              className="btn btn--ghost btn--sm"
              onClick={refreshAll}
              disabled={loadingBoard || loadingQueue || busy !== null}
            >
              {loadingBoard || loadingQueue ? 'Refreshing…' : 'Refresh'}
            </button>
          </div>
        </div>

        {liveStatus === 'reconnecting' && (
          <Alert type="info">Live connection lost. Reconnecting automatically…</Alert>
        )}
        <Alert type="error">{socketError}</Alert>

        {loadingBoard && (
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading service queues…</span>
          </div>
        )}

        {!loadingBoard && error && (
          <div className="stack-sm">
            <Alert type="error">{error}</Alert>
            <div>
              <button type="button" className="btn btn--ghost btn--sm" onClick={() => loadBoard()}>
                Try again
              </button>
            </div>
          </div>
        )}

        {!loadingBoard && !error && board && queues.length === 0 && (
          <p className="empty-state">
            No {config.noun} service queues are available right now. A service queue must be
            enabled at a branch before tokens can be issued or called.
          </p>
        )}
      </div>

      {!loadingBoard && !error && selectedQueueId != null && loadingQueue && !view && (
        <div className="card">
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading queue…</span>
          </div>
        </div>
      )}

      {!loadingBoard && !error && selectedQueueId != null && !loadingQueue && queueError && (
        <div className="card stack-sm">
          <Alert type="error">{queueError}</Alert>
          <div>
            <button type="button" className="btn btn--ghost btn--sm" onClick={() => loadQueue()}>
              Try again
            </button>
          </div>
        </div>
      )}

      {!loadingBoard && !error && view && (
        <>
          <Alert type="success">{notice}</Alert>
          <Alert type="error">{actionError}</Alert>

          <div className="queue-layout">
            <div className="card">
              <div className="card__header">
                <h2 className="card__title">Queue controls</h2>
                <p className="card__subtitle">{guidance}</p>
              </div>

              {!isToday && (
                <Alert type="info">
                  You are viewing {formatDateLong(view.tokenDate)}. Queue actions such as calling,
                  skipping, cancelling and completing services are available only for today&rsquo;s
                  queue ({formatDateLong(today)}).
                </Alert>
              )}

              <div className="queue-controls">
                <button
                  type="button"
                  className="btn btn--primary"
                  onClick={handleCallNext}
                  disabled={locked || !view.canCallNext}
                >
                  {busy === 'call-next' ? 'Calling…' : 'Call next patient'}
                </button>
                <button
                  type="button"
                  className="btn btn--ghost"
                  onClick={handleRecall}
                  disabled={locked || !view.canRecall}
                >
                  {busy === 'recall' ? 'Recalling…' : 'Recall called patient'}
                </button>
                <button
                  type="button"
                  className="btn btn--ghost"
                  onClick={openSkip}
                  disabled={locked || !view.canSkip || skipOpen}
                >
                  Skip called patient
                </button>
                <button
                  type="button"
                  className="btn btn--primary"
                  onClick={handleStart}
                  disabled={locked || !view.canStartService}
                >
                  {busy === 'start' ? 'Starting…' : 'Start service'}
                </button>
                <button
                  type="button"
                  className="btn btn--primary"
                  onClick={handleComplete}
                  disabled={locked || !view.canCompleteService}
                >
                  {busy === 'complete' ? 'Completing…' : 'Complete service'}
                </button>
              </div>

              {skipOpen && view.canSkip && (
                <div className="skip-form">
                  <div className="field">
                    <label htmlFor={`${scope}-skip-reason`}>Reason for skipping (optional)</label>
                    <input
                      id={`${scope}-skip-reason`}
                      type="text"
                      value={skipReason}
                      maxLength={200}
                      onChange={(event) => setSkipReason(event.target.value)}
                      placeholder="Patient did not respond when called"
                      disabled={busy !== null}
                    />
                    <p className="field__hint">
                      Leave blank to use the default reason &ldquo;Patient did not respond when
                      called&rdquo;. The token is closed as skipped and the queue is released.
                    </p>
                  </div>
                  <div className="btn-row">
                    <button
                      type="button"
                      className="btn btn--danger btn--sm"
                      onClick={handleSkip}
                      disabled={busy !== null}
                    >
                      {busy === 'skip'
                        ? 'Skipping…'
                        : `Skip ${view.called?.tokenNumber || 'called token'}`}
                    </button>
                    <button
                      type="button"
                      className="btn btn--ghost btn--sm"
                      onClick={() => {
                        setSkipOpen(false);
                        setSkipReason('');
                      }}
                      disabled={busy !== null}
                    >
                      Cancel
                    </button>
                  </div>
                </div>
              )}

              {cancelTarget && (
                <div className="skip-form">
                  <div className="field">
                    <label htmlFor={`${scope}-cancel-reason`}>
                      Reason for cancelling {cancelTarget.tokenNumber} (optional)
                    </label>
                    <input
                      id={`${scope}-cancel-reason`}
                      type="text"
                      value={cancelReason}
                      maxLength={200}
                      onChange={(event) => setCancelReason(event.target.value)}
                      placeholder="Cancelled at the counter"
                      disabled={busy !== null}
                    />
                    <p className="field__hint">
                      Leave blank to use the default reason &ldquo;Cancelled at the
                      counter&rdquo;. The patient is notified that the token was cancelled.
                    </p>
                  </div>
                  <div className="btn-row">
                    <button
                      type="button"
                      className="btn btn--danger btn--sm"
                      onClick={handleCancel}
                      disabled={busy !== null}
                    >
                      {busy === 'cancel' ? 'Cancelling…' : `Cancel ${cancelTarget.tokenNumber}`}
                    </button>
                    <button
                      type="button"
                      className="btn btn--ghost btn--sm"
                      onClick={() => {
                        setCancelTarget(null);
                        setCancelReason('');
                      }}
                      disabled={busy !== null}
                    >
                      Keep token
                    </button>
                  </div>
                </div>
              )}

              <p className="field__hint">
                Completing a service closes the token and sends an in-app notification to the
                patient.
              </p>
            </div>

            <div className="card">
              <div className="card__header card__header--row">
                <div>
                  <h2 className="card__title">Live board</h2>
                  <p className="card__subtitle">
                    Privacy-safe view shared with patients and waiting-room displays. Updates
                    automatically as the service queue changes.
                  </p>
                </div>
              </div>
              <ServiceSnapshotBoard snapshot={boardSnapshot} maxWaiting={10} />
            </div>
          </div>

          <div className="current-grid">
            <div className={`subcard current-card${view.inService ? ' current-card--serving' : ''}`}>
              <p className="current-card__label">In service at the counter</p>
              {view.inService ? (
                <>
                  <p className="current-card__token">{view.inService.tokenNumber}</p>
                  <p className="current-card__name">{view.inService.patientName}</p>
                  <p className="muted cell-sub">
                    {view.inService.serviceName}
                    {view.inService.patientPhone ? ` · ${view.inService.patientPhone}` : ''}
                    {view.inService.serviceStartedAt
                      ? ` · Started ${formatDateTime(view.inService.serviceStartedAt)}`
                      : ''}
                  </p>
                </>
              ) : (
                <p className="current-card__empty">No service in progress.</p>
              )}
            </div>

            <div className={`subcard current-card${view.called ? ' current-card--called' : ''}`}>
              <p className="current-card__label">Called — proceed to the counter</p>
              {view.called ? (
                <>
                  <p className="current-card__token">{view.called.tokenNumber}</p>
                  <p className="current-card__name">{view.called.patientName}</p>
                  <p className="muted cell-sub">
                    {view.called.serviceName}
                    {view.called.patientPhone ? ` · ${view.called.patientPhone}` : ''} · Called{' '}
                    {formatDateTime(view.called.calledAt)}
                    {view.called.callCount > 1 ? ` · Call #${view.called.callCount}` : ''}
                  </p>
                  {isToday && (
                    <div className="btn-row">
                      <button
                        type="button"
                        className="btn btn--ghost btn--sm"
                        onClick={() => openCancel(view.called)}
                        disabled={locked || cancelTarget?.tokenId === view.called.tokenId}
                      >
                        {cancelTarget?.tokenId === view.called.tokenId ? 'Cancelling below…' : 'Cancel token'}
                      </button>
                    </div>
                  )}
                </>
              ) : (
                <p className="current-card__empty">Nobody is currently called.</p>
              )}
            </div>
          </div>

          <div className="card">
            <div className="card__header card__header--row">
              <div>
                <h2 className="card__title">Waiting queue</h2>
                <p className="card__subtitle">
                  {view.waitingQueue.length} patient{view.waitingQueue.length === 1 ? '' : 's'}{' '}
                  waiting in token order
                </p>
              </div>
            </div>

            {view.waitingQueue.length === 0 ? (
              <p className="empty-state">
                No patients are waiting in this service queue for this date. New tokens appear here
                as soon as a doctor raises a service order.
              </p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th scope="col">#</th>
                      <th scope="col">Token</th>
                      <th scope="col">Patient</th>
                      <th scope="col">Service</th>
                      <th scope="col">Contact</th>
                      <th scope="col">Requested</th>
                      <th scope="col">Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {view.waitingQueue.map((entry, index) => (
                      <tr key={entry.tokenId}>
                        <td className="cell-nowrap">{index + 1}</td>
                        <td className="cell-nowrap">
                          <span className="token-number-badge">{entry.tokenNumber}</span>
                        </td>
                        <td>
                          <span className="cell-strong">{entry.patientName}</span>
                          {entry.doctorName && (
                            <div className="muted cell-sub">Ordered by {entry.doctorName}</div>
                          )}
                        </td>
                        <td>
                          <span>{entry.serviceName}</span>
                          {entry.notes && <div className="muted cell-sub">{entry.notes}</div>}
                        </td>
                        <td>{entry.patientPhone || <span className="muted">No phone on file</span>}</td>
                        <td className="cell-nowrap">{formatDateTime(entry.createdAt)}</td>
                        <td className="cell-nowrap">
                          {isToday ? (
                            <button
                              type="button"
                              className="btn btn--ghost btn--sm"
                              onClick={() => openCancel(entry)}
                              disabled={locked || cancelTarget?.tokenId === entry.tokenId}
                            >
                              {cancelTarget?.tokenId === entry.tokenId ? 'Cancelling…' : 'Cancel'}
                            </button>
                          ) : (
                            <span className="muted">—</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="card">
            <div className="card__header">
              <h2 className="card__title">Recently closed</h2>
              <p className="card__subtitle">
                Completed, skipped and cancelled service tokens for this date
              </p>
            </div>
            {view.recentlyClosed.length === 0 ? (
              <p className="empty-state">No service tokens have been closed for this date yet.</p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th scope="col">Token</th>
                      <th scope="col">Patient</th>
                      <th scope="col">Service</th>
                      <th scope="col">Outcome</th>
                      <th scope="col">Closed</th>
                    </tr>
                  </thead>
                  <tbody>
                    {view.recentlyClosed.map((entry) => (
                      <tr key={entry.tokenId}>
                        <td className="cell-nowrap">
                          <span className="token-number-badge">{entry.tokenNumber}</span>
                        </td>
                        <td>
                          <span className="cell-strong">{entry.patientName}</span>
                          <div className="muted cell-sub">
                            {entry.doctorName ? `Ordered by ${entry.doctorName}` : entry.serviceName}
                          </div>
                        </td>
                        <td>{entry.serviceName}</td>
                        <td>
                          <span className={`pill ${serviceStatusPillClass(entry.status)}`}>
                            {serviceStatusLabel(entry.status).toUpperCase()}
                          </span>
                          {entry.closeReason && (
                            <div className="muted cell-sub">{entry.closeReason}</div>
                          )}
                        </td>
                        <td className="cell-nowrap">{formatDateTime(entry.closedAt)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </section>
  );
}
