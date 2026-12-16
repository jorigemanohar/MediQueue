import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import { fetchAuditLogs } from '../../services/adminService.js';
import { getErrorMessage } from '../../utils/apiError.js';
import { formatDateTime } from '../../utils/format.js';

const PAGE_SIZE = 15;

const QUICK_ACTIONS = [
  { value: '', label: 'All actions' },
  { value: 'LOGIN_SUCCESS', label: 'LOGIN_SUCCESS' },
  { value: 'LOGIN_FAILED', label: 'LOGIN_FAILED' },
  { value: 'LOGOUT', label: 'LOGOUT' },
  { value: 'USER_REGISTERED', label: 'USER_REGISTERED' },
  { value: 'STAFF_CREATED', label: 'STAFF_CREATED' },
  { value: 'USER_STATUS_CHANGED', label: 'USER_STATUS_CHANGED' },
  { value: 'PROFILE_UPDATED', label: 'PROFILE_UPDATED' },
  { value: 'PASSWORD_CHANGED', label: 'PASSWORD_CHANGED' },
  { value: 'HOSPITAL_CREATED', label: 'HOSPITAL_CREATED' },
  { value: 'BRANCH_CREATED', label: 'BRANCH_CREATED' },
  { value: 'DEPARTMENT_CREATED', label: 'DEPARTMENT_CREATED' },
  { value: 'DOCTOR_CREATED', label: 'DOCTOR_CREATED' },
  { value: 'DOCTOR_REMOVED', label: 'DOCTOR_REMOVED' },
  { value: 'SCHEDULE_CREATED', label: 'SCHEDULE_CREATED' },
  { value: 'APPOINTMENT_BOOKED', label: 'APPOINTMENT_BOOKED' },
  { value: 'APPOINTMENT_RESCHEDULED', label: 'APPOINTMENT_RESCHEDULED' },
  { value: 'APPOINTMENT_CANCELLED', label: 'APPOINTMENT_CANCELLED' },
  { value: 'APPOINTMENT_COMPLETED', label: 'APPOINTMENT_COMPLETED' },
  { value: 'APPOINTMENT_NO_SHOW', label: 'APPOINTMENT_NO_SHOW' },
  { value: 'TOKEN_ISSUED', label: 'TOKEN_ISSUED' },
  { value: 'TOKEN_CANCELLED', label: 'TOKEN_CANCELLED' },
  { value: 'TOKEN_CHECKED_IN', label: 'TOKEN_CHECKED_IN' },
  { value: 'TOKEN_STATUS_UPDATED', label: 'TOKEN_STATUS_UPDATED' },
  { value: 'QUEUE_TOKEN_CALLED', label: 'QUEUE_TOKEN_CALLED' },
  { value: 'QUEUE_TOKEN_RECALLED', label: 'QUEUE_TOKEN_RECALLED' },
  { value: 'QUEUE_TOKEN_SKIPPED', label: 'QUEUE_TOKEN_SKIPPED' },
  { value: 'CONSULTATION_STARTED', label: 'CONSULTATION_STARTED' },
  { value: 'CONSULTATION_COMPLETED', label: 'CONSULTATION_COMPLETED' },
  { value: 'NOTIFICATION_READ', label: 'NOTIFICATION_READ' },
  { value: 'NOTIFICATIONS_READ_ALL', label: 'NOTIFICATIONS_READ_ALL' },
  { value: 'SERVICE_TOKEN_ISSUED', label: 'SERVICE_TOKEN_ISSUED' },
  { value: 'SERVICE_TOKEN_CALLED', label: 'SERVICE_TOKEN_CALLED' },
  { value: 'SERVICE_TOKEN_RECALLED', label: 'SERVICE_TOKEN_RECALLED' },
  { value: 'SERVICE_TOKEN_SKIPPED', label: 'SERVICE_TOKEN_SKIPPED' },
  { value: 'SERVICE_STARTED', label: 'SERVICE_STARTED' },
  { value: 'SERVICE_COMPLETED', label: 'SERVICE_COMPLETED' },
  { value: 'SERVICE_TOKEN_CANCELLED', label: 'SERVICE_TOKEN_CANCELLED' },
  { value: 'ANALYTICS_VIEWED', label: 'ANALYTICS_VIEWED' },
];

