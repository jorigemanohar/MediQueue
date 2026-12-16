import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import {
  createDepartment,
  fetchAllBranches,
  fetchDepartments,
  setDepartmentEnabled,
  updateDepartment,
} from '../../services/careAdminService.js';
import { getErrorMessage, getFieldErrors } from '../../utils/apiError.js';

const CODE_PATTERN = /^[A-Za-z0-9-]{2,20}$/;
const EMPTY_FORM = { name: '', code: '', description: '' };

function validateForm(form) {
  const errors = {};
  if (!form.name.trim()) {
    errors.name = 'Department name is required.';
  } else if (form.name.trim().length > 120) {
    errors.name = 'Department name must be 120 characters or fewer.';
  }
  if (!form.code.trim()) {
    errors.code = 'Department code is required.';
  } else if (!CODE_PATTERN.test(form.code.trim())) {
    errors.code = 'Code must be 2-20 letters, digits or hyphens.';
  }
  if (form.description.trim().length > 1000) {
    errors.description = 'Description must be 1000 characters or fewer.';
  }
  return errors;
}

function departmentPayload(form) {
  return {
    name: form.name.trim(),
    code: form.code.trim(),
    description: form.description.trim() || null,
  };
}

export default function AdminDepartmentsPage() {
  const [branches, setBranches] = useState([]);
  const [branchesLoading, setBranchesLoading] = useState(true);
  const [selectedBranchId, setSelectedBranchId] = useState('');

  const [departments, setDepartments] = useState([]);
  const [loading, setLoading] = useState(false);
  const [listError, setListError] = useState('');
  const [notice, setNotice] = useState('');
  const [busyId, setBusyId] = useState(null);

  const [form, setForm] = useState(EMPTY_FORM);
  const [editingId, setEditingId] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      setBranchesLoading(true);
      try {
        const data = await fetchAllBranches();
        if (!cancelled) {
          setBranches(data);
        }
      } catch (err) {
        if (!cancelled) {
          setListError(getErrorMessage(err, 'Unable to load branches.'));
        }
      } finally {
        if (!cancelled) {
          setBranchesLoading(false);
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, []);

  const loadDepartments = useCallback(async (branchId) => {
    if (!branchId) {
      setDepartments([]);
      return;
    }
    setLoading(true);
    setListError('');
    try {
      setDepartments(await fetchDepartments(branchId));
    } catch (err) {
      setListError(getErrorMessage(err, 'Unable to load departments.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDepartments(selectedBranchId);
  }, [selectedBranchId, loadDepartments]);

  const selectedBranch = branches.find((branch) => String(branch.id) === String(selectedBranchId)) || null;

  const resetForm = () => {
    setForm(EMPTY_FORM);
    setEditingId(null);
    setFieldErrors({});
    setFormError('');
  };

  const handleBranchChange = (event) => {
    setSelectedBranchId(event.target.value);
    resetForm();
    setNotice('');
    setListError('');
  };

  const handleChange = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  };

  const startEdit = (department) => {
    setEditingId(department.id);
    setForm({
      name: department.name || '',
      code: department.code || '',
      description: department.description || '',
    });
    setFieldErrors({});
    setFormError('');
    setNotice('');
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (!selectedBranchId) {
      return;
    }
    setFormError('');
    setNotice('');
    const errors = validateForm(form);
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    setSaving(true);
    try {
      if (editingId) {
        const updated = await updateDepartment(editingId, departmentPayload(form));
        setNotice(`Department "${updated.name}" has been updated.`);
      } else {
        const created = await createDepartment(selectedBranchId, departmentPayload(form));
        setNotice(`Department "${created.name}" has been created.`);
      }
      resetForm();
      await loadDepartments(selectedBranchId);
      const refreshed = await fetchAllBranches();
      setBranches(refreshed);
    } catch (err) {
      setFieldErrors(getFieldErrors(err));
      setFormError(getErrorMessage(err, 'Unable to save the department.'));
    } finally {
      setSaving(false);
    }
  };

  const handleToggle = async (department) => {
    setBusyId(department.id);
    setListError('');
    setNotice('');
    try {
      const updated = await setDepartmentEnabled(department.id, !department.enabled);
      setNotice(`Department "${updated.name}" has been ${updated.enabled ? 'enabled' : 'disabled'}.`);
      await loadDepartments(selectedBranchId);
    } catch (err) {
      setListError(getErrorMessage(err, 'Unable to change the department status.'));
    } finally {
      setBusyId(null);
    }
  };

  const errorFor = (name) => (
    fieldErrors[name] ? (
      <p className="field__error" id={`dept-${name}-error`}>{fieldErrors[name]}</p>
    ) : null
  );

  const inputProps = (name) => ({
    id: `dept-${name}`,
    name,
    value: form[name],
    onChange: handleChange,
    'aria-invalid': Boolean(fieldErrors[name]),
    'aria-describedby': fieldErrors[name] ? `dept-${name}-error` : undefined,
  });

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Administration</p>
        <h1>Departments</h1>
        <p className="page-head__subtitle">
          Choose a branch, then add or maintain its clinical departments. Department codes are
          unique within a branch; doctors are assigned to a department.
        </p>
      </header>

      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">Select a branch</h2>
            <p className="card__subtitle">
              Departments belong to a single hospital branch.
            </p>
          </div>
          <div className="field field--inline">
            <label htmlFor="dept-branch">Branch</label>
            <select
              id="dept-branch"
              value={selectedBranchId}
              onChange={handleBranchChange}
              disabled={branchesLoading}
            >
              <option value="">{branchesLoading ? 'Loading branches…' : 'Choose a branch…'}</option>
              {branches.map((branch) => (
                <option key={branch.id} value={branch.id}>
                  {branch.hospitalName} · {branch.name} ({branch.code})
                </option>
              ))}
            </select>
          </div>
        </div>

        {!branchesLoading && branches.length === 0 && (
          <p className="empty-state">
            No branches exist yet. Create a hospital and at least one branch on the Hospitals &amp;
            Branches page first.
          </p>
        )}
      </div>

      {selectedBranch && (
        <>
          <div className="card">
            <div className="card__header">
              <h2 className="card__title">{editingId ? 'Edit department' : 'Add department'}</h2>
              <p className="card__subtitle">
                New department under {selectedBranch.hospitalName} — {selectedBranch.name}.
              </p>
            </div>

            <Alert type="error">{formError}</Alert>
            <Alert type="success">{notice}</Alert>

            <form className="form" onSubmit={handleSubmit} noValidate>
              <div className="form-grid">
                <div className="field">
                  <label htmlFor="dept-name">Department name</label>
                  <input {...inputProps('name')} type="text" placeholder="e.g. Cardiology" />
                  {errorFor('name')}
                </div>
                <div className="field">
                  <label htmlFor="dept-code">Department code</label>
                  <input {...inputProps('code')} type="text" autoComplete="off" placeholder="e.g. CARDIO" />
                  {errorFor('code')}
                </div>
              </div>

              <div className="field">
                <label htmlFor="dept-description">Description <span className="field__optional">(optional)</span></label>
                <textarea {...inputProps('description')} rows={2} placeholder="What this department treats" />
                {errorFor('description')}
              </div>

              <div className="form-actions">
                <button type="submit" className="btn btn--primary" disabled={saving}>
                  {saving ? 'Saving…' : editingId ? 'Save changes' : 'Add department'}
                </button>
                {editingId && (
                  <button type="button" className="btn btn--ghost" onClick={resetForm} disabled={saving}>
                    Cancel edit
                  </button>
                )}
              </div>
            </form>
          </div>

          <div className="card">
            <div className="card__header">
              <h2 className="card__title">Departments in {selectedBranch.name}</h2>
              <p className="card__subtitle">
                {loading
                  ? 'Loading departments…'
                  : `${departments.length} department${departments.length === 1 ? '' : 's'} found`}
              </p>
            </div>

            <Alert type="error">{listError}</Alert>

            {loading && (
              <div className="loading-row" role="status">
                <span className="spinner" aria-hidden="true" />
                <span>Loading departments…</span>
              </div>
            )}

            {!loading && departments.length === 0 && !listError && (
              <p className="empty-state">This branch has no departments yet.</p>
            )}

            {!loading && departments.length > 0 && (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th scope="col">Department</th>
                      <th scope="col">Description</th>
                      <th scope="col">Doctors</th>
                      <th scope="col">Status</th>
                      <th scope="col"><span className="sr-only">Actions</span></th>
                    </tr>
                  </thead>
                  <tbody>
                    {departments.map((department) => {
                      const busy = busyId === department.id;
                      return (
                        <tr key={department.id}>
                          <td>
                            <span className="cell-strong">{department.name}</span>{' '}
                            <span className="code-inline">{department.code}</span>
                          </td>
                          <td>{department.description || '—'}</td>
                          <td>{department.doctorCount}</td>
                          <td>
                            <span className={`pill ${department.enabled ? 'pill--ok' : 'pill--bad'}`}>
                              {department.enabled ? 'ACTIVE' : 'DISABLED'}
                            </span>
                          </td>
                          <td className="table-actions">
                            <div className="btn-row">
                              <button
                                type="button"
                                className="btn btn--ghost btn--sm"
                                onClick={() => startEdit(department)}
                              >
                                Edit
                              </button>
                              <button
                                type="button"
                                className={`btn btn--sm ${department.enabled ? 'btn--danger' : 'btn--ghost'}`}
                                onClick={() => handleToggle(department)}
                                disabled={busy}
                              >
                                {busy ? 'Saving…' : department.enabled ? 'Disable' : 'Enable'}
                              </button>
                            </div>
                          </td>
                        </tr>
                      );
                    })}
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
