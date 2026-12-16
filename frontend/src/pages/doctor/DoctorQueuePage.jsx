import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import LiveBadge from '../../components/LiveBadge.jsx';
import QueueSnapshotBoard from '../../components/QueueSnapshotBoard.jsx';
import useQueueLive from '../../hooks/useQueueLive.js';
import {
  doctorCallNext,
  doctorCompleteConsultation,
  doctorRecall,
  doctorSkip,
  doctorStartConsultation,
  fetchDoctorQueue,
} from '../../services/queueService.js';
import { getErrorMessage } from '../../utils/apiError.js';
import { formatDateLong, formatDateTime, formatTime, todayIso } from '../../utils/format.js';
import { queueEventLabel, queueEventPillClass } from '../../utils/queueDisplay.js';
import { ROLE_LABELS } from '../../utils/roleHome.js';
import {
  tokenSourceLabel,
  tokenStatusLabel,
  tokenStatusPillClass,
} from '../../utils/tokenDisplay.js';

export default function DoctorQueuePage() {
  const today = todayIso();
  const [date, setDate] = useState(today);
  const [view, setView] = useState(null);
  const [liveSnapshot, setLiveSnapshot] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [busy, setBusy] = useState(null);
  const [actionError, setActionError] = useState('');
  const [notice, setNotice] = useState('');
  const [skipOpen, setSkipOpen] = useState(false);
  const [skipReason, setSkipReason] = useState('');

  const loadQueue = useCallback(async (options = {}) => {
    const silent = options?.silent === true;
    if (!silent) {
      setLoading(true);
    }
    setError('');
    try {
      const data = await fetchDoctorQueue(date);
      setView(data);
      setLiveSnapshot(data.snapshot);
    } catch (err) {
      if (!silent) {
        setError(getErrorMessage(err, 'Unable to load your queue.'));
      }
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  }, [date]);

  useEffect(() => {
    setView(null);
    setLiveSnapshot(null);
    setNotice('');
    setActionError('');
    setSkipOpen(false);
    setSkipReason('');
    loadQueue();
  }, [loadQueue]);

  const handleSnapshot = useCallback((snapshot) => {
    setLiveSnapshot(snapshot);
    loadQueue({ silent: true });
  }, [loadQueue]);

  const { status: liveStatus, socketError } = useQueueLive({
    doctorId: view?.doctorId ?? null,
    date: view?.tokenDate ?? null,
    enabled: Boolean(view?.doctorId && view?.tokenDate),
    onSnapshot: handleSnapshot,
  });

  const applyView = (data) => {
    setView(data);
    setLiveSnapshot(data.snapshot);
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
    } catch (err) {
      setActionError(getErrorMessage(err, 'Unable to update the queue.'));
      loadQueue({ silent: true });
    } finally {
      setBusy(null);
    }
  };

  const handleCallNext = () => runAction('call-next', doctorCallNext, (data) => (
    data.called
      ? `Called token ${data.called.tokenNumber} (${data.called.patientName}).`
      : 'Called the next patient.'
  ));

  const handleRecall = () => runAction('recall', doctorRecall, (data) => (
    data.called
      ? `Recalled token ${data.called.tokenNumber} — call #${data.called.callCount}.`
      : 'Patient recalled.'
  ));

  const handleSkip = () => runAction(
    'skip',
    () => doctorSkip(skipReason.trim() || undefined),
    () => 'Patient skipped. The queue is released for the next patient.',
  );

  const handleStart = () => runAction('start', doctorStartConsultation, (data) => (
    data.nowServing
      ? `Consultation started for token ${data.nowServing.tokenNumber} (${data.nowServing.patientName}).`
      : 'Consultation started.'
  ));

  const handleComplete = () => runAction('complete', doctorCompleteConsultation, (data) => {
    const completed = (data.recentlyClosed || []).find((entry) => entry.status === 'COMPLETED');
    return completed
      ? `Consultation completed for token ${completed.tokenNumber} (${completed.patientName}).`
      : 'Consultation completed.';
  });

  const isToday = view?.tokenDate === today;
  const locked = loading || busy !== null;

  let guidance = '';
  if (view && isToday) {
    if (view.nowServing) {
      guidance = `Token ${view.nowServing.tokenNumber} is in consultation. Complete the consultation before calling the next patient.`;
    } else if (view.called) {
      guidance = `Token ${view.called.tokenNumber} is called. Start the consultation, recall them, or skip if they do not respond.`;
    } else if (view.waitingQueue.length === 0) {
      guidance = 'No checked-in patients are waiting. Patients appear here after they check in at reception or the self-service kiosk.';
    } else {
      guidance = 'Ready to call the next checked-in patient.';
    }
  }

  const boardSnapshot = liveSnapshot || view?.snapshot || null;

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Doctor</p>
        <h1>Live Queue</h1>
        <p className="page-head__subtitle">
          Call the next patient, recall or skip a called token, then start and complete the
          consultation. Every change is saved to PostgreSQL and pushed to patients and waiting-room
          displays in real time.
        </p>
      </header>

      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">
              {view ? `${view.doctorName} · ${formatDateLong(view.tokenDate)}` : 'Queue'}
            </h2>
            <p className="card__subtitle">
              {view
                ? `${view.specialization} · ${view.departmentName}, ${view.branchName} · ${view.hospitalName} · about ${view.consultationDurationMinutes} min per consultation`
                : 'Loading your queue'}
            </p>
          </div>
          <div className="queue-toolbar">
            <LiveBadge status={liveStatus} />
            <div className="field field--inline">
              <label htmlFor="doctor-queue-date">Date</label>
              <input
                id="doctor-queue-date"
                type="date"
                value={date}
                onChange={(event) => setDate(event.target.value || today)}
                disabled={busy !== null}
              />
            </div>
            <button
              type="button"
              className="btn btn--ghost btn--sm"
              onClick={() => loadQueue()}
              disabled={loading || busy !== null}
            >
              {loading ? 'Refreshing…' : 'Refresh'}
            </button>
          </div>
        </div>

        {liveStatus === 'reconnecting' && (
          <Alert type="info">Live connection lost. Reconnecting automatically…</Alert>
        )}
        <Alert type="error">{socketError}</Alert>

        {loading && (
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading your queue…</span>
          </div>
        )}

        {!loading && error && (
          <div className="stack-sm">
            <Alert type="error">{error}</Alert>
            <div>
              <button type="button" className="btn btn--ghost btn--sm" onClick={() => loadQueue()}>
                Try again
              </button>
            </div>
          </div>
        )}
      </div>

      {!loading && !error && view && (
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
                  skipping and completing consultations are available only for today&rsquo;s queue
                  ({formatDateLong(today)}).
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
                  onClick={() => {
                    setNotice('');
                    setActionError('');
                    setSkipOpen(true);
                  }}
                  disabled={locked || !view.canSkip || skipOpen}
                >
                  Skip called patient
                </button>
                <button
                  type="button"
                  className="btn btn--primary"
                  onClick={handleStart}
                  disabled={locked || !view.canStartConsultation}
                >
                  {busy === 'start' ? 'Starting…' : 'Start consultation'}
                </button>
                <button
                  type="button"
                  className="btn btn--primary"
                  onClick={handleComplete}
                  disabled={locked || !view.canCompleteConsultation}
                >
                  {busy === 'complete' ? 'Completing…' : 'Complete consultation'}
                </button>
              </div>

              {skipOpen && view.canSkip && (
                <div className="skip-form">
                  <div className="field">
                    <label htmlFor="skip-reason">Reason for skipping (optional)</label>
                    <input
                      id="skip-reason"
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

              {view.recentlyClosed.some((entry) => entry.status === 'COMPLETED') && (
                <p className="field__hint">
                  Completed consultations close the linked appointment automatically when the token
                  came from an appointment.
                </p>
              )}
            </div>

            <div className="card">
              <div className="card__header card__header--row">
                <div>
                  <h2 className="card__title">Live board</h2>
                  <p className="card__subtitle">
                    Privacy-safe view shared with patients and waiting-room displays. Updates
                    automatically as the queue changes.
                  </p>
                </div>
              </div>
              <QueueSnapshotBoard snapshot={boardSnapshot} maxWaiting={10} />
            </div>
          </div>

          <div className="current-grid">
            <div className={`subcard current-card${view.nowServing ? ' current-card--serving' : ''}`}>
              <p className="current-card__label">Now serving</p>
              {view.nowServing ? (
                <>
                  <p className="current-card__token">{view.nowServing.tokenNumber}</p>
                  <p className="current-card__name">{view.nowServing.patientName}</p>
                  <p className="muted cell-sub">
                    {tokenSourceLabel(view.nowServing.source)}
                    {view.nowServing.patientPhone ? ` · ${view.nowServing.patientPhone}` : ''}
                    {view.nowServing.consultationStartedAt
                      ? ` · Started ${formatDateTime(view.nowServing.consultationStartedAt)}`
                      : ''}
                  </p>
                </>
              ) : (
                <p className="current-card__empty">No consultation in progress.</p>
              )}
            </div>

            <div className={`subcard current-card${view.called ? ' current-card--called' : ''}`}>
              <p className="current-card__label">Called — proceed to the room</p>
              {view.called ? (
                <>
                  <p className="current-card__token">{view.called.tokenNumber}</p>
                  <p className="current-card__name">{view.called.patientName}</p>
                  <p className="muted cell-sub">
                    {view.called.patientPhone || 'No phone on file'} · Called{' '}
                    {formatDateTime(view.called.calledAt)}
                    {view.called.callCount > 1 ? ` · Call #${view.called.callCount}` : ''}
                  </p>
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
                  {view.waitingQueue.length} checked-in patient
                  {view.waitingQueue.length === 1 ? '' : 's'} waiting in token order
                </p>
              </div>
            </div>

            {view.waitingQueue.length === 0 ? (
              <p className="empty-state">
                No checked-in patients are waiting for this date. Checked-in patients appear here
                in token order.
              </p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th scope="col">#</th>
                      <th scope="col">Token</th>
                      <th scope="col">Patient</th>
                      <th scope="col">Contact</th>
                      <th scope="col">Source</th>
                      <th scope="col">Checked in</th>
                      <th scope="col">Appointment</th>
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
                          <div className="muted cell-sub">
                            {entry.called
                              ? `Called · call #${entry.callCount}`
                              : tokenStatusLabel(entry.status)}
                          </div>
                        </td>
                        <td>{entry.patientPhone || <span className="muted">No phone on file</span>}</td>
                        <td>{tokenSourceLabel(entry.source)}</td>
                        <td className="cell-nowrap">{formatDateTime(entry.checkedInAt)}</td>
                        <td className="cell-nowrap">
                          {entry.appointmentId
                            ? `${formatTime(entry.appointmentStartTime)} – ${formatTime(entry.appointmentEndTime || entry.appointmentStartTime)}`
                            : 'Walk-in'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="card">
            <div className="card__header card__header--row">
              <div>
                <h2 className="card__title">Not checked in yet</h2>
                <p className="card__subtitle">
                  {view.notCheckedIn.length} token{view.notCheckedIn.length === 1 ? '' : 's'} for
                  this date have not checked in. They do not appear on the live board until they
                  check in.
                </p>
              </div>
            </div>

            {view.notCheckedIn.length === 0 ? (
              <p className="empty-state">Every token for this date has checked in or been closed.</p>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th scope="col">Token</th>
                      <th scope="col">Patient</th>
                      <th scope="col">Contact</th>
                      <th scope="col">Source</th>
                      <th scope="col">Appointment</th>
                    </tr>
                  </thead>
                  <tbody>
                    {view.notCheckedIn.map((entry) => (
                      <tr key={entry.tokenId}>
                        <td className="cell-nowrap">
                          <span className="token-number-badge">{entry.tokenNumber}</span>
                        </td>
                        <td className="cell-strong">{entry.patientName}</td>
                        <td>{entry.patientPhone || <span className="muted">No phone on file</span>}</td>
                        <td>{tokenSourceLabel(entry.source)}</td>
                        <td className="cell-nowrap">
                          {entry.appointmentId
                            ? `${formatTime(entry.appointmentStartTime)} – ${formatTime(entry.appointmentEndTime || entry.appointmentStartTime)}`
                            : 'Walk-in'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="queue-layout">
            <div className="card">
              <div className="card__header">
                <h2 className="card__title">Recently closed</h2>
                <p className="card__subtitle">Completed, skipped, cancelled and no-show tokens</p>
              </div>
              {view.recentlyClosed.length === 0 ? (
                <p className="empty-state">No tokens have been closed for this date yet.</p>
              ) : (
                <div className="table-wrap">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th scope="col">Token</th>
                        <th scope="col">Patient</th>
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
                            <div className="muted cell-sub">{tokenSourceLabel(entry.source)}</div>
                          </td>
                          <td>
                            <span className={`pill ${tokenStatusPillClass(entry.status)}`}>
                              {tokenStatusLabel(entry.status).toUpperCase()}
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

            <div className="card">
              <div className="card__header">
                <h2 className="card__title">Recent activity</h2>
                <p className="card__subtitle">
                  Last 20 queue events for this doctor and date
                </p>
              </div>
              {view.recentEvents.length === 0 ? (
                <p className="empty-state">No queue events recorded for this date yet.</p>
              ) : (
                <ul className="feed-list">
                  {view.recentEvents.map((event) => (
                    <li key={event.id} className="feed-item">
                      <span className={`pill ${queueEventPillClass(event.eventType)}`}>
                        {queueEventLabel(event.eventType)}
                      </span>
                      <div className="feed-item__body">
                        <span className="cell-strong">{event.tokenNumber}</span>
                        <span className="muted cell-sub">
                          {event.actorName
                            ? `${event.actorName} (${ROLE_LABELS[event.actorRole] || event.actorRole})`
                            : 'System'}
                          {' · '}
                          {formatDateTime(event.createdAt)}
                          {event.note ? ` · ${event.note}` : ''}
                        </span>
                      </div>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        </>
      )}
    </section>
  );
}
