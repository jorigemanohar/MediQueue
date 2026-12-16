import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import {
  fetchDoctorAppointments,
  updateDoctorAppointmentStatus,
} from '../../services/appointmentService.js';
import {
  APPOINTMENT_STATUS_LABELS,
  APPOINTMENT_STATUS_OPTIONS,
  statusPillClass,
} from '../../utils/appointmentDisplay.js';
import { getErrorMessage } from '../../utils/apiError.js';
import { formatDateLong, formatTime, todayIso } from '../../utils/format.js';

const PAGE_SIZE = 10;

const SCOPES = [
  { value: 'upcoming', label: 'Upcoming' },
  { value: 'past', label: 'Past' },
  { value: 'all', label: 'All' },
];

export default function DoctorAppointmentsPage() {
  const [scope, setScope] = useState('upcoming');
  const [date, setDate] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [notice, setNotice] = useState('');
  const [actionError, setActionError] = useState('');
  const [confirm, setConfirm] = useState(null);
  const [busyId, setBusyId] = useState(null);

  const loadAppointments = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await fetchDoctorAppointments({
        date,
        status,
        scope,
        page,
        size: PAGE_SIZE,
      });
      if (data.content.length === 0 && page > 0) {
        setPage(data.totalPages > 0 ? Math.min(page - 1, data.totalPages - 1) : 0);
        return;
      }
      setPageData(data);
    } catch (err) {
      setError(getErrorMessage(err, 'Unable to load appointments.'));
    } finally {
      setLoading(false);
    }
  }, [date, status, scope, page]);

  useEffect(() => {
    loadAppointments();
  }, [loadAppointments]);

  const handleScopeChange = (nextScope) => {
    if (nextScope === scope) {
      return;
    }
    setScope(nextScope);
    setPage(0);
    setConfirm(null);
    setNotice('');
    setActionError('');
  };

  const handleReset = () => {
    setScope('upcoming');
    setDate('');
    setStatus('');
    setPage(0);
    setConfirm(null);
    setNotice('');
    setActionError('');
  };

  const applyStatus = async (appointment, nextStatus) => {
    setNotice('');
    setActionError('');
    setBusyId(appointment.id);
    try {
      await updateDoctorAppointmentStatus(appointment.id, nextStatus);
      setNotice(
        `${appointment.patientName} on ${formatDateLong(appointment.appointmentDate)} at `
        + `${formatTime(appointment.startTime)} was marked ${nextStatus === 'COMPLETED' ? 'completed' : 'as no-show'}.`,
      );
      setConfirm(null);
      await loadAppointments();
    } catch (err) {
      setActionError(getErrorMessage(err, 'Unable to update the appointment status.'));
    } finally {
      setBusyId(null);
    }
  };

  const today = todayIso();
  const appointments = pageData?.content || [];
  const filtersActive = Boolean(date || status || scope !== 'upcoming');

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Doctor</p>
        <h1>My Appointments</h1>
        <p className="page-head__subtitle">
          Review the patients booked with you. On the appointment day you can mark a booked visit
          as completed or no-show; cancelled visits stay in your history.
        </p>
      </header>

      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">Consultation list</h2>
            <p className="card__subtitle">
              {pageData
                ? `${pageData.totalElements} appointment${pageData.totalElements === 1 ? '' : 's'} match the current filters`
                : 'Loading your consultation list'}
            </p>
          </div>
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

        <form className="filters filters--wide" onSubmit={(event) => event.preventDefault()}>
          <div className="field field--inline">
            <label htmlFor="doctor-appt-date">Date</label>
            <input
              id="doctor-appt-date"
              type="date"
              value={date}
              onChange={(event) => {
                setDate(event.target.value);
                setPage(0);
                setConfirm(null);
              }}
            />
          </div>
          <div className="field field--inline">
            <label htmlFor="doctor-appt-status">Status</label>
            <select
              id="doctor-appt-status"
              value={status}
              onChange={(event) => {
                setStatus(event.target.value);
                setPage(0);
                setConfirm(null);
              }}
            >
              <option value="">All statuses</option>
              {APPOINTMENT_STATUS_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>{option.label}</option>
              ))}
            </select>
          </div>
          <div className="filters__actions">
            <button
              type="button"
              className="btn btn--ghost btn--sm"
              onClick={handleReset}
              disabled={!filtersActive}
            >
              Reset filters
            </button>
          </div>
        </form>

        <Alert type="success">{notice}</Alert>
        <Alert type="error">{actionError}</Alert>
        <Alert type="error">{error}</Alert>

        {loading && (
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading appointments…</span>
          </div>
        )}

        {!loading && error && (
          <div>
            <button type="button" className="btn btn--ghost btn--sm" onClick={loadAppointments}>
              Try again
            </button>
          </div>
        )}

        {!loading && !error && appointments.length === 0 && (
          <p className="empty-state">
            No appointments match the current filters. Try switching the scope or resetting the
            filters.
          </p>
        )}

        {!loading && !error && appointments.length > 0 && (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Date &amp; time</th>
                  <th scope="col">Patient</th>
                  <th scope="col">Location</th>
                  <th scope="col">Reason</th>
                  <th scope="col">Status</th>
                  <th scope="col"><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                {appointments.map((appointment) => {
                  const busy = busyId === appointment.id;
                  const canAttend = appointment.status === 'BOOKED'
                    && appointment.appointmentDate <= today;
                  const confirming = confirm?.id === appointment.id ? confirm.status : null;

                  return (
                    <tr key={appointment.id}>
                      <td className="cell-nowrap">
                        <span className="cell-strong">
                          {formatDateLong(appointment.appointmentDate)}
                        </span>
                        <div className="muted cell-sub">
                          {formatTime(appointment.startTime)} – {formatTime(appointment.endTime)}
                        </div>
                      </td>
                      <td>
                        <span className="cell-strong">{appointment.patientName}</span>
                        <div className="muted cell-sub">{appointment.patientPhone || 'No phone on file'}</div>
                      </td>
                      <td>
                        {appointment.departmentName}
                        <div className="muted cell-sub">
                          {appointment.branchName} · {appointment.hospitalName}
                        </div>
                      </td>
                      <td>
                        {appointment.reason || '—'}
                        {appointment.status === 'CANCELLED' && appointment.cancellationReason && (
                          <div className="muted cell-sub">
                            Cancelled: {appointment.cancellationReason}
                          </div>
                        )}
                      </td>
                      <td>
                        <span className={`pill ${statusPillClass(appointment.status)}`}>
                          {(APPOINTMENT_STATUS_LABELS[appointment.status] || appointment.status).toUpperCase()}
                        </span>
                      </td>
                      <td className="table-actions">
                        {canAttend ? (
                          confirming ? (
                            <div className="btn-row">
                              <button
                                type="button"
                                className={`btn btn--sm ${confirming === 'COMPLETED' ? 'btn--primary' : 'btn--danger'}`}
                                onClick={() => applyStatus(appointment, confirming)}
                                disabled={busy}
                              >
                                {busy
                                  ? 'Saving…'
                                  : confirming === 'COMPLETED'
                                    ? 'Confirm completed'
                                    : 'Confirm no-show'}
                              </button>
                              <button
                                type="button"
                                className="btn btn--ghost btn--sm"
                                onClick={() => setConfirm(null)}
                                disabled={busy}
                              >
                                Back
                              </button>
                            </div>
                          ) : (
                            <div className="btn-row">
                              <button
                                type="button"
                                className="btn btn--primary btn--sm"
                                onClick={() => setConfirm({ id: appointment.id, status: 'COMPLETED' })}
                              >
                                Mark completed
                              </button>
                              <button
                                type="button"
                                className="btn btn--ghost btn--sm"
                                onClick={() => setConfirm({ id: appointment.id, status: 'NO_SHOW' })}
                              >
                                No-show
                              </button>
                            </div>
                          )
                        ) : (
                          <span className="muted">
                            {appointment.status === 'BOOKED' ? 'Upcoming — mark on the day' : '—'}
                          </span>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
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