export default function AdminAuditPage() {
  const [actionInput, setActionInput] = useState('');
  const [appliedAction, setAppliedAction] = useState('');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadLogs = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setPageData(await fetchAuditLogs({ action: appliedAction, page, size: PAGE_SIZE }));
    } catch (err) {
      setError(getErrorMessage(err, 'Unable to load audit logs.'));
    } finally {
      setLoading(false);
    }
  }, [appliedAction, page]);

  useEffect(() => {
    loadLogs();
  }, [loadLogs]);

  const handleFilterSubmit = (event) => {
    event.preventDefault();
    const nextAction = actionInput.trim();
    if (page === 0 && appliedAction === nextAction) {
      loadLogs();
      return;
    }
    setPage(0);
    setAppliedAction(nextAction);
  };

  const handleReset = () => {
    setActionInput('');
    setAppliedAction('');
    setPage(0);
  };

  const logs = pageData?.content ?? [];

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Administration</p>
        <h1>Audit Trail</h1>
        <p className="page-head__subtitle">
          Read-only history of authentication and account administration events, newest first.
        </p>
      </header>

      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">Recorded events</h2>
            <p className="card__subtitle">
              {pageData ? `${pageData.totalElements} event${pageData.totalElements === 1 ? '' : 's'} found` : 'Loading audit trail…'}
            </p>
          </div>
          <form className="filters" onSubmit={handleFilterSubmit}>
            <div className="field field--inline">
              <label htmlFor="audit-action-select">Action</label>
              <select
                id="audit-action-select"
                value={QUICK_ACTIONS.some((item) => item.value === actionInput) ? actionInput : ''}
                onChange={(event) => { setActionInput(event.target.value); setPage(0); setAppliedAction(event.target.value); }}
              >
                {QUICK_ACTIONS.map((item) => (
                  <option key={item.value || 'all'} value={item.value}>{item.label}</option>
                ))}
              </select>
            </div>
            <div className="field field--inline">
              <label htmlFor="audit-action-input">Action contains</label>
              <input
                id="audit-action-input"
                type="search"
                value={actionInput}
                onChange={(event) => setActionInput(event.target.value)}
                placeholder="e.g. LOGIN"
              />
            </div>
            <div className="filters__actions">
              <button type="submit" className="btn btn--primary btn--sm">Filter</button>
              <button type="button" className="btn btn--ghost btn--sm" onClick={handleReset}>Reset</button>
            </div>
          </form>
        </div>

        <Alert type="error">{error}</Alert>

        {loading && (
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading audit trail…</span>
          </div>
        )}

        {!loading && logs.length === 0 && !error && (
          <p className="empty-state">No audit events match the current filter.</p>
        )}

        {!loading && logs.length > 0 && (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Time</th>
                  <th scope="col">Action</th>
                  <th scope="col">Actor</th>
                  <th scope="col">Entity</th>
                  <th scope="col">IP address</th>
                  <th scope="col">Details</th>
                </tr>
              </thead>
              <tbody>
                {logs.map((entry) => (
                  <tr key={entry.id}>
                    <td className="cell-nowrap">{formatDateTime(entry.createdAt)}</td>
                    <td><span className="action-chip">{entry.action}</span></td>
                    <td>{entry.userEmail || <span className="muted">Unknown / anonymous</span>}</td>
                    <td>
                      {entry.entityType ? (
                        <>
                          {entry.entityType}
                          {entry.entityId ? <span className="muted"> #{entry.entityId}</span> : null}
                        </>
                      ) : '—'}
                    </td>
                    <td className="cell-nowrap">{entry.ipAddress || '—'}</td>
                    <td>
                      <code className="code-inline" title={entry.details || ''}>
                        {entry.details || '—'}
                      </code>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {pageData && pageData.totalPages > 1 && (
          <div className="pager">
            <button
              type="button"
              className="btn btn--ghost btn--sm"
              disabled={pageData.first || loading}
              onClick={() => setPage((current) => Math.max(0, current - 1))}
            >
              Previous
            </button>
            <span className="pager__info">Page {pageData.number + 1} of {pageData.totalPages}</span>
            <button
              type="button"
              className="btn btn--ghost btn--sm"
              disabled={pageData.last || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              Next
            </button>
          </div>
        )}
      </div>
    </section>
  );
}
