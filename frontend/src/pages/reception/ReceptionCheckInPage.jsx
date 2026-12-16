import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import { lookupPatients } from '../../services/appointmentService.js';
import {
  fetchCatalogBranches,
  fetchCatalogDepartments,
  fetchCatalogDoctors,
  fetchCatalogHospitals,
} from '../../services/catalogService.js';
import {
  checkInByQr,
  checkInManually,
  fetchReceptionTokenDetail,
  fetchReceptionTokens,
  issueWalkInToken,
} from '../../services/tokenService.js';
import { getErrorMessage } from '../../utils/apiError.js';
import {
  formatDateLong,
  formatDateTime,
  formatTime,
  todayIso,
} from '../../utils/format.js';
import {
  TOKEN_SOURCE_OPTIONS,
  TOKEN_STATUS_OPTIONS,
  checkInMethodLabel,
  qrAvailabilityMessage,
  tokenSourceLabel,
  tokenStatusLabel,
  tokenStatusPillClass,
} from '../../utils/tokenDisplay.js';

const PAGE_SIZE = 15;

export default function ReceptionCheckInPage() {
  const today = todayIso();

  // ---- QR check-in state ----
  const [qrPayload, setQrPayload] = useState('');
  const [qrBusy, setQrBusy] = useState(false);
  const [qrError, setQrError] = useState('');
  const [qrResult, setQrResult] = useState(null);

  // ---- Walk-in token state ----
  const [lookupQuery, setLookupQuery] = useState('');
  const [lookupResults, setLookupResults] = useState([]);
  const [lookupTotal, setLookupTotal] = useState(0);
  const [lookupLoading, setLookupLoading] = useState(false);
  const [lookupError, setLookupError] = useState('');
  const [lookupPerformed, setLookupPerformed] = useState(false);
  const [selectedPatient, setSelectedPatient] = useState(null);

  const [hospitals, setHospitals] = useState([]);
  const [hospitalsLoading, setHospitalsLoading] = useState(true);
  const [hospitalId, setHospitalId] = useState('');
  const [branches, setBranches] = useState([]);
  const [branchesLoading, setBranchesLoading] = useState(false);
  const [branchId, setBranchId] = useState('');
  const [departments, setDepartments] = useState([]);
  const [departmentsLoading, setDepartmentsLoading] = useState(false);
  const [departmentId, setDepartmentId] = useState('');
  const [doctors, setDoctors] = useState([]);
  const [doctorsLoading, setDoctorsLoading] = useState(false);
  const [doctorId, setDoctorId] = useState('');
  const [catalogError, setCatalogError] = useState('');

  const [walkInBusy, setWalkInBusy] = useState(false);
  const [walkInError, setWalkInError] = useState('');
  const [walkInResult, setWalkInResult] = useState(null);

  // ---- Token list state ----
  const [date, setDate] = useState(today);
  const [status, setStatus] = useState('');
  const [source, setSource] = useState('');
  const [queryInput, setQueryInput] = useState('');
  const [appliedQuery, setAppliedQuery] = useState('');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [notice, setNotice] = useState('');
  const [actionError, setActionError] = useState('');
  const [panel, setPanel] = useState(null);
  const [panelDetail, setPanelDetail] = useState(null);
  const [panelDetailLoading, setPanelDetailLoading] = useState(false);
  const [panelDetailError, setPanelDetailError] = useState('');
  const [panelBusy, setPanelBusy] = useState(false);
  const [panelError, setPanelError] = useState('');

  const loadTokens = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await fetchReceptionTokens({
        date,
        status,
        source,
        query: appliedQuery,
        page,
        size: PAGE_SIZE,
      });
      if (data.content.length === 0 && page > 0) {
        setPage(data.totalPages > 0 ? Math.min(page - 1, data.totalPages - 1) : 0);
        return;
      }
      setPageData(data);
    } catch (err) {
      setError(getErrorMessage(err, 'Unable to load tokens.'));
    } finally {
      setLoading(false);
    }
  }, [date, status, source, appliedQuery, page]);

  useEffect(() => {
    loadTokens();
  }, [loadTokens]);

  // ---- Catalog cascade for doctor selection ----
  useEffect(() => {
    let cancelled = false;
    (async () => {
      setHospitalsLoading(true);
      setCatalogError('');
      try {
        const data = await fetchCatalogHospitals();
        if (!cancelled) {
          setHospitals(data);
          if (data.length === 1) {
            setHospitalId(String(data[0].id));
          }
        }
      } catch (err) {
        if (!cancelled) {
          setCatalogError(getErrorMessage(err, 'Unable to load hospitals.'));
        }
      } finally {
        if (!cancelled) {
          setHospitalsLoading(false);
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!hospitalId) {
      setBranches([]);
      return undefined;
    }
    let cancelled = false;
    (async () => {
      setBranchesLoading(true);
      try {
        const data = await fetchCatalogBranches(hospitalId);
        if (!cancelled) {
          setBranches(data);
          if (data.length === 1) {
            setBranchId(String(data[0].id));
          }
        }
      } catch (err) {
        if (!cancelled) {
          setBranches([]);
          setCatalogError(getErrorMessage(err, 'Unable to load branches.'));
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
  }, [hospitalId]);

  useEffect(() => {
    if (!branchId) {
      setDepartments([]);
      return undefined;
    }
    let cancelled = false;
    (async () => {
      setDepartmentsLoading(true);
      try {
        const data = await fetchCatalogDepartments(branchId);
        if (!cancelled) {
          setDepartments(data);
          if (data.length === 1) {
            setDepartmentId(String(data[0].id));
          }
        }
      } catch (err) {
        if (!cancelled) {
          setDepartments([]);
          setCatalogError(getErrorMessage(err, 'Unable to load departments.'));
        }
      } finally {
        if (!cancelled) {
          setDepartmentsLoading(false);
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [branchId]);

  useEffect(() => {
    if (!departmentId) {
      setDoctors([]);
      return undefined;
    }
    let cancelled = false;
    (async () => {
      setDoctorsLoading(true);
      try {
        const data = await fetchCatalogDoctors(departmentId);
        if (!cancelled) {
          setDoctors(data);
        }
      } catch (err) {
        if (!cancelled) {
          setDoctors([]);
          setCatalogError(getErrorMessage(err, 'Unable to load doctors.'));
        }
      } finally {
        if (!cancelled) {
          setDoctorsLoading(false);
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [departmentId]);

  const handleHospitalChange = (event) => {
    setHospitalId(event.target.value);
    setBranches([]);
    setBranchId('');
    setDepartments([]);
    setDepartmentId('');
    setDoctors([]);
    setDoctorId('');
  };

  const handleBranchChange = (event) => {
    setBranchId(event.target.value);
    setDepartments([]);
    setDepartmentId('');
    setDoctors([]);
    setDoctorId('');
  };

  const handleDepartmentChange = (event) => {
    setDepartmentId(event.target.value);
    setDoctors([]);
    setDoctorId('');
  };

  // ---- Patient lookup ----
  const handleLookup = async (event) => {
    if (event && typeof event.preventDefault === 'function') {
      event.preventDefault();
    }
    setLookupLoading(true);
    setLookupError('');
    try {
      const data = await lookupPatients({ query: lookupQuery.trim(), page: 0, size: 5 });
      setLookupResults(data.content);
      setLookupTotal(data.totalElements);
      setLookupPerformed(true);
    } catch (err) {
      setLookupResults([]);
      setLookupTotal(0);
      setLookupError(getErrorMessage(err, 'Unable to search patients.'));
    } finally {
      setLookupLoading(false);
    }
  };

  const selectPatient = (patient) => {
    setSelectedPatient(patient);
    setWalkInError('');
  };

  // ---- QR check-in submit ----
  const handleQrSubmit = async (event) => {
    event.preventDefault();
    setQrError('');
    setQrResult(null);
    const payload = qrPayload.trim();
    if (!payload) {
      setQrError('Scan or paste the QR payload first.');
      return;
    }
    setQrBusy(true);
    try {
      const result = await checkInByQr(payload);
      setQrResult(result);
      setQrPayload('');
      await loadTokens();
    } catch (err) {
      setQrError(getErrorMessage(err, 'Unable to verify this QR code.'));
    } finally {
      setQrBusy(false);
    }
  };

  // ---- Walk-in submit ----
  const handleWalkIn = async (event) => {
    event.preventDefault();
    setWalkInError('');
    setWalkInResult(null);
    if (!selectedPatient) {
      setWalkInError('Search and select the patient first.');
      return;
    }
    if (!doctorId) {
      setWalkInError('Choose the doctor for this walk-in token.');
      return;
    }
    setWalkInBusy(true);
    try {
      const result = await issueWalkInToken({
        patientId: selectedPatient.patientId,
        doctorId: Number(doctorId),
      });
      setWalkInResult(result);
      setSelectedPatient(null);
      setLookupResults([]);
      setLookupPerformed(false);
      setLookupQuery('');
      setDoctorId('');
      await loadTokens();
    } catch (err) {
      setWalkInError(getErrorMessage(err, 'Unable to issue a walk-in token.'));
    } finally {
      setWalkInBusy(false);
    }
  };

  // ---- List filters ----
  const handleFilterSubmit = (event) => {
    event.preventDefault();
    setAppliedQuery(queryInput.trim());
    setPage(0);
    setPanel(null);
    setNotice('');
    setActionError('');
  };

  const handleResetFilters = () => {
    setDate('');
    setStatus('');
    setSource('');
    setQueryInput('');
    setAppliedQuery('');
    setPage(0);
    setPanel(null);
    setNotice('');
    setActionError('');
  };

  // ---- Row actions ----
  const openManualPanel = (token) => {
    setNotice('');
    setActionError('');
    setPanelError('');
    setPanelDetail(null);
    setPanelDetailError('');
    setPanel({ type: 'manual', token });
  };

  const openDetailPanel = async (token) => {
    setNotice('');
    setActionError('');
    setPanelError('');
    setPanelDetail(null);
    setPanelDetailError('');
    setPanel({ type: 'detail', token });
    setPanelDetailLoading(true);
    try {
      setPanelDetail(await fetchReceptionTokenDetail(token.id));
    } catch (err) {
      setPanelDetailError(getErrorMessage(err, 'Unable to load this token.'));
    } finally {
      setPanelDetailLoading(false);
    }
  };

  const closePanel = () => {
    setPanel(null);
    setPanelDetail(null);
    setPanelDetailError('');
    setPanelError('');
  };

  const confirmManualCheckIn = async (token) => {
    setPanelError('');
    setActionError('');
    setPanelBusy(true);
    try {
      const result = await checkInManually(token.id);
      setNotice(result.message || `Token ${token.tokenNumber} checked in manually.`);
      closePanel();
      await loadTokens();
    } catch (err) {
      setPanelError(getErrorMessage(err, 'Unable to check in this token.'));
    } finally {
      setPanelBusy(false);
    }
  };

  const tokens = pageData?.content || [];
  const filtersActive = Boolean(date !== today || status || source || queryInput || appliedQuery);
  const detailToken = panelDetail?.token || (panel?.type === 'detail' ? panel.token : null);

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Reception</p>
        <h1>Check-in &amp; Tokens</h1>
        <p className="page-head__subtitle">
          Verify a patient&rsquo;s digital token QR to check them in, issue same-day tokens for
          walk-in patients, and review every token in the queue.
        </p>
      </header>

      <div className="checkin-grid">
        {/* ---- QR check-in ---- */}
        <div className="card">
          <div className="card__header">
            <h2 className="card__title">Verify QR check-in</h2>
            <p className="card__subtitle">
              Scan the patient&rsquo;s token QR with the scanner, or paste the QR payload text, then
              verify. Each QR is accepted only once.
            </p>
          </div>

          <Alert type="error">{qrError}</Alert>

          <form className="form" onSubmit={handleQrSubmit} noValidate>
            <div className="field">
              <label htmlFor="qr-payload">QR payload</label>
              <input
                id="qr-payload"
                type="text"
                value={qrPayload}
                onChange={(event) => setQrPayload(event.target.value)}
                placeholder="MQ1.…"
                autoComplete="off"
                spellCheck="false"
                maxLength={512}
                disabled={qrBusy}
              />
              <p className="field__hint">
                The payload starts with MQ1 and contains the signed token reference. It is shown on
                the patient&rsquo;s My Tokens page.
              </p>
            </div>
            <div className="form-actions">
              <button
                type="submit"
                className="btn btn--primary"
                disabled={qrBusy || !qrPayload.trim()}
              >
                {qrBusy ? 'Verifying…' : 'Verify QR and check in'}
              </button>
              {qrPayload && !qrBusy && (
                <button
                  type="button"
                  className="btn btn--ghost"
                  onClick={() => {
                    setQrPayload('');
                    setQrError('');
                  }}
                >
                  Clear
                </button>
              )}
            </div>
          </form>

          {qrResult && (
            <div className="checkin-result" role="status">
              <p className="checkin-result__title">{qrResult.message}</p>
              <dl className="detail-list detail-list--grid">
                <div><dt>Token</dt><dd><strong>{qrResult.token.tokenNumber}</strong></dd></div>
                <div><dt>Patient</dt><dd>{qrResult.token.patientName}</dd></div>
                <div>
                  <dt>Doctor</dt>
                  <dd>{qrResult.token.doctorName} · {qrResult.token.departmentName}</dd>
                </div>
                <div>
                  <dt>Location</dt>
                  <dd>{qrResult.token.branchName}, {qrResult.token.hospitalName}</dd>
                </div>
                <div><dt>Method</dt><dd>{checkInMethodLabel(qrResult.method)}</dd></div>
                <div><dt>Checked in at</dt><dd>{formatDateTime(qrResult.checkedInAt)}</dd></div>
                <div><dt>Recorded by</dt><dd>{qrResult.checkedInByName || 'Self-service kiosk'}</dd></div>
                <div><dt>Token status</dt><dd>{tokenStatusLabel(qrResult.token.status)}</dd></div>
              </dl>
            </div>
          )}
        </div>

        {/* ---- Walk-in token ---- */}
        <div className="card">
          <div className="card__header">
            <h2 className="card__title">Issue walk-in token</h2>
            <p className="card__subtitle">
              For patients without an appointment today. The token is issued and checked in
              immediately, subject to the doctor&rsquo;s schedule and daily token limit.
            </p>
          </div>

          <Alert type="error">{walkInError}</Alert>
          <Alert type="error">{catalogError}</Alert>

          {walkInResult && (
            <div className="checkin-result" role="status">
              <div className="token-pass__head">
                <div>
                  <p className="token-pass__label">Walk-in token issued &amp; checked in</p>
                  <p className="token-pass__number">{walkInResult.token.tokenNumber}</p>
                </div>
                <span className="pill pill--ok">CHECKED IN</span>
              </div>
              <dl className="detail-list detail-list--grid">
                <div><dt>Patient</dt><dd>{walkInResult.token.patientName}</dd></div>
                <div><dt>Date</dt><dd>{formatDateLong(walkInResult.token.tokenDate)}</dd></div>
                <div>
                  <dt>Doctor</dt>
                  <dd>{walkInResult.token.doctorName} · {walkInResult.token.departmentName}</dd>
                </div>
                <div>
                  <dt>Location</dt>
                  <dd>{walkInResult.token.branchName}, {walkInResult.token.hospitalName}</dd>
                </div>
                <div><dt>Source</dt><dd>{tokenSourceLabel(walkInResult.token.source)}</dd></div>
                <div><dt>Checked in at</dt><dd>{formatDateTime(walkInResult.token.checkedInAt)}</dd></div>
              </dl>
              <p className="field__hint">
                Walk-in tokens have no patient QR code. The patient waits until this token number
                is called.
              </p>
              <div className="btn-row">
                <button
                  type="button"
                  className="btn btn--ghost btn--sm"
                  onClick={() => setWalkInResult(null)}
                >
                  Dismiss
                </button>
              </div>
            </div>
          )}

          <form className="form" onSubmit={handleWalkIn} noValidate>
            <div className="subcard">
              <h3 className="card__title card__title--sm">1. Patient</h3>

              {selectedPatient ? (
                <div className="patient-chip">
                  <div>
                    <strong>{selectedPatient.fullName}</strong>
                    <div className="muted cell-sub">
                      {selectedPatient.email}
                      {selectedPatient.phone ? ` · ${selectedPatient.phone}` : ''}
                    </div>
                  </div>
                  <button
                    type="button"
                    className="btn btn--ghost btn--sm"
                    onClick={() => setSelectedPatient(null)}
                    disabled={walkInBusy}
                  >
                    Change patient
                  </button>
                </div>
              ) : (
                <>
                  <div className="filters filters--wide">
                    <div className="field field--inline">
                      <label htmlFor="walkin-patient-lookup">Patient name, email or phone</label>
                      <input
                        id="walkin-patient-lookup"
                        type="search"
                        value={lookupQuery}
                        onChange={(event) => setLookupQuery(event.target.value)}
                        onKeyDown={(event) => {
                          if (event.key === 'Enter') {
                            event.preventDefault();
                            handleLookup();
                          }
                        }}
                        placeholder="e.g. Rohan Shah or rohan.shah@example.com"
                      />
                    </div>
                    <div className="filters__actions">
                      <button
                        type="button"
                        className="btn btn--primary btn--sm"
                        onClick={() => handleLookup()}
                        disabled={lookupLoading}
                      >
                        {lookupLoading ? 'Searching…' : 'Search patients'}
                      </button>
                    </div>
                  </div>

                  <Alert type="error">{lookupError}</Alert>

                  {lookupPerformed && !lookupLoading && !lookupError && lookupResults.length === 0 && (
                    <p className="empty-state">
                      No active patient accounts match &ldquo;{lookupQuery.trim() || 'all'}&rdquo;.
                    </p>
                  )}

                  {lookupResults.length > 0 && (
                    <div className="lookup-list">
                      <p className="field__hint">
                        Showing {lookupResults.length} of {lookupTotal} matching patient
                        {lookupTotal === 1 ? '' : 's'} — select the correct person.
                      </p>
                      {lookupResults.map((patient) => (
                        <button
                          key={patient.patientId}
                          type="button"
                          className="lookup-item"
                          onClick={() => selectPatient(patient)}
                        >
                          <span className="lookup-item__name">{patient.fullName}</span>
                          <span className="muted cell-sub">
                            {patient.email}
                            {patient.phone ? ` · ${patient.phone}` : ''}
                          </span>
                        </button>
                      ))}
                    </div>
                  )}
                </>
              )}
            </div>

            <div className="subcard">
              <h3 className="card__title card__title--sm">2. Doctor</h3>
              <div className="form-grid form-grid--three">
                <div className="field">
                  <label htmlFor="walkin-hospital">Hospital</label>
                  <select
                    id="walkin-hospital"
                    value={hospitalId}
                    onChange={handleHospitalChange}
                    disabled={hospitalsLoading || walkInBusy}
                  >
                    <option value="">
                      {hospitalsLoading ? 'Loading hospitals…' : 'Choose a hospital…'}
                    </option>
                    {hospitals.map((hospital) => (
                      <option key={hospital.id} value={hospital.id}>
                        {hospital.name} ({hospital.code})
                      </option>
                    ))}
                  </select>
                </div>
                <div className="field">
                  <label htmlFor="walkin-branch">Branch</label>
                  <select
                    id="walkin-branch"
                    value={branchId}
                    onChange={handleBranchChange}
                    disabled={!hospitalId || branchesLoading || walkInBusy}
                  >
                    <option value="">
                      {!hospitalId
                        ? 'Choose a hospital first'
                        : branchesLoading
                          ? 'Loading branches…'
                          : 'Choose a branch…'}
                    </option>
                    {branches.map((branch) => (
                      <option key={branch.id} value={branch.id}>
                        {branch.name} ({branch.code})
                      </option>
                    ))}
                  </select>
                </div>
                <div className="field">
                  <label htmlFor="walkin-department">Department</label>
                  <select
                    id="walkin-department"
                    value={departmentId}
                    onChange={handleDepartmentChange}
                    disabled={!branchId || departmentsLoading || walkInBusy}
                  >
                    <option value="">
                      {!branchId
                        ? 'Choose a branch first'
                        : departmentsLoading
                          ? 'Loading departments…'
                          : 'Choose a department…'}
                    </option>
                    {departments.map((department) => (
                      <option key={department.id} value={department.id}>
                        {department.name} ({department.code})
                      </option>
                    ))}
                  </select>
                </div>
              </div>

              <div className="field">
                <label htmlFor="walkin-doctor">Doctor</label>
                <select
                  id="walkin-doctor"
                  value={doctorId}
                  onChange={(event) => {
                    setDoctorId(event.target.value);
                    setWalkInError('');
                  }}
                  disabled={!departmentId || doctorsLoading || walkInBusy}
                >
                  <option value="">
                    {!departmentId
                      ? 'Choose a department first'
                      : doctorsLoading
                        ? 'Loading doctors…'
                        : doctors.length === 0
                          ? 'No doctors available in this department'
                          : 'Choose a doctor…'}
                  </option>
                  {doctors.map((doctor) => (
                    <option key={doctor.id} value={doctor.id}>
                      {doctor.fullName} — {doctor.specialization}
                    </option>
                  ))}
                </select>
                <p className="field__hint">
                  The token is issued for today. If the doctor has no consultation hours today or
                  has reached the daily token limit, a message explains why it was not issued.
                </p>
              </div>

              <div className="form-actions">
                <button
                  type="submit"
                  className="btn btn--primary"
                  disabled={walkInBusy || !selectedPatient || !doctorId}
                >
                  {walkInBusy
                    ? 'Issuing token…'
                    : selectedPatient
                      ? `Issue walk-in token for ${selectedPatient.fullName}`
                      : 'Issue walk-in token'}
                </button>
              </div>
            </div>
          </form>
        </div>
      </div>

      {/* ---- Token list ---- */}
      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">Token register</h2>
            <p className="card__subtitle">
              {pageData
                ? `${pageData.totalElements} token${pageData.totalElements === 1 ? '' : 's'} match the current filters`
                : 'Loading tokens'}
            </p>
          </div>
        </div>

        <form className="filters filters--wide" onSubmit={handleFilterSubmit}>
          <div className="field field--inline">
            <label htmlFor="token-filter-query">Search</label>
            <input
              id="token-filter-query"
              type="search"
              value={queryInput}
              onChange={(event) => setQueryInput(event.target.value)}
              placeholder="Patient, doctor, phone or token number"
            />
          </div>
          <div className="field field--inline">
            <label htmlFor="token-filter-date">Date</label>
            <input
              id="token-filter-date"
              type="date"
              value={date}
              onChange={(event) => {
                setDate(event.target.value);
                setPage(0);
                setPanel(null);
              }}
            />
          </div>
          <div className="field field--inline">
            <label htmlFor="token-filter-status">Status</label>
            <select
              id="token-filter-status"
              value={status}
              onChange={(event) => {
                setStatus(event.target.value);
                setPage(0);
                setPanel(null);
              }}
            >
              <option value="">All statuses</option>
              {TOKEN_STATUS_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>{option.label}</option>
              ))}
            </select>
          </div>
          <div className="field field--inline">
            <label htmlFor="token-filter-source">Source</label>
            <select
              id="token-filter-source"
              value={source}
              onChange={(event) => {
                setSource(event.target.value);
                setPage(0);
                setPanel(null);
              }}
            >
              <option value="">All sources</option>
              {TOKEN_SOURCE_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>{option.label}</option>
              ))}
            </select>
          </div>
          <div className="filters__actions">
            <button type="submit" className="btn btn--primary btn--sm">Filter</button>
            <button
              type="button"
              className="btn btn--ghost btn--sm"
              onClick={handleResetFilters}
              disabled={!filtersActive}
            >
              Reset
            </button>
          </div>
        </form>

        <Alert type="success">{notice}</Alert>
        <Alert type="error">{actionError}</Alert>

        {panel && (
          <div className="subcard action-panel">
            {panel.type === 'manual' && (
              <>
                <div className="card__header card__header--row">
                  <div>
                    <h3 className="card__title card__title--sm">Check in token manually</h3>
                    <p className="card__subtitle">
                      {panel.token.patientName} · {panel.token.tokenNumber} with{' '}
                      {panel.token.doctorName} on {formatDateLong(panel.token.tokenDate)}
                    </p>
                  </div>
                  <button
                    type="button"
                    className="btn btn--ghost btn--sm"
                    onClick={closePanel}
                    disabled={panelBusy}
                  >
                    Close
                  </button>
                </div>
                <Alert type="error">{panelError}</Alert>
                <p className="card__text">
                  Use this when the patient cannot present a QR code. Check-in is recorded against
                  your reception account and the token moves to <strong>Checked in</strong>. This
                  cannot be undone.
                </p>
                <div className="btn-row">
                  <button
                    type="button"
                    className="btn btn--primary btn--sm"
                    onClick={() => confirmManualCheckIn(panel.token)}
                    disabled={panelBusy}
                  >
                    {panelBusy ? 'Checking in…' : `Confirm check-in for ${panel.token.tokenNumber}`}
                  </button>
                  <button
                    type="button"
                    className="btn btn--ghost btn--sm"
                    onClick={closePanel}
                    disabled={panelBusy}
                  >
                    Cancel
                  </button>
                </div>
              </>
            )}

            {panel.type === 'detail' && (
              <>
                <div className="card__header card__header--row">
                  <div>
                    <h3 className="card__title card__title--sm">
                      Token {panel.token.tokenNumber}
                    </h3>
                    <p className="card__subtitle">
                      {panel.token.patientName} with {panel.token.doctorName} ·{' '}
                      {formatDateLong(panel.token.tokenDate)}
                    </p>
                  </div>
                  <button type="button" className="btn btn--ghost btn--sm" onClick={closePanel}>
                    Close
                  </button>
                </div>

                {panelDetailLoading && (
                  <div className="loading-row" role="status">
                    <span className="spinner" aria-hidden="true" />
                    <span>Loading token…</span>
                  </div>
                )}

                {!panelDetailLoading && panelDetailError && (
                  <Alert type="error">{panelDetailError}</Alert>
                )}

                {!panelDetailLoading && !panelDetailError && detailToken && (
                  <div className="checkin-detail">
                    <div className="checkin-detail__qr">
                      {panelDetail?.qrImageDataUrl ? (
                        <>
                          <img
                            className="qr-image"
                            src={panelDetail.qrImageDataUrl}
                            alt={`QR code for token ${detailToken.tokenNumber}`}
                          />
                          <details className="qr-payload-wrap">
                            <summary>Show QR text payload</summary>
                            <code className="qr-payload">{panelDetail.qrPayload}</code>
                          </details>
                        </>
                      ) : (
                        <p className="qr-unavailable">
                          {qrAvailabilityMessage(detailToken.status)}
                        </p>
                      )}
                    </div>
                    <dl className="detail-list detail-list--grid">
                      <div><dt>Status</dt><dd>{tokenStatusLabel(detailToken.status)}</dd></div>
                      <div><dt>Source</dt><dd>{tokenSourceLabel(detailToken.source)}</dd></div>
                      <div><dt>Patient</dt><dd>{detailToken.patientName}</dd></div>
                      <div>
                        <dt>Phone</dt>
                        <dd>{detailToken.patientPhone || 'No phone on file'}</dd>
                      </div>
                      <div>
                        <dt>Appointment slot</dt>
                        <dd>
                          {detailToken.appointmentId
                            ? `${formatTime(detailToken.appointmentStartTime)} – ${formatTime(detailToken.appointmentEndTime)}`
                            : 'Walk-in (no appointment)'}
                        </dd>
                      </div>
                      <div>
                        <dt>Doctor</dt>
                        <dd>{detailToken.doctorName} · {detailToken.doctorSpecialization}</dd>
                      </div>
                      <div>
                        <dt>Location</dt>
                        <dd>
                          {detailToken.departmentName}, {detailToken.branchName},{' '}
                          {detailToken.hospitalName}
                        </dd>
                      </div>
                      <div>
                        <dt>Checked in at</dt>
                        <dd>{detailToken.checkedInAt ? formatDateTime(detailToken.checkedInAt) : 'Not yet'}</dd>
                      </div>
                      {detailToken.closedAt && (
                        <div>
                          <dt>Closed at</dt>
                          <dd>{formatDateTime(detailToken.closedAt)}</dd>
                        </div>
                      )}
                      {detailToken.closeReason && (
                        <div>
                          <dt>Close reason</dt>
                          <dd>{detailToken.closeReason}</dd>
                        </div>
                      )}
                    </dl>

                    {panelDetail?.checkIn && (
                      <div className="subcard">
                        <h4 className="card__title card__title--sm">Check-in record</h4>
                        <dl className="detail-list detail-list--grid">
                          <div>
                            <dt>Method</dt>
                            <dd>{checkInMethodLabel(panelDetail.checkIn.method)}</dd>
                          </div>
                          <div>
                            <dt>Time</dt>
                            <dd>{formatDateTime(panelDetail.checkIn.checkedInAt)}</dd>
                          </div>
                          <div>
                            <dt>Recorded by</dt>
                            <dd>{panelDetail.checkIn.checkedInByName || 'Self-service kiosk'}</dd>
                          </div>
                        </dl>
                      </div>
                    )}
                  </div>
                )}
              </>
            )}
          </div>
        )}

        {loading && (
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading tokens…</span>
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
            No tokens match these filters. Reset the filters or choose another date.
          </p>
        )}

        {!loading && !error && tokens.length > 0 && (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Token</th>
                  <th scope="col">Patient</th>
                  <th scope="col">Doctor</th>
                  <th scope="col">Status</th>
                  <th scope="col">Check-in</th>
                  <th scope="col"><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                {tokens.map((token) => {
                  const isToday = token.tokenDate === today;
                  const canManualCheckIn = token.status === 'WAITING' && isToday;
                  const panelActive = panel?.token.id === token.id;

                  return (
                    <tr
                      key={token.id}
                      className={panelActive ? 'row--selected' : undefined}
                    >
                      <td className="cell-nowrap">
                        <span className="token-number-badge">{token.tokenNumber}</span>
                        <div className="muted cell-sub">{formatDateLong(token.tokenDate)}</div>
                        <div className="muted cell-sub">{tokenSourceLabel(token.source)}</div>
                      </td>
                      <td>
                        <span className="cell-strong">{token.patientName}</span>
                        <div className="muted cell-sub">
                          {token.patientPhone || 'No phone on file'}
                        </div>
                      </td>
                      <td>
                        {token.doctorName}
                        <div className="muted cell-sub">
                          {token.doctorSpecialization} · {token.departmentName}
                        </div>
                        <div className="muted cell-sub">
                          {token.branchName} · {token.hospitalName}
                        </div>
                        {token.appointmentId && (
                          <div className="muted cell-sub">
                            Appointment {formatTime(token.appointmentStartTime)} –{' '}
                            {formatTime(token.appointmentEndTime)}
                          </div>
                        )}
                      </td>
                      <td>
                        <span className={`pill ${tokenStatusPillClass(token.status)}`}>
                          {tokenStatusLabel(token.status).toUpperCase()}
                        </span>
                        {token.closeReason && (
                          <div className="muted cell-sub">{token.closeReason}</div>
                        )}
                      </td>
                      <td>
                        {token.checkedInAt ? (
                          <>
                            <span className="cell-strong">{formatDateTime(token.checkedInAt)}</span>
                          </>
                        ) : (
                          <span className="muted">Not checked in</span>
                        )}
                      </td>
                      <td className="table-actions">
                        <div className="btn-row">
                          {canManualCheckIn && (
                            <button
                              type="button"
                              className="btn btn--primary btn--sm"
                              onClick={() => openManualPanel(token)}
                              disabled={panelBusy && panelActive}
                            >
                              Check in
                            </button>
                          )}
                          <button
                            type="button"
                            className="btn btn--ghost btn--sm"
                            onClick={() => openDetailPanel(token)}
                            disabled={panelDetailLoading && panelActive}
                          >
                            Details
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
                onClick={() => {
                  setPage(page - 1);
                  setPanel(null);
                }}
              >
                Previous
              </button>
              <button
                type="button"
                className="btn btn--ghost btn--sm"
                disabled={pageData.last || loading}
                onClick={() => {
                  setPage(page + 1);
                  setPanel(null);
                }}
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
