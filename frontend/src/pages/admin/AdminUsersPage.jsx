import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import { useAuth } from '../../context/AuthContext.jsx';
import { createStaffAccount, fetchUsers, setUserEnabled } from '../../services/adminService.js';
import { getErrorMessage, getFieldErrors } from '../../utils/apiError.js';
import { formatDateTime } from '../../utils/format.js';
import { ROLE_LABELS } from '../../utils/roleHome.js';

const ROLE_FILTERS = ['', 'PATIENT', 'DOCTOR', 'RECEPTIONIST', 'ADMIN', 'LAB_STAFF', 'PHARMACY_STAFF'];
const STAFF_ROLES = ['RECEPTIONIST', 'LAB_STAFF', 'PHARMACY_STAFF', 'ADMIN'];
const PAGE_SIZE = 10;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_PATTERN = /^[0-9+() -]{7,20}$/;

const EMPTY_STAFF_FORM = {
  fullName: '',
  email: '',
  phone: '',
  password: '',
  role: 'RECEPTIONIST',
};

function validateStaffForm(form) {
  const errors = {};
  if (!form.fullName.trim()) {
    errors.fullName = 'Full name is required.';
  } else if (form.fullName.trim().length > 120) {
    errors.fullName = 'Full name must be 120 characters or fewer.';
  }
  if (!form.email.trim()) {
    errors.email = 'Email is required.';
  } else if (!EMAIL_PATTERN.test(form.email.trim())) {
    errors.email = 'Email must be a valid address.';
  }
  if (form.phone.trim() && !PHONE_PATTERN.test(form.phone.trim())) {
    errors.phone = 'Phone must contain 7 to 20 digits (spaces, +, -, ( ) allowed).';
  }
  if (!form.password) {
    errors.password = 'Password is required.';
  } else if (form.password.length < 8) {
    errors.password = 'Password must be at least 8 characters.';
  } else if (form.password.length > 72) {
    errors.password = 'Password must be 72 characters or fewer.';
  } else if (!/(?=.*[A-Za-z])(?=.*\d)/.test(form.password)) {
    errors.password = 'Password must include at least one letter and one number.';
  }
  if (!STAFF_ROLES.includes(form.role)) {
    errors.role = 'Select a valid staff role.';
  }
  return errors;
}

