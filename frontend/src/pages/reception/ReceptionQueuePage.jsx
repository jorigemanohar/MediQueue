import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import LiveBadge from '../../components/LiveBadge.jsx';
import QueueSnapshotBoard from '../../components/QueueSnapshotBoard.jsx';
import useQueueLive from '../../hooks/useQueueLive.js';
import {
  fetchReceptionQueueBoard,
  receptionCallNext,
  receptionRecall,
  receptionSkip,
} from '../../services/queueService.js';
import { getErrorMessage } from '../../utils/apiError.js';
import { formatDateLong, formatDateTime, todayIso } from '../../utils/format.js';
import { tokenSourceLabel } from '../../utils/tokenDisplay.js';

export default function ReceptionQueuePage() {
  const today = todayIso();
  const [date, setDate] = useState(today);
  const [board, setBoard] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selectedDoctorId, setSelectedDoctorId] = useState(null);
  const [liveSnapshot, setLiveSnapshot] = useState(null);

  const [busy, setBusy] = useState(null);
  const [actionError, setActionError] = useState('');
  const [notice, setNotice] = useState('');
  const [skipOpen, setSkipOpen] = useState(false);
  const [skipReason, setSkipReason] = useState('');

  const loadBoard = useCallback(async (options = {}) => {
    const silent = options?.silent === true;
    if (!silent) {
      setLoading(true);
    }
    setError('');
    try {
      const data = await fetchReceptionQueueBoard({ date });
      setBoard(data);
    } catch (err) {
      if (!silent) {
        setError(getErrorMessage(err, 'Unable to load the live queue board.'));
      }
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  }, [date]);

  useEffect(() => {
    setBoard(null);
    setLiveSnapshot(null);
    setNotice('');
    setActionError('');
    setSkipOpen(false);
    setSkipReason('');
    loadBoard();
  }, [loadBoard]);

  const doctors = board?.doctors || [];
  const selectedView = doctors.find((doctor) => doctor.doctorId === selectedDoctorId)
    || doctors[0]
    || null;

  const selectDoctor = (doctorId) => {
    if (doctorId === selectedView?.doctorId) {
      return;
    }
    setSelectedDoctorId(doctorId);
    setLiveSnapshot(null);
    setNotice('');
    setActionError('');
    setSkipOpen(false);
    setSkipReason('');
  };

  const handleSnapshot = useCallback((snapshot) => {
    setLiveSnapshot({ doctorId: snapshot.doctorId, snapshot });
    loadBoard({ silent: true });
  }, [loadBoard]);

  const { status: liveStatus, socketError } = useQueueLive({
    doctorId: selectedView?.doctorId ?? null,
    date: board?.tokenDate ?? null,
    enabled: Boolean(selectedView && board?.tokenDate),
    onSnapshot: handleSnapshot,
  });

  const runAction = async (key, action, describe) => {
    if (!selectedView) {
      return;
    }
    const doctor = selectedView;
    setBusy(key);
    setActionError('');
    setNotice('');
    try {
      const result = await action(doctor.doctorId);
      setLiveSnapshot({ doctorId: result.doctorId, snapshot: result.snapshot });
      setNotice(describe(result, doctor));
      setSkipOpen(false);
      setSkipReason('');
      await loadBoard({ silent: true });
    } catch (err) {
      setActionError(getErrorMessage(err, 'Unable to update the queue.'));
      loadBoard({ silent: true });
    } finally {
      setBusy(null);
    }
  };

  const handleCallNext = () => runAction('call-next', receptionCallNext, (result, doctor) => (
    result.called
      ? `Called token ${result.called.tokenNumber} for ${doctor.doctorName}.`
      : `Called the next patient for ${doctor.doctorName}.`
  ));

  const handleRecall = () => runAction('recall', receptionRecall, (result, doctor) => (
    result.called
      ? `Recalled token ${result.called.tokenNumber} for ${doctor.doctorName} — call #${result.called.callCount}.`
      : `Recalled the called patient for ${doctor.doctorName}.`
  ));

  const handleSkip = () => runAction(
    'skip',
    (doctorId) => receptionSkip(doctorId, skipReason.trim() || undefined),
    (result, doctor) => `Skipped the called patient for ${doctor.doctorName}. The queue is released.`,
  );

  const locked = loading || busy !== null;
  const boardSnapshot = selectedView
    ? (liveSnapshot?.doctorId === selectedView.doctorId ? liveSnapshot.snapshot : selectedView.snapshot)
    : null;

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Reception</p>
        <h1>Live Queues</h1>
        <p className="page-head__subtitle">
          Watch every doctor&rsquo;s queue for the day and help at the counter: call the next
          patient, recall a called token, or skip a patient who does not respond. Changes reach
          patients, doctors and waiting-room displays immediately.
        </p>
      </header>

      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">Queue board</h2>
            <p className="card__subtitle">
              {board
                ? `${doctors.length} doctor${doctors.length === 1 ? '' : 's'} on ${formatDateLong(board.tokenDate)}`
                : 'Loading queue board'}
            </p>
          </div>
          <div className="queue-toolbar">
            <div className="field field--inline">
              <label htmlFor="reception-queue-date">Date</label>
              <input
                id="reception-queue-date"
                type="date"
                value={date}
                onChange={(event) => setDate(event.target.value || today)}
                disabled={busy !== null}
              />
            </div>
            <button
              type="button"
              className="btn btn--ghost btn--sm"
              onClick={() => loadBoard()}
              disabled={loading || busy !== null}
            >
              {loading ? 'Refreshing…' : 'Refresh'}
            </button>
          </div>
        </div>

        {loading && (
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading live queues…</span>
          </div>
        )}

        {!loading && error && (
          <div className="stack-sm">
            <Alert type="error">{error}</Alert>
            <div>
              <button type="button" className="btn btn--ghost btn--sm" onClick={() => loadBoard()}>
                Try again
              </button>
            </div>
          </div>
        )}

        {!loading && !error && board && doctors.length === 0 && (
          <p className="empty-state">
            No doctors are available for live queue management right now.
          </p>
        )}

        {!loading && !error && doctors.length > 0 && (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Doctor</th>
                  <th scope="col">Now serving</th>
                  <th scope="col">Called</th>
                  <th scope="col">Waiting</th>
                  <th scope="col">Not checked in</th>
                  <th scope="col">Completed</th>
                  <th scope="col"><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                {doctors.map((doctor) => {
                  const active = selectedView?.doctorId === doctor.doctorId;
                  return (
                    <tr key={doctor.doctorId} className={active ? 'row--selected' : undefined}>
                      <td>
                        <span className="cell-strong">{doctor.doctorName}</span>
                        <div className="muted cell-sub">
                          {doctor.specialization} · {doctor.departmentName}
                        </div>
                        <div className="muted cell-sub">
                          {doctor.branchName} · {doctor.hospitalName}
                        </div>
                      </td>
                      <td className="cell-nowrap">
                        {doctor.nowServing ? (
                          <span className="token-number-badge">{doctor.nowServing.tokenNumber}</span>
                        ) : (
                          <span className="muted">—</span>
                        )}
                      </td>
                      <td className="cell-nowrap">
                        {doctor.called ? (
                          <span className="token-number-badge">{doctor.called.tokenNumber}</span>
                        ) : (
                          <span className="muted">—</span>
                        )}
                      </td>
                      <td className="cell-nowrap">{doctor.waitingQueue.length}</td>
                      <td className="cell-nowrap">{doctor.notCheckedIn.length}</td>
                      <td className="cell-nowrap">{doctor.snapshot.counts.completed}</td>
                      <td className="table-actions">
                        <button
                          type="button"
                          className={`btn btn--sm ${active ? 'btn--primary' : 'btn--ghost'}`}
                          onClick={() => selectDoctor(doctor.doctorId)}
                          aria-pressed={active}
                        >
                          {active ? 'Managing' : 'Open queue'}
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {!loading && !error && selectedView && (
        <div className="card">
          <div className="card__header card__header--row">
            <div>
              <h2 className="card__title">
                {selectedView.doctorName} · {formatDateLong(selectedView.tokenDate)}
              </h2>
              <p className="card__subtitle">
                {selectedView.specialization} · {selectedView.departmentName},{' '}
                {selectedView.branchName} · {selectedView.hospitalName}
              </p>
            </div>
            <div className="queue-toolbar">
              <LiveBadge status={liveStatus} />
            </div>
          </div>

          {liveStatus === 'reconnecting' && (
            <Alert type="info">Live connection lost. Reconnecting automatically…</Alert>
          )}
          <Alert type="error">{socketError}</Alert>
          <Alert type="success">{notice}</Alert>
          <Alert type="error">{actionError}</Alert>

          <div className="subcard">
            <h3 className="card__title card__title--sm">Counter actions</h3>
            {selectedView.tokenDate !== today && (
              <Alert type="info">
                You are viewing {formatDateLong(selectedView.tokenDate)}. Queue actions are
                available only for today&rsquo;s queue ({formatDateLong(today)}).
              </Alert>
            )}
            <div className="queue-controls">
              <button
                type="button"
                className="btn btn--primary"
                onClick={handleCallNext}
                disabled={locked || !selectedView.canCallNext}
              >
                {busy === 'call-next' ? 'Calling…' : 'Call next patient'}
              </button>
              <button
                type="button"
                className="btn btn--ghost"
                onClick={handleRecall}
                disabled={locked || !selectedView.canRecall}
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
                disabled={locked || !selectedView.canSkip || skipOpen}
              >
                Skip called patient
              </button>
            </div>

            {selectedView.tokenDate === today && selectedView.nowServing && !selectedView.called && (
              <p className="field__hint">
                {selectedView.doctorName} is in consultation with token{' '}
                {selectedView.nowServing.tokenNumber}. The next patient can be called after the
                doctor completes the consultation.
              </p>
            )}
            {selectedView.tokenDate === today
              && !selectedView.nowServing
              && !selectedView.called
              && selectedView.waitingQueue.length === 0 && (
                <p className="field__hint">
                  No checked-in patients are waiting for {selectedView.doctorName}. Check patients
                  in from Check-in &amp; Tokens to add them to the live queue.
                </p>
              )}

            {skipOpen && selectedView.canSkip && (
              <div className="skip-form">
                <div className="field">
                  <label htmlFor="reception-skip-reason">Reason for skipping (optional)</label>
                  <input
                    id="reception-skip-reason"
                    type="text"
                    value={skipReason}
                    maxLength={200}
                    onChange={(event) => setSkipReason(event.target.value)}
                    placeholder="Patient did not respond when called"
                    disabled={busy !== null}
                  />
                  <p className="field__hint">
                    Leave blank to use the default reason. The token is closed as skipped and the
                    queue is released for the next patient.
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
                      : `Skip ${selectedView.called?.tokenNumber || 'called token'}`}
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
          </div>

          <div className="current-grid">
            <div className={`subcard current-card${selectedView.nowServing ? ' current-card--serving' : ''}`}>
              <p className="current-card__label">Now serving</p>
              {selectedView.nowServing ? (
                <>
                  <p className="current-card__token">{selectedView.nowServing.tokenNumber}</p>
                  <p className="current-card__name">{selectedView.nowServing.patientName}</p>
                  <p className="muted cell-sub">
                    {tokenSourceLabel(selectedView.nowServing.source)}
                    {selectedView.nowServing.patientPhone
                      ? ` · ${selectedView.nowServing.patientPhone}`
                      : ''}
                    {selectedView.nowServing.consultationStartedAt
                      ? ` · Started ${formatDateTime(selectedView.nowServing.consultationStartedAt)}`
                      : ''}
                  </p>
                </>
              ) : (
                <p className="current-card__empty">No consultation in progress.</p>
              )}
            </div>

            <div className={`subcard current-card${selectedView.called ? ' current-card--called' : ''}`}>
              <p className="current-card__label">Called — proceed to the room</p>
              {selectedView.called ? (
                <>
                  <p className="current-card__token">{selectedView.called.tokenNumber}</p>
                  <p className="current-card__name">{selectedView.called.patientName}</p>
                  <p className="muted cell-sub">
                    {selectedView.called.patientPhone || 'No phone on file'} · Called{' '}
                    {formatDateTime(selectedView.called.calledAt)}
                    {selectedView.called.callCount > 1
                      ? ` · Call #${selectedView.called.callCount}`
                      : ''}
                  </p>
                </>
              ) : (
                <p className="current-card__empty">Nobody is currently called.</p>
              )}
            </div>
          </div>

          <div className="subcard">
            <h3 className="card__title card__title--sm">Live board</h3>
            <QueueSnapshotBoard snapshot={boardSnapshot} maxWaiting={10} />
          </div>

          <div className="subcard">
            <h3 className="card__title card__title--sm">
              Waiting queue ({selectedView.waitingQueue.length})
            </h3>
            {selectedView.waitingQueue.length === 0 ? (
              <p className="empty-state">No checked-in patients are waiting.</p>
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
                    </tr>
                  </thead>
                  <tbody>
                    {selectedView.waitingQueue.map((entry, index) => (
                      <tr key={entry.tokenId}>
                        <td className="cell-nowrap">{index + 1}</td>
                        <td className="cell-nowrap">
                          <span className="token-number-badge">{entry.tokenNumber}</span>
                        </td>
                        <td className="cell-strong">{entry.patientName}</td>
                        <td>{entry.patientPhone || <span className="muted">No phone on file</span>}</td>
                        <td>{tokenSourceLabel(entry.source)}</td>
                        <td className="cell-nowrap">{formatDateTime(entry.checkedInAt)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}
    </section>
  );
}
