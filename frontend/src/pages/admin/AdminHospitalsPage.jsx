import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import {
  createBranch,
  createHospital,
  fetchBranches,
  fetchHospitals,
  setBranchEnabled,
  setHospitalEnabled,
  updateBranch,
  updateHospital,
} from '../../services/careAdminService.js';
import { getErrorMessage, getFieldErrors } from '../../utils/apiError.js';

const CODE_PATTERN = /^[A-Za-z0-9-]{2,20}$/;
const PHONE_PATTERN = /^[0-9+() -]{7,20}$/;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const EMPTY_HOSPITAL = {
  name: '',
  code: '',
  description: '',
  address: '',
  city: '',
  state: '',
  phone: '',
  email: '',
};

const EMPTY_BRANCH = {
  name: '',
  code: '',
  address: '',
  city: '',
  state: '',
  phone: '',
  email: '',
};

function validateCommonLocation(form, errors) {
  if (form.phone.trim() && !PHONE_PATTERN.test(form.phone.trim())) {
    errors.phone = 'Phone must contain 7 to 20 digits (spaces, +, -, ( ) allowed).';
  }
  if (form.email.trim() && !EMAIL_PATTERN.test(form.email.trim())) {
    errors.email = 'Email must be a valid address.';
  }
  if (form.city.trim().length > 100) {
    errors.city = 'City must be 100 characters or fewer.';
  }
  if (form.state.trim().length > 100) {
    errors.state = 'State must be 100 characters or fewer.';
  }
  if (form.address.trim().length > 500) {
    errors.address = 'Address must be 500 characters or fewer.';
  }
}

function validateHospitalForm(form) {
  const errors = {};
  if (!form.name.trim()) {
    errors.name = 'Hospital name is required.';
  } else if (form.name.trim().length > 150) {
    errors.name = 'Hospital name must be 150 characters or fewer.';
  }
  if (!form.code.trim()) {
    errors.code = 'Hospital code is required.';
  } else if (!CODE_PATTERN.test(form.code.trim())) {
    errors.code = 'Code must be 2-20 letters, digits or hyphens.';
  }
  if (form.description.trim().length > 1000) {
    errors.description = 'Description must be 1000 characters or fewer.';
  }
  validateCommonLocation(form, errors);
  return errors;
}

function validateBranchForm(form) {
  const errors = {};
  if (!form.name.trim()) {
    errors.name = 'Branch name is required.';
  } else if (form.name.trim().length > 150) {
    errors.name = 'Branch name must be 150 characters or fewer.';
  }
  if (!form.code.trim()) {
    errors.code = 'Branch code is required.';
  } else if (!CODE_PATTERN.test(form.code.trim())) {
    errors.code = 'Code must be 2-20 letters, digits or hyphens.';
  }
  validateCommonLocation(form, errors);
  return errors;
}

function hospitalPayload(form) {
  return {
    name: form.name.trim(),
    code: form.code.trim(),
    description: form.description.trim() || null,
    address: form.address.trim() || null,
    city: form.city.trim() || null,
    state: form.state.trim() || null,
    phone: form.phone.trim() || null,
    email: form.email.trim() || null,
  };
}

function branchPayload(form) {
  return {
    name: form.name.trim(),
    code: form.code.trim(),
    address: form.address.trim() || null,
    city: form.city.trim() || null,
    state: form.state.trim() || null,
    phone: form.phone.trim() || null,
    email: form.email.trim() || null,
  };
}

