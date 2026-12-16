import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import Alert from '../../components/Alert.jsx';
import SlotPicker from '../../components/SlotPicker.jsx';
import { bookMyAppointment } from '../../services/appointmentService.js';
import {
  fetchCatalogBranches,
  fetchCatalogDepartments,
  fetchCatalogDoctorDetail,
  fetchCatalogDoctors,
  fetchCatalogHospitals,
} from '../../services/catalogService.js';
import { getErrorMessage } from '../../utils/apiError.js';
import { formatDateLong, isoPlusDays, todayIso } from '../../utils/format.js';

function hhmm(value) {
  if (!value) {
    return '—';
  }
  return String(value).slice(0, 5);
}

function formatFee(value) {
  const amount = Number(value);
  if (Number.isNaN(amount)) {
    return '—';
  }
  return `₹${amount.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

const CAREGIVER_PHONE_PATTERN = /^[0-9+() -]{7,20}$/;
const CAREGIVER_RELATIONSHIPS = [
  'Spouse',
  'Parent',
  'Child',
  'Sibling',
  'Relative',
  'Friend',
  'Attendant',
  'Other',
];

export default function FindCarePage() {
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

  const [listError, setListError] = useState('');

  const [detail, setDetail] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  const [bookingDate, setBookingDate] = useState('');
  const [selectedSlot, setSelectedSlot] = useState(null);
  const [reason, setReason] = useState('');
  const [caregiverAssisted, setCaregiverAssisted] = useState(false);
  const [caregiverName, setCaregiverName] = useState('');
  const [caregiverRelationship, setCaregiverRelationship] = useState('');
  const [caregiverPhone, setCaregiverPhone] = useState('');
  const [caregiverError, setCaregiverError] = useState('');
  const [booking, setBooking] = useState(false);
  const [bookingError, setBookingError] = useState('');
  const [bookingSuccess, setBookingSuccess] = useState('');
  const [slotRefreshKey, setSlotRefreshKey] = useState(0);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      setHospitalsLoading(true);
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
          setListError(getErrorMessage(err, 'Unable to load hospitals.'));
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
      setListError('');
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
  }, [hospitalId]);

  useEffect(() => {
    if (!branchId) {
      setDepartments([]);
      return undefined;
    }
    let cancelled = false;
    (async () => {
      setDepartmentsLoading(true);
      setListError('');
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
          setListError(getErrorMessage(err, 'Unable to load departments.'));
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
      setListError('');
      try {
        const data = await fetchCatalogDoctors(departmentId);
        if (!cancelled) {
          setDoctors(data);
        }
      } catch (err) {
        if (!cancelled) {
          setDoctors([]);
          setListError(getErrorMessage(err, 'Unable to load doctors.'));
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

  const resetDetail = () => {
    setDetail(null);
    setDetailError('');
    setBookingDate('');
    setSelectedSlot(null);
    setReason('');
    setBookingError('');
    setBookingSuccess('');
  };

  const handleHospitalChange = (event) => {
    setHospitalId(event.target.value);
    setBranches([]);
    setBranchId('');
    setDepartments([]);
    setDepartmentId('');
    setDoctors([]);
    resetDetail();
  };

  const handleBranchChange = (event) => {
    setBranchId(event.target.value);
    setDepartments([]);
    setDepartmentId('');
    setDoctors([]);
    resetDetail();
  };

  const handleDepartmentChange = (event) => {
    setDepartmentId(event.target.value);
    setDoctors([]);
    resetDetail();
  };

  const selectDoctor = async (doctorId) => {
    setDetailError('');
    setDetailLoading(true);
    setBookingDate('');
    setSelectedSlot(null);
    setReason('');
    setBookingError('');
    setBookingSuccess('');
    try {
      const data = await fetchCatalogDoctorDetail(doctorId);
      setDetail(data);
    } catch (err) {
      setDetail(null);
      setDetailError(getErrorMessage(err, 'Unable to load doctor details.'));
    } finally {
      setDetailLoading(false);
    }
  };

  const resetCaregiver = () => {
    setCaregiverAssisted(false);
    setCaregiverName('');
    setCaregiverRelationship('');
    setCaregiverPhone('');
    setCaregiverError('');
  };

  const handleCaregiverToggle = (checked) => {
    setCaregiverAssisted(checked);
    setCaregiverError('');
    if (!checked) {
      setCaregiverName('');
      setCaregiverRelationship('');
      setCaregiverPhone('');
    }
  };

  const handleBook = async (event) => {
    event.preventDefault();
    setBookingError('');
    setBookingSuccess('');
    setCaregiverError('');
    if (!selectedSlot) {
      setBookingError('Choose an available slot first.');
      return;
    }
    if (reason.trim().length > 500) {
      setBookingError('Reason must be 500 characters or fewer.');
      return;
    }

    let caregiverPayload = {
      bookedForSomeoneElse: false,
      caregiverName: null,
      caregiverRelationship: null,
      caregiverPhone: null,
    };
    if (caregiverAssisted) {
      const name = caregiverName.trim();
      const phone = caregiverPhone.trim();
      if (!name) {
        setCaregiverError('Caregiver name is required for caregiver-assisted booking.');
        return;
      }
      if (name.length > 120) {
        setCaregiverError('Caregiver name must be 120 characters or fewer.');
        return;
      }
      if (phone && !CAREGIVER_PHONE_PATTERN.test(phone)) {
        setCaregiverError('Caregiver phone must be 7-20 characters using digits, spaces, +, -, or parentheses.');
        return;
      }
      caregiverPayload = {
        bookedForSomeoneElse: true,
        caregiverName: name,
        caregiverRelationship: caregiverRelationship || null,
        caregiverPhone: phone || null,
      };
    }

    setBooking(true);
    try {
      const created = await bookMyAppointment({
        doctorId: detail.doctor.id,
        scheduleId: selectedSlot.scheduleId,
        appointmentDate: selectedSlot.date,
        startTime: selectedSlot.startTime,
        reason: reason.trim() || null,
        ...caregiverPayload,
      });
      setBookingSuccess(
        `Appointment booked with ${created.doctorName} on ${formatDateLong(created.appointmentDate)}, `
        + `${hhmm(created.startTime)} – ${hhmm(created.endTime)}.`
        + (created.assistedBooking && created.caregiverName
          ? ` Caregiver assistance recorded for ${created.caregiverName}`
          + `${created.caregiverRelationship ? ` (${created.caregiverRelationship})` : ''}.`
          : '')
        + ' You can view it under My appointments.',
      );
      setSelectedSlot(null);
      setReason('');
      resetCaregiver();
    } catch (err) {
      setBookingError(getErrorMessage(err, 'Unable to book the appointment.'));
      setSelectedSlot(null);
    } finally {
      setSlotRefreshKey((value) => value + 1);
      setBooking(false);
    }
  };

  const selectedHospital = hospitals.find((hospital) => String(hospital.id) === String(hospitalId));
  const selectedBranch = branches.find((branch) => String(branch.id) === String(branchId));
  const selectedDepartment = departments.find((department) => String(department.id) === String(departmentId));

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Patient</p>
        <h1>Find Care</h1>
        <p className="page-head__subtitle">
          Browse the hospital network, narrow down by branch and department, and review each
          doctor&apos;s consultation fee, duration and weekly schedule.
        </p>
      </header>

      <Alert type="error">{listError}</Alert>

      <div className="card">
        <div className="card__header">
          <h2 className="card__title">Choose where you need care</h2>
          <p className="card__subtitle">Each choice narrows the next list.</p>
        </div>

        <div className="form-grid form-grid--three">
          <div className="field">
            <label htmlFor="care-hospital">Hospital</label>
            <select
              id="care-hospital"
              value={hospitalId}
              onChange={handleHospitalChange}
              disabled={hospitalsLoading}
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
            <label htmlFor="care-branch">Branch</label>
            <select
              id="care-branch"
              value={branchId}
              onChange={handleBranchChange}
              disabled={!hospitalId || branchesLoading}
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
            <label htmlFor="care-department">Department</label>
            <select
              id="care-department"
              value={departmentId}
              onChange={handleDepartmentChange}
              disabled={!branchId || departmentsLoading}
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

        {!hospitalsLoading && hospitals.length === 0 && (
          <p className="empty-state">
            No hospitals are currently listed. Please check back once the hospital network is
            configured.
          </p>
        )}
      </div>

      {departmentId && (
        <div className="card">
          <div className="card__header">
            <h2 className="card__title">
              Doctors{selectedDepartment ? ` — ${selectedDepartment.name}` : ''}
            </h2>
            <p className="card__subtitle">
              {selectedHospital && selectedBranch && selectedDepartment
                ? `${selectedHospital.name} · ${selectedBranch.name} · ${selectedDepartment.name}`
                : 'Available doctors in the selected department'}
              {!doctorsLoading && ` · ${doctors.length} doctor${doctors.length === 1 ? '' : 's'}`}
            </p>
          </div>

          {doctorsLoading && (
            <div className="loading-row" role="status">
              <span className="spinner" aria-hidden="true" />
              <span>Loading doctors…</span>
            </div>
          )}

          {!doctorsLoading && doctors.length === 0 && (
            <p className="empty-state">No doctors are currently available in this department.</p>
          )}

          {!doctorsLoading && doctors.length > 0 && (
            <div className="doctor-grid">
              {doctors.map((doctor) => {
                const active = detail?.doctor?.id === doctor.id;
                return (
                  <button
                    key={doctor.id}
                    type="button"
                    className={`doctor-card${active ? ' doctor-card--active' : ''}`}
                    onClick={() => selectDoctor(doctor.id)}
                    aria-pressed={active}
                  >
                    <span className="doctor-card__name">{doctor.fullName}</span>
                    <span className="doctor-card__spec">{doctor.specialization}</span>
                    <span className="doctor-card__meta">
                      {doctor.experienceYears} yrs experience
                      {doctor.qualification ? ` · ${doctor.qualification}` : ''}
                    </span>
                    <span className="doctor-card__meta">
                      {formatFee(doctor.consultationFee)} · {doctor.consultationDurationMinutes} min consultation
                    </span>
                  </button>
                );
              })}
            </div>
          )}
        </div>
      )}

      {detailError && <Alert type="error">{detailError}</Alert>}

      {detailLoading && (
        <div className="card">
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading doctor details…</span>
          </div>
        </div>
      )}

      {!detailLoading && detail && (
        <div className="card">
          <div className="card__header card__header--row">
            <div>
              <h2 className="card__title">{detail.doctor.fullName}</h2>
              <p className="card__subtitle">
                {detail.doctor.specialization} · {detail.doctor.departmentName} ·{' '}
                {detail.doctor.branchName}, {detail.doctor.hospitalName}
              </p>
            </div>
            <span className="pill pill--ok">AVAILABLE</span>
          </div>

          <dl className="detail-grid">
            <div>
              <dt>Consultation fee</dt>
              <dd>{formatFee(detail.doctor.consultationFee)}</dd>
            </div>
            <div>
              <dt>Consultation duration</dt>
              <dd>{detail.doctor.consultationDurationMinutes} minutes</dd>
            </div>
            <div>
              <dt>Experience</dt>
              <dd>{detail.doctor.experienceYears} years</dd>
            </div>
            <div>
              <dt>Qualification</dt>
              <dd>{detail.doctor.qualification || '—'}</dd>
            </div>
            <div>
              <dt>Registration no.</dt>
              <dd>{detail.doctor.registrationNumber || '—'}</dd>
            </div>
            <div>
              <dt>Hospital</dt>
              <dd>{detail.doctor.hospitalName}</dd>
            </div>
          </dl>

          {detail.doctor.bio && <p className="doctor-bio">{detail.doctor.bio}</p>}

          <h3 className="card__title card__title--sm">Weekly schedule</h3>

          {detail.schedules.length === 0 && (
            <p className="empty-state">This doctor has no published consultation hours yet.</p>
          )}

          {detail.schedules.length > 0 && (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th scope="col">Day</th>
                    <th scope="col">Consultation hours</th>
                    <th scope="col">Slot length</th>
                    <th scope="col">Slots per day</th>
                    <th scope="col">Daily token limit</th>
                  </tr>
                </thead>
                <tbody>
                  {detail.schedules.map((schedule) => (
                    <tr key={schedule.id}>
                      <td className="cell-strong">{schedule.dayName}</td>
                      <td className="cell-nowrap">{hhmm(schedule.startTime)} – {hhmm(schedule.endTime)}</td>
                      <td>{schedule.slotDurationMinutes} min</td>
                      <td>{schedule.slotsPerDay}</td>
                      <td>{schedule.maxTokens}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {!detailLoading && detail && (
        <div className="card">
          <div className="card__header card__header--row">
            <div>
              <h2 className="card__title">Book an appointment with {detail.doctor.fullName}</h2>
              <p className="card__subtitle">
                Choose a date, pick an open slot and add an optional reason for your visit.
                Appointments can be booked up to 60 days in advance.
              </p>
            </div>
            <Link to="/patient/appointments" className="btn btn--ghost btn--sm">My appointments</Link>
          </div>

          <Alert type="success">{bookingSuccess}</Alert>
          <Alert type="error">{bookingError}</Alert>

          {detail.schedules.length === 0 ? (
            <p className="empty-state">
              This doctor has no published consultation hours yet, so online booking is not
              available.
            </p>
          ) : (
            <form className="form" onSubmit={handleBook} noValidate>
              <SlotPicker
                doctorId={detail.doctor.id}
                date={bookingDate}
                onDateChange={setBookingDate}
                minDate={todayIso()}
                maxDate={isoPlusDays(todayIso(), 60)}
                selected={selectedSlot}
                onSelect={setSelectedSlot}
                refreshKey={slotRefreshKey}
                idPrefix="book"
                disabled={booking}
              />

              {selectedSlot && (
                <p className="slot-selection" role="status">
                  Selected slot: <strong>{formatDateLong(selectedSlot.date)}</strong>,{' '}
                  {selectedSlot.startTime} – {selectedSlot.endTime}
                </p>
              )}

              <div className="field">
                <label htmlFor="book-reason">
                  Reason for visit <span className="field__optional">(optional)</span>
                </label>
                <textarea
                  id="book-reason"
                  rows="3"
                  maxLength={500}
                  value={reason}
                  onChange={(event) => setReason(event.target.value)}
                  placeholder="e.g. Routine cardiac follow-up"
                  disabled={booking}
                />
                <p className="field__hint">{reason.length}/500 characters</p>
              </div>

              <div className="caregiver-box">
                <label className="caregiver-toggle" htmlFor="book-caregiver-assisted">
                  <input
                    id="book-caregiver-assisted"
                    type="checkbox"
                    checked={caregiverAssisted}
                    onChange={(event) => handleCaregiverToggle(event.target.checked)}
                    disabled={booking}
                    aria-describedby="book-caregiver-hint"
                  />
                  <span>
                    Booking with help from a caregiver?
                    <span className="caregiver-toggle__hint" id="book-caregiver-hint">
                      Tick this if a family member, friend or attendant is filling in this booking
                      for you. Their name is saved with the appointment; the phone number is
                      optional and is not written to the audit trail.
                    </span>
                  </span>
                </label>

                {caregiverAssisted && (
                  <div className="caregiver-fields">
                    <div className="form-grid form-grid--three">
                      <div className="field">
                        <label htmlFor="book-caregiver-name">Caregiver name</label>
                        <input
                          id="book-caregiver-name"
                          type="text"
                          maxLength={120}
                          value={caregiverName}
                          onChange={(event) => {
                            setCaregiverName(event.target.value);
                            setCaregiverError('');
                          }}
                          placeholder="e.g. Priya Rao"
                          autoComplete="off"
                          required
                          aria-required="true"
                          aria-invalid={Boolean(caregiverError)}
                          aria-describedby={caregiverError ? 'book-caregiver-error' : undefined}
                          disabled={booking}
                        />
                      </div>

                      <div className="field">
                        <label htmlFor="book-caregiver-relationship">
                          Relationship <span className="field__optional">(optional)</span>
                        </label>
                        <select
                          id="book-caregiver-relationship"
                          value={caregiverRelationship}
                          onChange={(event) => setCaregiverRelationship(event.target.value)}
                          disabled={booking}
                        >
                          <option value="">Select relationship</option>
                          {CAREGIVER_RELATIONSHIPS.map((item) => (
                            <option key={item} value={item}>{item}</option>
                          ))}
                        </select>
                      </div>

                      <div className="field">
                        <label htmlFor="book-caregiver-phone">
                          Caregiver phone <span className="field__optional">(optional)</span>
                        </label>
                        <input
                          id="book-caregiver-phone"
                          type="tel"
                          maxLength={20}
                          value={caregiverPhone}
                          onChange={(event) => {
                            setCaregiverPhone(event.target.value);
                            setCaregiverError('');
                          }}
                          placeholder="9876543210"
                          autoComplete="off"
                          aria-invalid={Boolean(caregiverError)}
                          aria-describedby={caregiverError ? 'book-caregiver-error' : 'book-caregiver-phone-hint'}
                          disabled={booking}
                        />
                        <p className="field__hint" id="book-caregiver-phone-hint">
                          7–20 digits; spaces, +, -, ( ) allowed.
                        </p>
                      </div>
                    </div>

                    {caregiverError && (
                      <p className="field__error" id="book-caregiver-error" role="alert">
                        {caregiverError}
                      </p>
                    )}
                  </div>
                )}
              </div>

              <div className="form-actions">
                <button type="submit" className="btn btn--primary" disabled={booking || !selectedSlot}>
                  {booking ? 'Booking…' : 'Book appointment'}
                </button>
              </div>
            </form>
          )}
        </div>
      )}
    </section>
  );
}
