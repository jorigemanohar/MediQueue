import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import Alert from '../../components/Alert.jsx';
import SlotPicker from '../../components/SlotPicker.jsx';
import {
  cancelMyAppointment,
  fetchMyAppointments,
  rescheduleMyAppointment,
} from '../../services/appointmentService.js';
import {
  APPOINTMENT_STATUS_LABELS,
  statusPillClass,
} from '../../utils/appointmentDisplay.js';
import { getErrorMessage } from '../../utils/apiError.js';
import {
  formatDateLong,
  formatTime,
  isoPlusDays,
  todayIso,
} from '../../utils/format.js';

const PAGE_SIZE = 10;

const SCOPES = [
  { value: 'upcoming', label: 'Upcoming' },
  { value: 'past', label: 'Past' },
  { value: 'all', label: 'All' },
];

export default function PatientAppointmentsPage() {
  const [scope, setScope] = useState('upcoming');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [notice, setNotice] = useState('');
  const [actionError, setActionError] = useState('');
  const [busyId, setBusyId] = useState(null);

  const [cancelTargetId, setCancelTargetId] = useState(null);
  const [cancelReason, setCancelReason] = useState('');

  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [rescheduleDate, setRescheduleDate] = useState('');
  const [rescheduleSlot, setRescheduleSlot] = useState(null);
  const [rescheduleError, setRescheduleError] = useState('');
  const [rescheduleBusy, setRescheduleBusy] = useState(false);
  const [rescheduleRefreshKey, setRescheduleRefreshKey] = useState(0);

  const loadAppointments = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await fetchMyAppointments({ scope, page, size: PAGE_SIZE });
      if (data.content.length === 0 && page > 0) {
        setPage(data.totalPages > 0 ? Math.min(page - 1, data.totalPages - 1) : 0);
        return;
      }
      setPageData(data);
    } catch (err) {
      setError(getErrorMessage(err, 'Unable to load your appointments.'));
    } finally {
      setLoading(false);
    }
  }, [scope, page]);

  useEffect(() => {
    loadAppointments();
  }, [loadAppointments]);

  const resetPanels = () => {
    setCancelTargetId(null);
    setCancelReason('');
    setRescheduleTarget(null);
    setRescheduleDate('');
    setRescheduleSlot(null);
    setRescheduleError('');
  };

  const handleScopeChange = (nextScope) => {
    if (nextScope === scope) {
      return;
    }
    setScope(nextScope);
    setPage(0);
    setNotice('');
    setActionError('');
    resetPanels();
  };

  const toggleCancel = (appointment) => {
    setNotice('');
    setActionError('');
    setRescheduleTarget(null);
    setRescheduleDate('');
    setRescheduleSlot(null);
    setRescheduleError('');
    if (cancelTargetId === appointment.id) {
      setCancelTargetId(null);
      setCancelReason('');
      return;
    }
    setCancelTargetId(appointment.id);
    setCancelReason('');
  };

  const confirmCancel = async (appointment) => {
    setNotice('');
    setActionError('');
    if (cancelReason.trim().length > 500) {
      setActionError('Cancellation reason must be 500 characters or fewer.');
      return;
    }
    setBusyId(appointment.id);
    try {
      await cancelMyAppointment(appointment.id, cancelReason);
      setNotice(
        `Your appointment with ${appointment.doctorName} on ${formatDateLong(appointment.appointmentDate)} `
        + `at ${formatTime(appointment.startTime)} was cancelled.`,
      );
      setCancelTargetId(null);
      setCancelReason('');
      await loadAppointments();
    } catch (err) {
      setActionError(getErrorMessage(err, 'Unable to cancel the appointment.'));
    } finally {
      setBusyId(null);
    }
  };

  const openReschedule = (appointment) => {
    setNotice('');
    setActionError('');
    setCancelTargetId(null);
    setCancelReason('');
    setRescheduleTarget(appointment);
    setRescheduleDate('');
    setRescheduleSlot(null);
    setRescheduleError('');
    setRescheduleRefreshKey((value) => value + 1);
  };

  const closeReschedule = () => {
    setRescheduleTarget(null);
    setRescheduleDate('');
    setRescheduleSlot(null);
    setRescheduleError('');
  };

  const confirmReschedule = async () => {
    if (!rescheduleTarget || !rescheduleSlot) {
      setRescheduleError('Choose an available slot first.');
      return;
    }
    setRescheduleError('');
    setRescheduleBusy(true);
    try {
      const updated = await rescheduleMyAppointment(rescheduleTarget.id, {
        scheduleId: rescheduleSlot.scheduleId,
        appointmentDate: rescheduleSlot.date,
        startTime: rescheduleSlot.startTime,
      });
      setNotice(
        `Appointment moved to ${formatDateLong(updated.appointmentDate)}, `
        + `${formatTime(updated.startTime)} – ${formatTime(updated.endTime)} with ${updated.doctorName}.`,
      );
      closeReschedule();
      await loadAppointments();
    } catch (err) {
      setRescheduleError(getErrorMessage(err, 'Unable to reschedule the appointment.'));
      setRescheduleSlot(null);
    } finally {
      setRescheduleRefreshKey((value) => value + 1);
      setRescheduleBusy(false);
    }
  };

  const today = todayIso();
  const appointments = pageData?.content || [];

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Patient</p>
        <h1>My Appointments</h1>
        <p className="page-head__subtitle">
          Review your booked consultations, reschedule to another open slot, or cancel an
          upcoming visit. Past appointments are kept for your records.
        </p>
      </header>

      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">Appointments</h2>
            <p className="card__subtitle">Upcoming visits are shown soonest first.</p>
          </div>
          <Link to="/patient/find-care" className="btn btn--primary">Book new appointment</Link>
        </div>

        <div className="segmented" role="group" aria-label="Appointment scope">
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

        <Alert type="success">{notice}</Alert>
        <Alert type="error">{actionError}</Alert>

        {loading && (
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading your appointments…</span>
          </div>
        )}

        {!loading && error && (
          <div className="stack-sm">
            <Alert type="error">{error}</Alert>
            <div>
              <button type="button" className="btn btn--ghost btn--sm" onClick={loadAppointments}>
                Try again
              </button>
            </div>
          </div>
        )}

        {!loading && !error && appointments.length === 0 && (
          <p className="empty-state">
            {scope === 'upcoming'
              ? 'You have no upcoming appointments. Use “Book new appointment” to find a doctor and pick a slot.'
              : 'No appointments match this view yet.'}
          </p>
        )}

        {!loading && !error && appointments.length > 0 && (
          <div className="appointment-list">
            {appointments.map((appointment) => {
              const busy = busyId === appointment.id;
              const canManage = appointment.status === 'BOOKED' && appointment.appointmentDate >= today;
              const cancelling = cancelTargetId === appointment.id;
              const rescheduling = rescheduleTarget?.id === appointment.id;

              return (
                <article className="appointment-card" key={appointment.id}>
                  <div className="appointment-card__main">
                    <div className="appointment-card__when">
                      <span className="appointment-card__date">
                        {formatDateLong(appointment.appointmentDate)}
                      </span>
                      <span className="appointment-card__time">
                        {formatTime(appointment.startTime)} – {formatTime(appointment.endTime)}
                      </span>
                    </div>

                    <div className="appointment-card__info">
                      <h3 className="appointment-card__doctor">{appointment.doctorName}</h3>
                      <p className="muted">
                        {appointment.doctorSpecialization} · {appointment.departmentName}
                      </p>
                      <p className="muted">
                        {appointment.branchName}, {appointment.hospitalName}
                      </p>
                      {appointment.reason && (
                        <p className="appointment-card__note">
                          <strong>Reason:</strong> {appointment.reason}
                        </p>
                      )}
                      {appointment.assistedBooking && (
                        <p className="appointment-card__note">
                          <span className="caregiver-tag">Caregiver-assisted booking</span>{' '}
                          {appointment.caregiverName
                            ? `${appointment.caregiverName}${appointment.caregiverRelationship ? ` (${appointment.caregiverRelationship})` : ''} helped with this booking${appointment.caregiverPhone ? ` · ${appointment.caregiverPhone}` : ''}.`
                            : 'This appointment was booked with caregiver assistance.'}
                        </p>
                      )}
                      {appointment.status === 'CANCELLED' && appointment.cancellationReason && (
                        <p className="appointment-card__note">
                          <strong>Cancellation reason:</strong> {appointment.cancellationReason}
                        </p>
                      )}
                    </div>

                    <div className="appointment-card__side">
                      <span className={`pill ${statusPillClass(appointment.status)}`}>
                        {(APPOINTMENT_STATUS_LABELS[appointment.status] || appointment.status).toUpperCase()}
                      </span>
                      {canManage && (
                        <div className="btn-row">
                          <button
                            type="button"
                            className="btn btn--ghost btn--sm"
                            onClick={() => openReschedule(appointment)}
                            disabled={busy || rescheduleBusy}
                            aria-expanded={rescheduling}
                          >
                            Reschedule
                          </button>
                          <button
                            type="button"
                            className={`btn btn--sm ${cancelling ? 'btn--danger' : 'btn--ghost'}`}
                            onClick={() => toggleCancel(appointment)}
                            disabled={busy || rescheduleBusy}
                            aria-expanded={cancelling}
                          >
                            Cancel
                          </button>
                        </div>
                      )}
                      {appointment.status === 'BOOKED' && appointment.appointmentDate < today && (
                        <p className="muted appointment-card__hint">
                          Past booked visit — contact reception to update it.
                        </p>
                      )}
                    </div>
                  </div>

                  {cancelling && (
                    <div className="appointment-card__panel">
                      <p className="card__text">
                        <strong>Cancel this appointment?</strong> The slot will be released for
                        other patients and this cannot be undone.
                      </p>
                      <div className="field">
                        <label htmlFor={`cancel-reason-${appointment.id}`}>
                          Cancellation reason <span className="field__optional">(optional)</span>
                        </label>
                        <textarea
                          id={`cancel-reason-${appointment.id}`}
                          rows="2"
                          maxLength={500}
                          value={cancelReason}
                          onChange={(event) => setCancelReason(event.target.value)}
                          placeholder="e.g. Schedule conflict"
                          disabled={busy}
                        />
                        <p className="field__hint">{cancelReason.length}/500 characters</p>
                      </div>
                      <div className="btn-row">
                        <button
                          type="button"
                          className="btn btn--danger btn--sm"
                          onClick={() => confirmCancel(appointment)}
                          disabled={busy}
                        >
                          {busy ? 'Cancelling…' : 'Confirm cancellation'}
                        </button>
                        <button
                          type="button"
                          className="btn btn--ghost btn--sm"
                          onClick={() => toggleCancel(appointment)}
                          disabled={busy}
                        >
                          Keep appointment
                        </button>
                      </div>
                    </div>
                  )}

                  {rescheduling && (
                    <div className="appointment-card__panel">
                      <div className="card__header card__header--row">
                        <div>
                          <h4 className="card__title card__title--sm">
                            Reschedule with {appointment.doctorName}
                          </h4>
                          <p className="card__subtitle">
                            Currently {formatDateLong(appointment.appointmentDate)},{' '}
                            {formatTime(appointment.startTime)} – {formatTime(appointment.endTime)}.
                            Pick a new open slot below.
                          </p>
                        </div>
                        <button
                          type="button"
                          className="btn btn--ghost btn--sm"
                          onClick={closeReschedule}
                          disabled={rescheduleBusy}
                        >
                          Close
                        </button>
                      </div>

                      <Alert type="error">{rescheduleError}</Alert>

                      <SlotPicker
                        doctorId={appointment.doctorId}
                        date={rescheduleDate}
                        onDateChange={setRescheduleDate}
                        minDate={today}
                        maxDate={isoPlusDays(today, 60)}
                        selected={rescheduleSlot}
                        onSelect={setRescheduleSlot}
                        refreshKey={rescheduleRefreshKey}
                        idPrefix={`resched-${appointment.id}`}
                        disabled={rescheduleBusy}
                      />

                      <div className="form-actions">
                        <button
                          type="button"
                          className="btn btn--primary"
                          onClick={confirmReschedule}
                          disabled={rescheduleBusy || !rescheduleSlot}
                        >
                          {rescheduleBusy
                            ? 'Rescheduling…'
                            : rescheduleSlot
                              ? `Move to ${formatDateLong(rescheduleSlot.date)}, ${rescheduleSlot.startTime} – ${rescheduleSlot.endTime}`
                              : 'Choose a new slot'}
                        </button>
                        <button
                          type="button"
                          className="btn btn--ghost"
                          onClick={closeReschedule}
                          disabled={rescheduleBusy}
                        >
                          Cancel
                        </button>
                      </div>
                    </div>
                  )}
                </article>
              );
            })}
          </div>
        )}

        {pageData && pageData.totalPages > 1 && (
          <div className="pager">
            <span className="pager__info">
              Page {pageData.number + 1} of {pageData.totalPages} · {pageData.totalElements}{' '}
              appointment{pageData.totalElements === 1 ? '' : 's'}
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
    </section>
  );
}