export default function AdminHospitalsPage() {
  const [hospitals, setHospitals] = useState([]);
  const [loading, setLoading] = useState(true);
  const [listError, setListError] = useState('');
  const [listNotice, setListNotice] = useState('');
  const [busyId, setBusyId] = useState(null);

  const [hospitalForm, setHospitalForm] = useState(EMPTY_HOSPITAL);
  const [editingHospitalId, setEditingHospitalId] = useState(null);
  const [hospitalFieldErrors, setHospitalFieldErrors] = useState({});
  const [hospitalError, setHospitalError] = useState('');
  const [savingHospital, setSavingHospital] = useState(false);

  const [selectedHospitalId, setSelectedHospitalId] = useState(null);
  const [branches, setBranches] = useState([]);
  const [branchesLoading, setBranchesLoading] = useState(false);
  const [branchError, setBranchError] = useState('');
  const [branchNotice, setBranchNotice] = useState('');
  const [busyBranchId, setBusyBranchId] = useState(null);

  const [branchForm, setBranchForm] = useState(EMPTY_BRANCH);
  const [editingBranchId, setEditingBranchId] = useState(null);
  const [branchFieldErrors, setBranchFieldErrors] = useState({});
  const [savingBranch, setSavingBranch] = useState(false);

  const loadHospitals = useCallback(async () => {
    setLoading(true);
    try {
      setHospitals(await fetchHospitals());
    } catch (err) {
      setListError(getErrorMessage(err, 'Unable to load hospitals.'));
    } finally {
      setLoading(false);
    }
  }, []);

  const loadBranches = useCallback(async (hospitalId) => {
    if (!hospitalId) {
      setBranches([]);
      return;
    }
    setBranchesLoading(true);
    setBranchError('');
    try {
      setBranches(await fetchBranches(hospitalId));
    } catch (err) {
      setBranchError(getErrorMessage(err, 'Unable to load branches.'));
    } finally {
      setBranchesLoading(false);
    }
  }, []);

  useEffect(() => {
    loadHospitals();
  }, [loadHospitals]);

  useEffect(() => {
    loadBranches(selectedHospitalId);
  }, [selectedHospitalId, loadBranches]);

  const selectedHospital = hospitals.find((hospital) => hospital.id === selectedHospitalId) || null;

  // ---- hospital handlers ----

  const handleHospitalChange = (event) => {
    const { name, value } = event.target;
    setHospitalForm((current) => ({ ...current, [name]: value }));
  };

  const resetHospitalForm = () => {
    setHospitalForm(EMPTY_HOSPITAL);
    setEditingHospitalId(null);
    setHospitalFieldErrors({});
    setHospitalError('');
  };

  const startEditHospital = (hospital) => {
    setEditingHospitalId(hospital.id);
    setHospitalForm({
      name: hospital.name || '',
      code: hospital.code || '',
      description: hospital.description || '',
      address: hospital.address || '',
      city: hospital.city || '',
      state: hospital.state || '',
      phone: hospital.phone || '',
      email: hospital.email || '',
    });
    setHospitalFieldErrors({});
    setHospitalError('');
    setListNotice('');
  };

  const handleHospitalSubmit = async (event) => {
    event.preventDefault();
    setHospitalError('');
    setListNotice('');
    const errors = validateHospitalForm(hospitalForm);
    setHospitalFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    setSavingHospital(true);
    try {
      if (editingHospitalId) {
        const updated = await updateHospital(editingHospitalId, hospitalPayload(hospitalForm));
        setListNotice(`Hospital "${updated.name}" has been updated.`);
        resetHospitalForm();
        await loadHospitals();
      } else {
        const created = await createHospital(hospitalPayload(hospitalForm));
        setListNotice(`Hospital "${created.name}" has been created. Add its first branch below.`);
        resetHospitalForm();
        await loadHospitals();
        setSelectedHospitalId(created.id);
      }
    } catch (err) {
      setHospitalFieldErrors(getFieldErrors(err));
      setHospitalError(getErrorMessage(err, 'Unable to save the hospital.'));
    } finally {
      setSavingHospital(false);
    }
  };

  const handleHospitalToggle = async (hospital) => {
    setBusyId(hospital.id);
    setListError('');
    setListNotice('');
    try {
      const updated = await setHospitalEnabled(hospital.id, !hospital.enabled);
      setListNotice(`Hospital "${updated.name}" has been ${updated.enabled ? 'enabled' : 'disabled'}.`);
      await loadHospitals();
    } catch (err) {
      setListError(getErrorMessage(err, 'Unable to change the hospital status.'));
    } finally {
      setBusyId(null);
    }
  };

  // ---- branch handlers ----

  const handleBranchChange = (event) => {
    const { name, value } = event.target;
    setBranchForm((current) => ({ ...current, [name]: value }));
  };

  const resetBranchForm = () => {
    setBranchForm(EMPTY_BRANCH);
    setEditingBranchId(null);
    setBranchFieldErrors({});
  };

  const selectHospital = (hospitalId) => {
    setSelectedHospitalId(hospitalId);
    resetBranchForm();
    setBranchError('');
    setBranchNotice('');
  };

  const startEditBranch = (branch) => {
    setEditingBranchId(branch.id);
    setBranchForm({
      name: branch.name || '',
      code: branch.code || '',
      address: branch.address || '',
      city: branch.city || '',
      state: branch.state || '',
      phone: branch.phone || '',
      email: branch.email || '',
    });
    setBranchFieldErrors({});
    setBranchError('');
    setBranchNotice('');
  };

  const handleBranchSubmit = async (event) => {
    event.preventDefault();
    if (!selectedHospitalId) {
      return;
    }
    setBranchError('');
    setBranchNotice('');
    const errors = validateBranchForm(branchForm);
    setBranchFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    setSavingBranch(true);
    try {
      if (editingBranchId) {
        const updated = await updateBranch(editingBranchId, branchPayload(branchForm));
        setBranchNotice(`Branch "${updated.name}" has been updated.`);
        resetBranchForm();
      } else {
        const created = await createBranch(selectedHospitalId, branchPayload(branchForm));
        setBranchNotice(`Branch "${created.name}" has been created.`);
        resetBranchForm();
      }
      await loadBranches(selectedHospitalId);
      await loadHospitals();
    } catch (err) {
      setBranchFieldErrors(getFieldErrors(err));
      setBranchError(getErrorMessage(err, 'Unable to save the branch.'));
    } finally {
      setSavingBranch(false);
    }
  };

  const handleBranchToggle = async (branch) => {
    setBusyBranchId(branch.id);
    setBranchError('');
    setBranchNotice('');
    try {
      const updated = await setBranchEnabled(branch.id, !branch.enabled);
      setBranchNotice(`Branch "${updated.name}" has been ${updated.enabled ? 'enabled' : 'disabled'}.`);
      await loadBranches(selectedHospitalId);
    } catch (err) {
      setBranchError(getErrorMessage(err, 'Unable to change the branch status.'));
    } finally {
      setBusyBranchId(null);
    }
  };

  // ---- render helpers ----

  const hospitalErrorFor = (name) => (
    hospitalFieldErrors[name] ? (
      <p className="field__error" id={`hospital-${name}-error`}>{hospitalFieldErrors[name]}</p>
    ) : null
  );

  const hospitalInputProps = (name) => ({
    id: `hospital-${name}`,
    name,
    value: hospitalForm[name],
    onChange: handleHospitalChange,
    'aria-invalid': Boolean(hospitalFieldErrors[name]),
    'aria-describedby': hospitalFieldErrors[name] ? `hospital-${name}-error` : undefined,
  });

  const branchErrorFor = (name) => (
    branchFieldErrors[name] ? (
      <p className="field__error" id={`branch-${name}-error`}>{branchFieldErrors[name]}</p>
    ) : null
  );

  const branchInputProps = (name) => ({
    id: `branch-${name}`,
    name,
    value: branchForm[name],
    onChange: handleBranchChange,
    'aria-invalid': Boolean(branchFieldErrors[name]),
    'aria-describedby': branchFieldErrors[name] ? `branch-${name}-error` : undefined,
  });

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Administration</p>
        <h1>Hospitals &amp; Branches</h1>
        <p className="page-head__subtitle">
          Maintain the hospital network. Each hospital can run multiple branches, and each branch
          hosts its own departments and doctors. Disabled hospitals or branches disappear from the
          patient catalog immediately.
        </p>
      </header>

      <div className="card">
        <div className="card__header">
          <h2 className="card__title">{editingHospitalId ? 'Edit hospital' : 'Add hospital'}</h2>
          <p className="card__subtitle">
            Use a short uppercase code such as SUNRISE or RIVERSIDE. Codes are unique across the
            network.
          </p>
        </div>

        <Alert type="error">{hospitalError}</Alert>
        <Alert type="success">{listNotice}</Alert>

        <form className="form" onSubmit={handleHospitalSubmit} noValidate>
          <div className="form-grid">
            <div className="field">
              <label htmlFor="hospital-name">Hospital name</label>
              <input {...hospitalInputProps('name')} type="text" placeholder="e.g. Sunrise Multispeciality Hospital" />
              {hospitalErrorFor('name')}
            </div>
            <div className="field">
              <label htmlFor="hospital-code">Hospital code</label>
              <input {...hospitalInputProps('code')} type="text" autoComplete="off" placeholder="e.g. SUNRISE" />
              {hospitalErrorFor('code')}
            </div>
          </div>

          <div className="field">
            <label htmlFor="hospital-description">Description <span className="field__optional">(optional)</span></label>
            <textarea {...hospitalInputProps('description')} rows={2} placeholder="Short description shown to patients" />
            {hospitalErrorFor('description')}
          </div>

          <div className="form-grid form-grid--three">
            <div className="field">
              <label htmlFor="hospital-address">Address <span className="field__optional">(optional)</span></label>
              <input {...hospitalInputProps('address')} type="text" placeholder="Street address" />
              {hospitalErrorFor('address')}
            </div>
            <div className="field">
              <label htmlFor="hospital-city">City <span className="field__optional">(optional)</span></label>
              <input {...hospitalInputProps('city')} type="text" placeholder="Pune" />
              {hospitalErrorFor('city')}
            </div>
            <div className="field">
              <label htmlFor="hospital-state">State <span className="field__optional">(optional)</span></label>
              <input {...hospitalInputProps('state')} type="text" placeholder="Maharashtra" />
              {hospitalErrorFor('state')}
            </div>
          </div>

          <div className="form-grid">
            <div className="field">
              <label htmlFor="hospital-phone">Phone <span className="field__optional">(optional)</span></label>
              <input {...hospitalInputProps('phone')} type="tel" placeholder="020-4000 1234" />
              {hospitalErrorFor('phone')}
            </div>
            <div className="field">
              <label htmlFor="hospital-email">Email <span className="field__optional">(optional)</span></label>
              <input {...hospitalInputProps('email')} type="email" autoComplete="off" placeholder="contact@hospital.test" />
              {hospitalErrorFor('email')}
            </div>
          </div>

          <div className="form-actions">
            <button type="submit" className="btn btn--primary" disabled={savingHospital}>
              {savingHospital ? 'Saving…' : editingHospitalId ? 'Save changes' : 'Add hospital'}
            </button>
            {editingHospitalId && (
              <button type="button" className="btn btn--ghost" onClick={resetHospitalForm} disabled={savingHospital}>
                Cancel edit
              </button>
            )}
          </div>
        </form>
      </div>

      <div className="card">
        <div className="card__header">
          <h2 className="card__title">Hospitals</h2>
          <p className="card__subtitle">
            {loading ? 'Loading hospitals…' : `${hospitals.length} hospital${hospitals.length === 1 ? '' : 's'} in the network`}
          </p>
        </div>

        <Alert type="error">{listError}</Alert>

        {loading && (
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading hospitals…</span>
          </div>
        )}

        {!loading && hospitals.length === 0 && !listError && (
          <p className="empty-state">No hospitals yet. Add the first hospital using the form above.</p>
        )}

        {!loading && hospitals.length > 0 && (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Hospital</th>
                  <th scope="col">City</th>
                  <th scope="col">Branches</th>
                  <th scope="col">Status</th>
                  <th scope="col"><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                {hospitals.map((hospital) => {
                  const busy = busyId === hospital.id;
                  const isSelected = hospital.id === selectedHospitalId;
                  return (
                    <tr key={hospital.id}>
                      <td>
                        <span className="cell-strong">{hospital.name}</span>{' '}
                        <span className="code-inline">{hospital.code}</span>
                      </td>
                      <td>
                        {hospital.city || '—'}
                        {hospital.state ? `, ${hospital.state}` : ''}
                      </td>
                      <td>{hospital.branchCount}</td>
                      <td>
                        <span className={`pill ${hospital.enabled ? 'pill--ok' : 'pill--bad'}`}>
                          {hospital.enabled ? 'ACTIVE' : 'DISABLED'}
                        </span>
                      </td>
                      <td className="table-actions">
                        <div className="btn-row">
                          <button
                            type="button"
                            className={`btn btn--sm ${isSelected ? 'btn--primary' : 'btn--ghost'}`}
                            onClick={() => selectHospital(hospital.id)}
                          >
                            {isSelected ? 'Branches shown' : 'Manage branches'}
                          </button>
                          <button
                            type="button"
                            className="btn btn--ghost btn--sm"
                            onClick={() => startEditHospital(hospital)}
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            className={`btn btn--sm ${hospital.enabled ? 'btn--danger' : 'btn--ghost'}`}
                            onClick={() => handleHospitalToggle(hospital)}
                            disabled={busy}
                          >
                            {busy ? 'Saving…' : hospital.enabled ? 'Disable' : 'Enable'}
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

      <div className="card">
        <div className="card__header">
          <h2 className="card__title">
            {selectedHospital ? `Branches — ${selectedHospital.name}` : 'Branches'}
          </h2>
          <p className="card__subtitle">
            {selectedHospital
              ? 'Branch codes only need to be unique within this hospital.'
              : 'Select "Manage branches" on a hospital to view and maintain its branches.'}
          </p>
        </div>

        {!selectedHospital && (
          <p className="empty-state">No hospital selected yet.</p>
        )}

        {selectedHospital && (
          <>
            <Alert type="error">{branchError}</Alert>
            <Alert type="success">{branchNotice}</Alert>

            <form className="form subcard" onSubmit={handleBranchSubmit} noValidate>
              <h3 className="card__title card__title--sm">
                {editingBranchId ? 'Edit branch' : `Add branch to ${selectedHospital.name}`}
              </h3>
              <div className="form-grid">
                <div className="field">
                  <label htmlFor="branch-name">Branch name</label>
                  <input {...branchInputProps('name')} type="text" placeholder="e.g. Kothrud Main Branch" />
                  {branchErrorFor('name')}
                </div>
                <div className="field">
                  <label htmlFor="branch-code">Branch code</label>
                  <input {...branchInputProps('code')} type="text" autoComplete="off" placeholder="e.g. KOTHRUD" />
                  {branchErrorFor('code')}
                </div>
              </div>

              <div className="form-grid form-grid--three">
                <div className="field">
                  <label htmlFor="branch-address">Address <span className="field__optional">(optional)</span></label>
                  <input {...branchInputProps('address')} type="text" placeholder="Street address" />
                  {branchErrorFor('address')}
                </div>
                <div className="field">
                  <label htmlFor="branch-city">City <span className="field__optional">(optional)</span></label>
                  <input {...branchInputProps('city')} type="text" placeholder="Pune" />
                  {branchErrorFor('city')}
                </div>
                <div className="field">
                  <label htmlFor="branch-state">State <span className="field__optional">(optional)</span></label>
                  <input {...branchInputProps('state')} type="text" placeholder="Maharashtra" />
                  {branchErrorFor('state')}
                </div>
              </div>

              <div className="form-grid">
                <div className="field">
                  <label htmlFor="branch-phone">Phone <span className="field__optional">(optional)</span></label>
                  <input {...branchInputProps('phone')} type="tel" placeholder="020-4000 1234" />
                  {branchErrorFor('phone')}
                </div>
                <div className="field">
                  <label htmlFor="branch-email">Email <span className="field__optional">(optional)</span></label>
                  <input {...branchInputProps('email')} type="email" autoComplete="off" placeholder="branch@hospital.test" />
                  {branchErrorFor('email')}
                </div>
              </div>

              <div className="form-actions">
                <button type="submit" className="btn btn--primary" disabled={savingBranch}>
                  {savingBranch ? 'Saving…' : editingBranchId ? 'Save changes' : 'Add branch'}
                </button>
                {editingBranchId && (
                  <button type="button" className="btn btn--ghost" onClick={resetBranchForm} disabled={savingBranch}>
                    Cancel edit
                  </button>
                )}
              </div>
            </form>

            {branchesLoading && (
              <div className="loading-row" role="status">
                <span className="spinner" aria-hidden="true" />
                <span>Loading branches…</span>
              </div>
            )}

            {!branchesLoading && branches.length === 0 && !branchError && (
              <p className="empty-state">This hospital has no branches yet.</p>
            )}

            {!branchesLoading && branches.length > 0 && (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th scope="col">Branch</th>
                      <th scope="col">City</th>
                      <th scope="col">Departments</th>
                      <th scope="col">Status</th>
                      <th scope="col"><span className="sr-only">Actions</span></th>
                    </tr>
                  </thead>
                  <tbody>
                    {branches.map((branch) => {
                      const busy = busyBranchId === branch.id;
                      return (
                        <tr key={branch.id}>
                          <td>
                            <span className="cell-strong">{branch.name}</span>{' '}
                            <span className="code-inline">{branch.code}</span>
                          </td>
                          <td>{branch.city || '—'}</td>
                          <td>{branch.departmentCount}</td>
                          <td>
                            <span className={`pill ${branch.enabled ? 'pill--ok' : 'pill--bad'}`}>
                              {branch.enabled ? 'ACTIVE' : 'DISABLED'}
                            </span>
                          </td>
                          <td className="table-actions">
                            <div className="btn-row">
                              <button
                                type="button"
                                className="btn btn--ghost btn--sm"
                                onClick={() => startEditBranch(branch)}
                              >
                                Edit
                              </button>
                              <button
                                type="button"
                                className={`btn btn--sm ${branch.enabled ? 'btn--danger' : 'btn--ghost'}`}
                                onClick={() => handleBranchToggle(branch)}
                                disabled={busy}
                              >
                                {busy ? 'Saving…' : branch.enabled ? 'Disable' : 'Enable'}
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
          </>
        )}
      </div>
    </section>
  );
}
