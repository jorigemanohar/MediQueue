import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import SlotPicker from '../../components/SlotPicker.jsx';
import {
  bookForPatient,
  cancelReceptionAppointment,
  fetchReceptionAppointments,
  lookupPatients,
  rescheduleReceptionAppointment,
  updateReceptionAppointmentStatus,
} from '../../services/appointmentService.js';
import {
  fetchCatalogBranches,
  fetchCatalogDepartments,
  fetchCatalogDoctors,
  fetchCatalogHospitals,
} from '../../services/catalogService.js';
import {
  APPOINTMENT_STATUS_LABELS,
  APPOINTMENT_STATUS_OPTIONS,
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

const PANEL_TITLES = {
  COMPLETED: 'Mark as completed',
  NO_SHOW: 'Mark as no-show',
  cancel: 'Cancel appointment',
  reschedule: 'Reschedule appointment',
};

export default function ReceptionAppointmentsPage() {
  const today = todayIso();

  // ---- Booking form state ----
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

  const [bookingDate, setBookingDate] = useState('');
  const [bookingSlot, setBookingSlot] = useState(null);
  const [bookingReason, setBookingReason] = useState('');
  const [booking, setBooking] = useState(false);
  const [bookingError, setBookingError] = useState('');
  const [bookingNotice, setBookingNotice] = useState('');
  const [bookingRefreshKey, setBookingRefreshKey] = useState(0);

  // ---- Appointment list state ----
  const [scope, setScope] = useState('upcoming');
  const [queryInput, setQueryInput] = useState('');
  const [appliedQuery, setAppliedQuery] = useState('');
  const [date, setDate] = useState('');
  const [status, setStatus] = useState('');
  const [patientFilter, setPatientFilter] = useState(null);
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [notice, setNotice] = useState('');
  const [actionError, setActionError] = useState('');
  const [panel, setPanel] = useState(null);
  const [panelBusy, setPanelBusy] = useState(false);
  const [panelError, setPanelError] = useState('');
  const [cancelReason, setCancelReason] = useState('');
  const [rescheduleDate, setRescheduleDate] = useState('');
  const [rescheduleSlot, setRescheduleSlot] = useState(null);
  const [rescheduleError, setRescheduleError] = useState('');
  const [rescheduleRefreshKey, setRescheduleRefreshKey] = useState(0);

  const loadAppointments = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await fetchReceptionAppointments({
        patientId: patientFilter ? patientFilter.patientId : undefined,
        date,
        status,
        query: appliedQuery,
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
  }, [scope, appliedQuery, date, status, patientFilter, page]);

  useEffect(() => {
    loadAppointments();
  }, [loadAppointments]);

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

  const clearBookingSlot = () => {
    setBookingDate('');
    setBookingSlot(null);
  };

  const handleHospitalChange = (event) => {
    setHospitalId(event.target.value);
    setBranches([]);
    setBranchId('');
    setDepartments([]);
    setDepartmentId('');
    setDoctors([]);
    setDoctorId('');
    clearBookingSlot();
  };

  const handleBranchChange = (event) => {
    setBranchId(event.target.value);
    setDepartments([]);
    setDepartmentId('');
    setDoctors([]);
    setDoctorId('');
    clearBookingSlot();
  };

  const handleDepartmentChange = (event) => {
    setDepartmentId(event.target.value);
    setDoctors([]);
    setDoctorId('');
    clearBookingSlot();
  };

  const handleDoctorChange = (event) => {
    setDoctorId(event.target.value);
    clearBookingSlot();
    setBookingError('');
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
    setBookingError('');
    setBookingNotice('');
  };

  // ---- Booking submit ----
  const handleBook = async (event) => {
    event.preventDefault();
    setBookingError('');
    setBookingNotice('');
    if (!selectedPatient) {
      setBookingError('Search and select the patient first.');
      return;
    }
    if (!doctorId) {
      setBookingError('Choose the doctor for this appointment.');
      return;
    }
    if (!bookingSlot) {
      setBookingError('Choose an available slot first.');
      return;
    }
    if (bookingReason.trim().length > 500) {
      setBookingError('Reason must be 500 characters or fewer.');
      return;
    }
    setBooking(true);
    try {
      const created = await bookForPatient({
        patientId: selectedPatient.patientId,
        doctorId: Number(doctorId),
        scheduleId: bookingSlot.scheduleId,
        appointmentDate: bookingSlot.date,
        startTime: bookingSlot.startTime,
        reason: bookingReason.trim() || null,
      });
      setBookingNotice(
        `Booked ${created.patientName} with ${created.doctorName} on `
        + `${formatDateLong(created.appointmentDate)}, ${formatTime(created.startTime)} – `
        + `${formatTime(created.endTime)}.`,
      );
      setSelectedPatient(null);
      setBookingReason('');
      setDoctorId('');
      clearBookingSlot();
      await loadAppointments();
    } catch (err) {
      setBookingError(getErrorMessage(err, 'Unable to book the appointment.'));
      setBookingSlot(null);
    } finally {
      setBookingRefreshKey((value) => value + 1);
      setBooking(false);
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
    setScope('upcoming');
    setQueryInput('');
    setAppliedQuery('');
    setDate('');
    setStatus('');
    setPatientFilter(null);
    setPage(0);
    setPanel(null);
    setNotice('');
    setActionError('');
  };

  const handleScopeChange = (nextScope) => {
    if (nextScope === scope) {
      return;
    }
    setScope(nextScope);
    setPage(0);
    setPanel(null);
    setNotice('');
    setActionError('');
  };

  // ---- Row actions ----
  const openPanel = (type, appointment) => {
    setNotice('');
    setActionError('');
    setPanelError('');
    setCancelReason('');
    setRescheduleError('');
    setRescheduleDate('');
    setRescheduleSlot(null);
    setRescheduleRefreshKey((value) => value + 1);
    setPanel({ type, appointment });
  };

  const closePanel = () => {
    setPanel(null);
    setPanelError('');
    setCancelReason('');
    setRescheduleError('');
    setRescheduleDate('');
    setRescheduleSlot(null);
  };

  const applyPanelStatus = async (appointment, nextStatus) => {
    setPanelError('');
    setActionError('');
    setPanelBusy(true);
    try {
      await updateReceptionAppointmentStatus(appointment.id, nextStatus);
      setNotice(
        `${appointment.patientName}'s appointment on ${formatDateLong(appointment.appointmentDate)} at `
        + `${formatTime(appointment.startTime)} was marked ${nextStatus === 'COMPLETED' ? 'completed' : 'as no-show'}.`,
      );
      closePanel();
      await loadAppointments();
    } catch (err) {
      setPanelError(getErrorMessage(err, 'Unable to update the appointment status.'));
    } finally {
      setPanelBusy(false);
    }
  };

  const confirmCancel = async (appointment) => {
    setPanelError('');
    setActionError('');
    if (cancelReason.trim().length > 500) {
      setPanelError('Cancellation reason must be 500 characters or fewer.');
      return;
    }
    setPanelBusy(true);
    try {
      await cancelReceptionAppointment(appointment.id, cancelReason);
      setNotice(
        `${appointment.patientName}'s appointment with ${appointment.doctorName} on `
        + `${formatDateLong(appointment.appointmentDate)} at ${formatTime(appointment.startTime)} was cancelled.`,
      );
      closePanel();
      await loadAppointments();
    } catch (err) {
      setPanelError(getErrorMessage(err, 'Unable to cancel the appointment.'));
    } finally {
      setPanelBusy(false);
    }
  };

  const confirmReschedule = async (appointment) => {
    setRescheduleError('');
    setActionError('');
    if (!rescheduleSlot) {
      setRescheduleError('Choose an available slot first.');
      return;
    }
    setPanelBusy(true);
    try {
      const updated = await rescheduleReceptionAppointment(appointment.id, {
        scheduleId: rescheduleSlot.scheduleId,
        appointmentDate: rescheduleSlot.date,
        startTime: rescheduleSlot.startTime,
      });
      setNotice(
        `${updated.patientName}'s appointment moved to ${formatDateLong(updated.appointmentDate)}, `
        + `${formatTime(updated.startTime)} – ${formatTime(updated.endTime)} with ${updated.doctorName}.`,
      );
      closePanel();
      await loadAppointments();
    } catch (err) {
      setRescheduleError(getErrorMessage(err, 'Unable to reschedule the appointment.'));
      setRescheduleSlot(null);
    } finally {
      setRescheduleRefreshKey((value) => value + 1);
      setPanelBusy(false);
    }
  };

  const appointments = pageData?.content || [];
  const filtersActive = Boolean(
    queryInput || appliedQuery || date || status || patientFilter || scope !== 'upcoming',
  );

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Reception</p>
        <h1>Appointments</h1>
        <p className="page-head__subtitle">
          Book consultations on behalf of registered patients, look up any appointment in the
          hospital, reschedule or cancel visits, and mark completed or no-show visits.
        </p>
      </header>

      {/* ---- Booking form ---- */}
      <div className="card">
        <div className="card__header">
          <h2 className="card__title">Book an appointment for a patient</h2>
          <p className="card__subtitle">
            Search for the patient, choose the doctor, then pick an open slot.
          </p>
        </div>

        <Alert type="success">{bookingNotice}</Alert>
        <Alert type="error">{bookingError}</Alert>
        <Alert type="error">{catalogError}</Alert>

        <form className="form" onSubmit={handleBook} noValidate>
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
                <div className="btn-row">
                  <button
                    type="button"
                    className="btn btn--ghost btn--sm"
                    onClick={() => {
                      setPatientFilter(selectedPatient);
                      setPage(0);
                      setPanel(null);
                    }}
                    disabled={booking}
                  >
                    Show their appointments
                  </button>
                  <button
                    type="button"
                    className="btn btn--ghost btn--sm"
                    onClick={() => setSelectedPatient(null)}
                    disabled={booking}
                  >
                    Change patient
                  </button>
                </div>
              </div>
            ) : (
              <>
                <div className="filters filters--wide">
                  <div className="field field--inline">
                    <label htmlFor="patient-lookup">Patient name, email or phone</label>
                    <input
                      id="patient-lookup"
                      type="search"
                      value={lookupQuery}
                      onChange={(event) => setLookupQuery(event.target.value)}
                      onKeyDown={(event) => {
                        if (event.key === 'Enter') {
                          event.preventDefault();
                          handleLookup();
                        }
                      }}
                      placeholder="e.g. Asha Rao or asha.rao@example.com"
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
                    No active patient accounts match “{lookupQuery.trim() || 'all'}”.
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
                <label htmlFor="recep-hospital">Hospital</label>
                <select
                  id="recep-hospital"
                  value={hospitalId}
                  onChange={handleHospitalChange}
                  disabled={hospitalsLoading || booking}
                >
                  <option value="">{hospitalsLoading ? 'Loading hospitals…' : 'Choose a hospital…'}</option>
                  {hospitals.map((hospital) => (
                    <option key={hospital.id} value={hospital.id}>
                      {hospital.name} ({hospital.code})
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="recep-branch">Branch</label>
                <select
                  id="recep-branch"
                  value={branchId}
                  onChange={handleBranchChange}
                  disabled={!hospitalId || branchesLoading || booking}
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
                <label htmlFor="recep-department">Department</label>
                <select
                  id="recep-department"
                  value={departmentId}
                  onChange={handleDepartmentChange}
                  disabled={!branchId || departmentsLoading || booking}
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
              <label htmlFor="recep-doctor">Doctor</label>
              <select
                id="recep-doctor"
                value={doctorId}
                onChange={handleDoctorChange}
                disabled={!departmentId || doctorsLoading || booking}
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
                    {doctor.fullName} — {doctor.specialization} ({doctor.consultationDurationMinutes} min, ₹
                    {Number(doctor.consultationFee).toLocaleString('en-IN')})
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="subcard">
            <h3 className="card__title card__title--sm">3. Date, slot and reason</h3>
            <SlotPicker
              doctorId={doctorId}
              date={bookingDate}
              onDateChange={setBookingDate}
              minDate={today}
              maxDate={isoPlusDays(today, 60)}
              selected={bookingSlot}
              onSelect={setBookingSlot}
              refreshKey={bookingRefreshKey}
              idPrefix="recep-book"
              disabled={booking}
            />

            {bookingSlot && (
              <p className="slot-selection" role="status">
                Selected slot: <strong>{formatDateLong(bookingSlot.date)}</strong>,{' '}
                {bookingSlot.startTime} – {bookingSlot.endTime}
              </p>
            )}

            <div className="field">
              <label htmlFor="recep-reason">
                Reason for visit <span className="field__optional">(optional)</span>
              </label>
              <textarea
                id="recep-reason"
                rows="2"
                maxLength={500}
                value={bookingReason}
                onChange={(event) => setBookingReason(event.target.value)}
                placeholder="e.g. Walk-in patient requesting follow-up"
                disabled={booking}
              />
              <p className="field__hint">{bookingReason.length}/500 characters</p>
            </div>

            <div className="form-actions">
              <button
                type="submit"
                className="btn btn--primary"
                disabled={booking || !selectedPatient || !doctorId || !bookingSlot}
              >
                {booking
                  ? 'Booking…'
                  : selectedPatient
                    ? `Book for ${selectedPatient.fullName}`
                    : 'Book appointment'}
              </button>
            </div>
          </div>
        </form>
      </div>

      {/* ---- Appointment list ---- */}
      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">Appointment list</h2>
            <p className="card__subtitle">
              {pageData
                ? `${pageData.totalElements} appointment${pageData.totalElements === 1 ? '' : 's'} match the current filters`
                : 'Loading appointments'}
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

        <form className="filters filters--wide" onSubmit={handleFilterSubmit}>
          <div className="field field--inline">
            <label htmlFor="recep-filter-query">Search</label>
            <input
              id="recep-filter-query"
              type="search"
              value={queryInput}
              onChange={(event) => setQueryInput(event.target.value)}
              placeholder="Patient or doctor name, email, phone"
            />
          </div>
          <div className="field field--inline">
            <label htmlFor="recep-filter-date">Date</label>
            <input
              id="recep-filter-date"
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
            <label htmlFor="recep-filter-status">Status</label>
            <select
              id="recep-filter-status"
              value={status}
              onChange={(event) => {
                setStatus(event.target.value);
                setPage(0);
                setPanel(null);
              }}
            >
              <option value="">All statuses</option>
              {APPOINTMENT_STATUS_OPTIONS.map((option) => (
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

        {patientFilter && (
          <div className="patient-chip patient-chip--filter">
            <div>
              Showing appointments for <strong>{patientFilter.fullName}</strong>
              <span className="muted cell-sub"> · {patientFilter.email}</span>
            </div>
            <button
              type="button"
              className="btn btn--ghost btn--sm"
              onClick={() => {
                setPatientFilter(null);
                setPage(0);
              }}
            >
              Clear patient filter
            </button>
          </div>
        )}

        <Alert type="success">{notice}</Alert>
        <Alert type="error">{actionError}</Alert>

        {panel && (
          <div className="subcard action-panel">
            <div className="card__header card__header--row">
              <div>
                <h3 className="card__title card__title--sm">{PANEL_TITLES[panel.type]}</h3>
                <p className="card__subtitle">
                  {panel.appointment.patientName} with {panel.appointment.doctorName} on{' '}
                  {formatDateLong(panel.appointment.appointmentDate)},{' '}
                  {formatTime(panel.appointment.startTime)} – {formatTime(panel.appointment.endTime)}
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

            {panel.type === 'COMPLETED' && (
              <>
                <Alert type="error">{panelError}</Alert>
                <p className="card__text">
                  Confirm that this consultation took place. This cannot be undone.
                </p>
                <div className="btn-row">
                  <button
                    type="button"
                    className="btn btn--primary btn--sm"
                    onClick={() => applyPanelStatus(panel.appointment, 'COMPLETED')}
                    disabled={panelBusy}
                  >
                    {panelBusy ? 'Saving…' : 'Confirm completed'}
                  </button>
                  <button
                    type="button"
                    className="btn btn--ghost btn--sm"
                    onClick={closePanel}
                    disabled={panelBusy}
                  >
                    Back
                  </button>
                </div>
              </>
            )}

            {panel.type === 'NO_SHOW' && (
              <>
                <Alert type="error">{panelError}</Alert>
                <p className="card__text">
                  Confirm that the patient did not attend. This cannot be undone.
                </p>
                <div className="btn-row">
                  <button
                    type="button"
                    className="btn btn--danger btn--sm"
                    onClick={() => applyPanelStatus(panel.appointment, 'NO_SHOW')}
                    disabled={panelBusy}
                  >
                    {panelBusy ? 'Saving…' : 'Confirm no-show'}
                  </button>
                  <button
                    type="button"
                    className="btn btn--ghost btn--sm"
                    onClick={closePanel}
                    disabled={panelBusy}
                  >
                    Back
                  </button>
                </div>
              </>
            )}

            {panel.type === 'cancel' && (
              <>
                <Alert type="error">{panelError}</Alert>
                <p className="card__text">
                  Cancelling releases the slot for other patients. This cannot be undone.
                </p>
                <div className="field">
                  <label htmlFor="recep-cancel-reason">
                    Cancellation reason <span className="field__optional">(optional)</span>
                  </label>
                  <textarea
                    id="recep-cancel-reason"
                    rows="2"
                    maxLength={500}
                    value={cancelReason}
                    onChange={(event) => setCancelReason(event.target.value)}
                    placeholder="e.g. Patient called to cancel"
                    disabled={panelBusy}
                  />
                  <p className="field__hint">{cancelReason.length}/500 characters</p>
                </div>
                <div className="btn-row">
                  <button
                    type="button"
                    className="btn btn--danger btn--sm"
                    onClick={() => confirmCancel(panel.appointment)}
                    disabled={panelBusy}
                  >
                    {panelBusy ? 'Cancelling…' : 'Confirm cancellation'}
                  </button>
                  <button
                    type="button"
                    className="btn btn--ghost btn--sm"
                    onClick={closePanel}
                    disabled={panelBusy}
                  >
                    Keep appointment
                  </button>
                </div>
              </>
            )}

            {panel.type === 'reschedule' && (
              <>
                <Alert type="error">{rescheduleError}</Alert>
                <SlotPicker
                  doctorId={panel.appointment.doctorId}
                  date={rescheduleDate}
                  onDateChange={setRescheduleDate}
                  minDate={today}
                  maxDate={isoPlusDays(today, 60)}
                  selected={rescheduleSlot}
                  onSelect={setRescheduleSlot}
                  refreshKey={rescheduleRefreshKey}
                  idPrefix={`recep-resched-${panel.appointment.id}`}
                  disabled={panelBusy}
                  hint="Pick a new date and open slot with the same doctor."
                />
                <div className="form-actions">
                  <button
                    type="button"
                    className="btn btn--primary"
                    onClick={() => confirmReschedule(panel.appointment)}
                    disabled={panelBusy || !rescheduleSlot}
                  >
                    {panelBusy
                      ? 'Rescheduling…'
                      : rescheduleSlot
                        ? `Move to ${formatDateLong(rescheduleSlot.date)}, ${rescheduleSlot.startTime} – ${rescheduleSlot.endTime}`
                        : 'Choose a new slot'}
                  </button>
                  <button
                    type="button"
                    className="btn btn--ghost"
                    onClick={closePanel}
                    disabled={panelBusy}
                  >
                    Cancel
                  </button>
                </div>
              </>
            )}
          </div>
        )}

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
            No appointments match the current filters. Try another scope, clear the patient filter
            or reset the filters.
          </p>
        )}

        {!loading && !error && appointments.length > 0 && (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Date &amp; time</th>
                  <th scope="col">Patient</th>
                  <th scope="col">Doctor</th>
                  <th scope="col">Reason</th>
                  <th scope="col">Status</th>
                  <th scope="col"><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                {appointments.map((appointment) => {
                  const isBooked = appointment.status === 'BOOKED';
                  const canStatus = isBooked && appointment.appointmentDate <= today;
                  const canReschedule = isBooked && appointment.appointmentDate >= today;
                  const canCancel = isBooked;
                  const panelActive = panel?.appointment.id === appointment.id;

                  return (
                    <tr
                      key={appointment.id}
                      className={panelActive ? 'row--selected' : undefined}
                    >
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
                        <div className="muted cell-sub">
                          {appointment.patientPhone || 'No phone on file'}
                        </div>
                      </td>
                      <td>
                        {appointment.doctorName}
                        <div className="muted cell-sub">
                          {appointment.doctorSpecialization} · {appointment.departmentName}
                        </div>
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
                        {canCancel ? (
                          <div className="btn-row">
                            {canStatus && (
                              <>
                                <button
                                  type="button"
                                  className="btn btn--primary btn--sm"
                                  onClick={() => openPanel('COMPLETED', appointment)}
                                  disabled={panelBusy && panelActive}
                                >
                                  Completed
                                </button>
                                <button
                                  type="button"
                                  className="btn btn--ghost btn--sm"
                                  onClick={() => openPanel('NO_SHOW', appointment)}
                                  disabled={panelBusy && panelActive}
                                >
                                  No-show
                                </button>
                              </>
                            )}
                            {canReschedule && (
                              <button
                                type="button"
                                className="btn btn--ghost btn--sm"
                                onClick={() => openPanel('reschedule', appointment)}
                                disabled={panelBusy && panelActive}
                              >
                                Reschedule
                              </button>
                            )}
                            <button
                              type="button"
                              className="btn btn--ghost btn--sm"
                              onClick={() => openPanel('cancel', appointment)}
                              disabled={panelBusy && panelActive}
                            >
                              Cancel
                            </button>
                          </div>
                        ) : (
                          <span className="muted">—</span>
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