export default function AdminUsersPage() {
  const { user: currentUser } = useAuth();

  const [roleFilter, setRoleFilter] = useState('');
  const [queryInput, setQueryInput] = useState('');
  const [appliedQuery, setAppliedQuery] = useState('');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [listError, setListError] = useState('');
  const [listNotice, setListNotice] = useState('');
  const [busyUserId, setBusyUserId] = useState(null);

  const [staffForm, setStaffForm] = useState(EMPTY_STAFF_FORM);
  const [staffFieldErrors, setStaffFieldErrors] = useState({});
  const [staffError, setStaffError] = useState('');
  const [staffNotice, setStaffNotice] = useState('');
  const [creating, setCreating] = useState(false);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setListError('');
    try {
      const data = await fetchUsers({ role: roleFilter, query: appliedQuery, page, size: PAGE_SIZE });
      setPageData(data);
    } catch (err) {
      setListError(getErrorMessage(err, 'Unable to load users.'));
    } finally {
      setLoading(false);
    }
  }, [roleFilter, appliedQuery, page]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  const handleFilterSubmit = (event) => {
    event.preventDefault();
    const nextQuery = queryInput.trim();
    if (page === 0 && appliedQuery === nextQuery) {
      loadUsers();
      return;
    }
    setPage(0);
    setAppliedQuery(nextQuery);
  };

  const handleResetFilters = () => {
    setRoleFilter('');
    setQueryInput('');
    setAppliedQuery('');
    setPage(0);
  };

  const handleToggle = async (target) => {
    setBusyUserId(target.id);
    setListError('');
    setListNotice('');
    try {
      const updated = await setUserEnabled(target.id, !target.enabled);
      setPageData((current) => (current ? {
        ...current,
        content: current.content.map((item) => (item.id === updated.id ? updated : item)),
      } : current));
      setListNotice(`${updated.email} has been ${updated.enabled ? 'enabled' : 'disabled'}.`);
    } catch (err) {
      setListError(getErrorMessage(err, 'Unable to change the account status.'));
    } finally {
      setBusyUserId(null);
    }
  };

  const handleStaffChange = (event) => {
    const { name, value } = event.target;
    setStaffForm((current) => ({ ...current, [name]: value }));
  };

  const handleCreateStaff = async (event) => {
    event.preventDefault();
    setStaffError('');
    setStaffNotice('');
    const errors = validateStaffForm(staffForm);
    setStaffFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    setCreating(true);
    try {
      const created = await createStaffAccount({
        fullName: staffForm.fullName.trim(),
        email: staffForm.email.trim(),
        phone: staffForm.phone.trim() || null,
        password: staffForm.password,
        role: staffForm.role,
      });
      setStaffNotice(
        `Staff account created for ${created.email} (${ROLE_LABELS[created.role] || created.role}).`,
      );
      setStaffForm(EMPTY_STAFF_FORM);
      if (page === 0) {
        loadUsers();
      } else {
        setPage(0);
      }
    } catch (err) {
      setStaffFieldErrors(getFieldErrors(err));
      setStaffError(getErrorMessage(err, 'Unable to create the staff account.'));
    } finally {
      setCreating(false);
    }
  };

  const staffErrorFor = (name) => (
    staffFieldErrors[name] ? (
      <p className="field__error" id={`staff-${name}-error`}>{staffFieldErrors[name]}</p>
    ) : null
  );

  const staffInputProps = (name) => ({
    id: `staff-${name}`,
    name,
    value: staffForm[name],
    onChange: handleStaffChange,
    'aria-invalid': Boolean(staffFieldErrors[name]),
    'aria-describedby': staffFieldErrors[name] ? `staff-${name}-error` : undefined,
  });

  const users = pageData?.content ?? [];

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Administration</p>
        <h1>Users &amp; Access</h1>
        <p className="page-head__subtitle">
          Search accounts, create staff logins and enable or disable portal access. Every change is
          recorded in the audit trail.
        </p>
      </header>

      <div className="card">
        <div className="card__header">
          <h2 className="card__title">Create staff account</h2>
          <p className="card__subtitle">
            For receptionists, laboratory staff, pharmacy staff and administrators. Patient
            accounts self-register from the public registration page; doctor accounts are created
            on the Doctors &amp; Schedules page so the clinical profile is created together.
          </p>
        </div>

        <Alert type="error">{staffError}</Alert>
        <Alert type="success">{staffNotice}</Alert>

        <form className="form" onSubmit={handleCreateStaff} noValidate>
          <div className="form-grid">
            <div className="field">
              <label htmlFor="staff-fullName">Full name</label>
              <input {...staffInputProps('fullName')} type="text" placeholder="e.g. Ravi Deshmukh" />
              {staffErrorFor('fullName')}
            </div>
            <div className="field">
              <label htmlFor="staff-email">Email address</label>
              <input {...staffInputProps('email')} type="email" autoComplete="off" placeholder="name@mediqueue.test" />
              {staffErrorFor('email')}
            </div>
          </div>

          <div className="form-grid form-grid--three">
            <div className="field">
              <label htmlFor="staff-phone">Phone number <span className="field__optional">(optional)</span></label>
              <input {...staffInputProps('phone')} type="tel" placeholder="9876501111" />
              {staffErrorFor('phone')}
            </div>
            <div className="field">
              <label htmlFor="staff-role">Role</label>
              <select {...staffInputProps('role')}>
                {STAFF_ROLES.map((role) => (
                  <option key={role} value={role}>{ROLE_LABELS[role] || role}</option>
                ))}
              </select>
              {staffErrorFor('role')}
            </div>
            <div className="field">
              <label htmlFor="staff-password">Temporary password</label>
              <input
                {...staffInputProps('password')}
                type="password"
                autoComplete="new-password"
                placeholder="Min 8 chars, letter + number"
              />
              {staffErrorFor('password')}
            </div>
          </div>

          <div className="form-actions">
            <button type="submit" className="btn btn--primary" disabled={creating}>
              {creating ? 'Creating account…' : 'Create staff account'}
            </button>
          </div>
        </form>
      </div>

      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">Accounts</h2>
            <p className="card__subtitle">
              {pageData ? `${pageData.totalElements} account${pageData.totalElements === 1 ? '' : 's'} found` : 'Loading accounts…'}
            </p>
          </div>
          <form className="filters" onSubmit={handleFilterSubmit}>
            <div className="field field--inline">
              <label htmlFor="filter-role">Role</label>
              <select
                id="filter-role"
                value={roleFilter}
                onChange={(event) => { setRoleFilter(event.target.value); setPage(0); }}
              >
                <option value="">All roles</option>
                {ROLE_FILTERS.filter(Boolean).map((role) => (
                  <option key={role} value={role}>{ROLE_LABELS[role] || role}</option>
                ))}
              </select>
            </div>
            <div className="field field--inline">
              <label htmlFor="filter-query">Search</label>
              <input
                id="filter-query"
                type="search"
                value={queryInput}
                onChange={(event) => setQueryInput(event.target.value)}
                placeholder="Name or email"
              />
            </div>
            <div className="filters__actions">
              <button type="submit" className="btn btn--primary btn--sm">Search</button>
              <button type="button" className="btn btn--ghost btn--sm" onClick={handleResetFilters}>Reset</button>
            </div>
          </form>
        </div>

        <Alert type="error">{listError}</Alert>
        <Alert type="success">{listNotice}</Alert>

        {loading && (
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading accounts…</span>
          </div>
        )}

        {!loading && users.length === 0 && !listError && (
          <p className="empty-state">No accounts match the current filters.</p>
        )}

        {!loading && users.length > 0 && (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Name</th>
                  <th scope="col">Email</th>
                  <th scope="col">Role</th>
                  <th scope="col">Status</th>
                  <th scope="col">Last login</th>
                  <th scope="col">Created</th>
                  <th scope="col"><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                {users.map((account) => {
                  const isSelf = account.id === currentUser.id;
                  const busy = busyUserId === account.id;
                  return (
                    <tr key={account.id}>
                      <td>
                        <span className="cell-strong">{account.fullName}</span>
                        {isSelf && <span className="tag-self">You</span>}
                      </td>
                      <td>{account.email}</td>
                      <td>
                        <span className={`role-badge role-badge--${account.role.toLowerCase()}`}>
                          {ROLE_LABELS[account.role] || account.role}
                        </span>
                      </td>
                      <td>
                        <span className={`pill ${account.enabled ? 'pill--ok' : 'pill--bad'}`}>
                          {account.enabled ? 'ACTIVE' : 'DISABLED'}
                        </span>
                      </td>
                      <td>{formatDateTime(account.lastLoginAt)}</td>
                      <td>{formatDateTime(account.createdAt)}</td>
                      <td className="table-actions">
                        <button
                          type="button"
                          className={`btn btn--sm ${account.enabled ? 'btn--danger' : 'btn--ghost'}`}
                          onClick={() => handleToggle(account)}
                          disabled={busy || (isSelf && account.enabled)}
                          title={isSelf && account.enabled ? 'You cannot disable your own account.' : undefined}
                        >
                          {busy ? 'Saving…' : account.enabled ? 'Disable' : 'Enable'}
                        </button>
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
