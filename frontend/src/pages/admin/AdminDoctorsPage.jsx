import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import {
  createDoctor,
  createSchedule,
  deleteDoctor,
  deleteSchedule,
  fetchAllBranches,
  fetchDepartments,
  fetchDoctors,
  fetchSchedules,
  setDoctorEnabled,
  updateDoctor,
  updateSchedule,
} from '../../services/careAdminService.js';
import { getErrorMessage, getFieldErrors } from '../../utils/apiError.js';

const PAGE_SIZE = 10;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_PATTERN = /^[0-9+() -]{7,20}$/;

const DAYS = [
  { value: 1, label: 'Monday' },
  { value: 2, label: 'Tuesday' },
  { value: 3, label: 'Wednesday' },
  { value: 4, label: 'Thursday' },
  { value: 5, label: 'Friday' },
  { value: 6, label: 'Saturday' },
  { value: 7, label: 'Sunday' },
];

const EMPTY_DOCTOR_FORM = {
  fullName: '',
  email: '',
  phone: '',
  password: '',
  departmentId: '',
  specialization: '',
  qualification: '',
  registrationNumber: '',
  experienceYears: '0',
  consultationFee: '0',
  consultationDurationMinutes: '15',
  bio: '',
};

const EMPTY_SCHEDULE_FORM = {
  dayOfWeek: '1',
  startTime: '09:00',
  endTime: '13:00',
  slotDurationMinutes: '15',
  maxTokens: '20',
};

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

function dayLabel(value) {
  return DAYS.find((day) => day.value === Number(value))?.label || `Day ${value}`;
}

function validateDoctorForm(form, isEdit) {
  const errors = {};
  if (!form.fullName.trim()) {
    errors.fullName = 'Full name is required.';
  } else if (form.fullName.trim().length > 120) {
    errors.fullName = 'Full name must be 120 characters or fewer.';
  }
  if (!isEdit) {
    if (!form.email.trim()) {
      errors.email = 'Email is required.';
    } else if (!EMAIL_PATTERN.test(form.email.trim())) {
      errors.email = 'Email must be a valid address.';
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
  }
  if (form.phone.trim() && !PHONE_PATTERN.test(form.phone.trim())) {
    errors.phone = 'Phone must contain 7 to 20 digits (spaces, +, -, ( ) allowed).';
  }
  if (!form.departmentId) {
    errors.departmentId = 'Select a department.';
  }
  if (!form.specialization.trim()) {
    errors.specialization = 'Specialization is required.';
  } else if (form.specialization.trim().length > 150) {
    errors.specialization = 'Specialization must be 150 characters or fewer.';
  }
  if (form.qualification.trim().length > 200) {
    errors.qualification = 'Qualification must be 200 characters or fewer.';
  }
  if (form.registrationNumber.trim().length > 60) {
    errors.registrationNumber = 'Registration number must be 60 characters or fewer.';
  }
  const experience = Number(form.experienceYears);
  if (form.experienceYears === '' || !Number.isInteger(experience) || experience < 0 || experience > 70) {
    errors.experienceYears = 'Experience must be a whole number between 0 and 70.';
  }
  const fee = Number(form.consultationFee);
  if (form.consultationFee === '' || Number.isNaN(fee) || fee < 0) {
    errors.consultationFee = 'Consultation fee must be zero or more.';
  } else if (Math.round(fee * 100) / 100 !== Number(fee.toFixed(2)) && !/^\d+(\.\d{1,2})?$/.test(form.consultationFee.trim())) {
    errors.consultationFee = 'Enter the fee with up to 2 decimal places.';
  }
  const duration = Number(form.consultationDurationMinutes);
  if (form.consultationDurationMinutes === '' || !Number.isInteger(duration) || duration < 5 || duration > 120) {
    errors.consultationDurationMinutes = 'Duration must be a whole number between 5 and 120 minutes.';
  }
  if (form.bio.trim().length > 1000) {
    errors.bio = 'Bio must be 1000 characters or fewer.';
  }
  return errors;
}

function validateScheduleForm(form) {
  const errors = {};
  const day = Number(form.dayOfWeek);
  if (!Number.isInteger(day) || day < 1 || day > 7) {
    errors.dayOfWeek = 'Select a day of the week.';
  }
  if (!form.startTime) {
    errors.startTime = 'Start time is required.';
  }
  if (!form.endTime) {
    errors.endTime = 'End time is required.';
  }
  if (form.startTime && form.endTime && form.endTime <= form.startTime) {
    errors.endTime = 'End time must be after start time.';
  }
  const slot = Number(form.slotDurationMinutes);
  if (form.slotDurationMinutes === '' || !Number.isInteger(slot) || slot < 5 || slot > 120) {
    errors.slotDurationMinutes = 'Slot duration must be between 5 and 120 minutes.';
  }
  const maxTokens = Number(form.maxTokens);
  if (form.maxTokens === '' || !Number.isInteger(maxTokens) || maxTokens < 1 || maxTokens > 200) {
    errors.maxTokens = 'Maximum tokens must be between 1 and 200.';
  }
  return errors;
}

export default function AdminDoctorsPage() {
  const [departmentOptions, setDepartmentOptions] = useState([]);
  const [optionsError, setOptionsError] = useState('');

  const [queryInput, setQueryInput] = useState('');
  const [appliedQuery, setAppliedQuery] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [listError, setListError] = useState('');
  const [listNotice, setListNotice] = useState('');
  const [busyId, setBusyId] = useState(null);
  const [confirmDeleteId, setConfirmDeleteId] = useState(null);

  const [formOpen, setFormOpen] = useState(false);
  const [editingDoctor, setEditingDoctor] = useState(null);
  const [doctorForm, setDoctorForm] = useState(EMPTY_DOCTOR_FORM);
  const [doctorFieldErrors, setDoctorFieldErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [savingDoctor, setSavingDoctor] = useState(false);

  const [scheduleDoctor, setScheduleDoctor] = useState(null);
  const [schedules, setSchedules] = useState([]);
  const [schedulesLoading, setSchedulesLoading] = useState(false);
  const [scheduleError, setScheduleError] = useState('');
  const [scheduleNotice, setScheduleNotice] = useState('');
  const [scheduleForm, setScheduleForm] = useState(EMPTY_SCHEDULE_FORM);
  const [editingScheduleId, setEditingScheduleId] = useState(null);
  const [scheduleFieldErrors, setScheduleFieldErrors] = useState({});
  const [savingSchedule, setSavingSchedule] = useState(false);
  const [busyScheduleId, setBusyScheduleId] = useState(null);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      try {
        const branches = await fetchAllBranches();
        const nested = await Promise.all(branches.map(async (branch) => {
          const departments = await fetchDepartments(branch.id);
          return departments.map((department) => ({
            id: department.id,
            name: department.name,
            code: department.code,
            enabled: department.enabled,
            branchName: branch.name,
            hospitalName: branch.hospitalName,
          }));
        }));
        if (!cancelled) {
          setDepartmentOptions(nested.flat());
        }
      } catch (err) {
        if (!cancelled) {
          setOptionsError(getErrorMessage(err, 'Unable to load departments for the form.'));
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, []);

  const loadDoctors = useCallback(async () => {
    setLoading(true);
    setListError('');
    try {
      const data = await fetchDoctors({
        departmentId: departmentFilter,
        query: appliedQuery,
        page,
        size: PAGE_SIZE,
      });
      setPageData(data);
    } catch (err) {
      setListError(getErrorMessage(err, 'Unable to load doctors.'));
    } finally {
      setLoading(false);
    }
  }, [departmentFilter, appliedQuery, page]);

  useEffect(() => {
    loadDoctors();
  }, [loadDoctors]);

  const handleFilterSubmit = (event) => {
    event.preventDefault();
    const nextQuery = queryInput.trim();
    if (page === 0 && appliedQuery === nextQuery) {
      loadDoctors();
      return;
    }
    setPage(0);
    setAppliedQuery(nextQuery);
  };

  const handleResetFilters = () => {
    setQueryInput('');
    setAppliedQuery('');
    setDepartmentFilter('');
    setPage(0);
  };

  // ---- doctor form ----

  const openCreateForm = () => {
    const defaultDepartment = departmentFilter
      || (departmentOptions.find((option) => option.enabled)?.id ?? '');
    setEditingDoctor(null);
    setDoctorForm({ ...EMPTY_DOCTOR_FORM, departmentId: defaultDepartment ? String(defaultDepartment) : '' });
    setDoctorFieldErrors({});
    setFormError('');
    setFormOpen(true);
    setListNotice('');
  };

  const openEditForm = (doctor) => {
    setEditingDoctor(doctor);
    setDoctorForm({
      fullName: doctor.fullName || '',
      email: doctor.email || '',
      phone: doctor.phone || '',
      password: '',
      departmentId: String(doctor.departmentId),
      specialization: doctor.specialization || '',
      qualification: doctor.qualification || '',
      registrationNumber: doctor.registrationNumber || '',
      experienceYears: String(doctor.experienceYears ?? 0),
      consultationFee: String(doctor.consultationFee ?? 0),
      consultationDurationMinutes: String(doctor.consultationDurationMinutes ?? 15),
      bio: doctor.bio || '',
    });
    setDoctorFieldErrors({});
    setFormError('');
    setFormOpen(true);
    setListNotice('');
  };

  const closeForm = () => {
    setFormOpen(false);
    setEditingDoctor(null);
    setDoctorForm(EMPTY_DOCTOR_FORM);
    setDoctorFieldErrors({});
    setFormError('');
  };

  const handleDoctorChange = (event) => {
    const { name, value } = event.target;
    setDoctorForm((current) => ({ ...current, [name]: value }));
  };

  const handleDoctorSubmit = async (event) => {
    event.preventDefault();
    setFormError('');
    setListNotice('');
    const isEdit = Boolean(editingDoctor);
    const errors = validateDoctorForm(doctorForm, isEdit);
    setDoctorFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    const shared = {
      fullName: doctorForm.fullName.trim(),
      phone: doctorForm.phone.trim() || null,
      departmentId: Number(doctorForm.departmentId),
      specialization: doctorForm.specialization.trim(),
      qualification: doctorForm.qualification.trim() || null,
      registrationNumber: doctorForm.registrationNumber.trim() || null,
      experienceYears: Number(doctorForm.experienceYears),
      consultationFee: Number(Number(doctorForm.consultationFee).toFixed(2)),
      consultationDurationMinutes: Number(doctorForm.consultationDurationMinutes),
      bio: doctorForm.bio.trim() || null,
    };

    setSavingDoctor(true);
    try {
      if (isEdit) {
        const updated = await updateDoctor(editingDoctor.id, shared);
        setListNotice(`Doctor profile for ${updated.fullName} has been updated.`);
        if (scheduleDoctor && scheduleDoctor.id === updated.id) {
          setScheduleDoctor(updated);
        }
      } else {
        const created = await createDoctor({
          ...shared,
          email: doctorForm.email.trim(),
          password: doctorForm.password,
        });
        setListNotice(
          `Doctor ${created.fullName} added to ${created.departmentName}. They can sign in with ${created.email}.`,
        );
      }
      closeForm();
      if (page === 0) {
        await loadDoctors();
      } else {
        setPage(0);
      }
    } catch (err) {
      setDoctorFieldErrors(getFieldErrors(err));
      setFormError(getErrorMessage(err, 'Unable to save the doctor.'));
    } finally {
      setSavingDoctor(false);
    }
  };

  // ---- row actions ----

  const handleToggle = async (doctor) => {
    setBusyId(doctor.id);
    setListError('');
    setListNotice('');
    try {
      const updated = await setDoctorEnabled(doctor.id, !doctor.enabled);
      setPageData((current) => (current ? {
        ...current,
        content: current.content.map((item) => (item.id === updated.id ? updated : item)),
      } : current));
      if (scheduleDoctor && scheduleDoctor.id === updated.id) {
        setScheduleDoctor(updated);
      }
      setListNotice(`${updated.fullName} has been ${updated.enabled ? 'enabled' : 'disabled'}.`);
    } catch (err) {
      setListError(getErrorMessage(err, 'Unable to change the doctor status.'));
    } finally {
      setBusyId(null);
    }
  };

  const handleDelete = async (doctor) => {
    setBusyId(doctor.id);
    setListError('');
    setListNotice('');
    try {
      await deleteDoctor(doctor.id);
      setConfirmDeleteId(null);
      setListNotice(`${doctor.fullName} and their login account have been removed.`);
      if (scheduleDoctor && scheduleDoctor.id === doctor.id) {
        setScheduleDoctor(null);
        setSchedules([]);
      }
      if ((pageData?.content?.length ?? 0) <= 1 && page > 0) {
        setPage(page - 1);
      } else {
        await loadDoctors();
      }
    } catch (err) {
      setListError(getErrorMessage(err, 'Unable to remove the doctor.'));
    } finally {
      setBusyId(null);
    }
  };

  // ---- schedules ----

  const loadSchedules = useCallback(async (doctorId) => {
    setSchedulesLoading(true);
    setScheduleError('');
    try {
      setSchedules(await fetchSchedules(doctorId));
    } catch (err) {
      setScheduleError(getErrorMessage(err, 'Unable to load schedules.'));
    } finally {
      setSchedulesLoading(false);
    }
  }, []);

  const openSchedules = (doctor) => {
    setScheduleDoctor(doctor);
    setSchedules([]);
    setScheduleForm({
      ...EMPTY_SCHEDULE_FORM,
      slotDurationMinutes: String(doctor.consultationDurationMinutes || 15),
    });
    setEditingScheduleId(null);
    setScheduleFieldErrors({});
    setScheduleNotice('');
    setScheduleError('');
    loadSchedules(doctor.id);
  };

  const resetScheduleForm = () => {
    setEditingScheduleId(null);
    setScheduleForm({
      ...EMPTY_SCHEDULE_FORM,
      slotDurationMinutes: scheduleDoctor
        ? String(scheduleDoctor.consultationDurationMinutes || 15)
        : '15',
    });
    setScheduleFieldErrors({});
  };

  const handleScheduleChange = (event) => {
    const { name, value } = event.target;
    setScheduleForm((current) => ({ ...current, [name]: value }));
  };

  const startEditSchedule = (schedule) => {
    setEditingScheduleId(schedule.id);
    setScheduleForm({
      dayOfWeek: String(schedule.dayOfWeek),
      startTime: hhmm(schedule.startTime),
      endTime: hhmm(schedule.endTime),
      slotDurationMinutes: String(schedule.slotDurationMinutes),
      maxTokens: String(schedule.maxTokens),
    });
    setScheduleFieldErrors({});
    setScheduleError('');
    setScheduleNotice('');
  };

  const handleScheduleSubmit = async (event) => {
    event.preventDefault();
    if (!scheduleDoctor) {
      return;
    }
    setScheduleError('');
    setScheduleNotice('');
    const errors = validateScheduleForm(scheduleForm);
    setScheduleFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    const payload = {
      dayOfWeek: Number(scheduleForm.dayOfWeek),
      startTime: scheduleForm.startTime,
      endTime: scheduleForm.endTime,
      slotDurationMinutes: Number(scheduleForm.slotDurationMinutes),
      maxTokens: Number(scheduleForm.maxTokens),
    };

    setSavingSchedule(true);
    try {
      if (editingScheduleId) {
        const updated = await updateSchedule(editingScheduleId, payload);
        setScheduleNotice(
          `Schedule updated: ${updated.dayName} ${hhmm(updated.startTime)}–${hhmm(updated.endTime)}.`,
        );
      } else {
        const created = await createSchedule(scheduleDoctor.id, payload);
        setScheduleNotice(
          `Schedule added: ${created.dayName} ${hhmm(created.startTime)}–${hhmm(created.endTime)}.`,
        );
      }
      resetScheduleForm();
      await loadSchedules(scheduleDoctor.id);
      await loadDoctors();
    } catch (err) {
      setScheduleFieldErrors(getFieldErrors(err));
      setScheduleError(getErrorMessage(err, 'Unable to save the schedule.'));
    } finally {
      setSavingSchedule(false);
    }
  };

  const handleScheduleDelete = async (schedule) => {
    if (!scheduleDoctor) {
      return;
    }
    setBusyScheduleId(schedule.id);
    setScheduleError('');
    setScheduleNotice('');
    try {
      await deleteSchedule(schedule.id);
      setScheduleNotice(`Schedule removed: ${schedule.dayName} ${hhmm(schedule.startTime)}–${hhmm(schedule.endTime)}.`);
      if (editingScheduleId === schedule.id) {
        resetScheduleForm();
      }
      await loadSchedules(scheduleDoctor.id);
      await loadDoctors();
    } catch (err) {
      setScheduleError(getErrorMessage(err, 'Unable to delete the schedule.'));
    } finally {
      setBusyScheduleId(null);
    }
  };

  // ---- render helpers ----

  const doctorErrorFor = (name) => (
    doctorFieldErrors[name] ? (
      <p className="field__error" id={`doctor-${name}-error`}>{doctorFieldErrors[name]}</p>
    ) : null
  );

  const doctorInputProps = (name) => ({
    id: `doctor-${name}`,
    name,
    value: doctorForm[name],
    onChange: handleDoctorChange,
    'aria-invalid': Boolean(doctorFieldErrors[name]),
    'aria-describedby': doctorFieldErrors[name] ? `doctor-${name}-error` : undefined,
  });

  const scheduleErrorFor = (name) => (
    scheduleFieldErrors[name] ? (
      <p className="field__error" id={`schedule-${name}-error`}>{scheduleFieldErrors[name]}</p>
    ) : null
  );

  const scheduleInputProps = (name) => ({
    id: `schedule-${name}`,
    name,
    value: scheduleForm[name],
    onChange: handleScheduleChange,
    'aria-invalid': Boolean(scheduleFieldErrors[name]),
    'aria-describedby': scheduleFieldErrors[name] ? `schedule-${name}-error` : undefined,
  });

  const doctors = pageData?.content ?? [];

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Administration</p>
        <h1>Doctors &amp; Schedules</h1>
        <p className="page-head__subtitle">
          Add doctors (their login account and clinical profile are created together), assign them
          to a department, and configure weekly consultation schedules with slot length and token
          limits.
        </p>
      </header>

      <Alert type="error">{optionsError}</Alert>

      <div className="card">
        <div className="card__header card__header--row">
          <div>
            <h2 className="card__title">Doctors</h2>
            <p className="card__subtitle">
              {pageData
                ? `${pageData.totalElements} doctor${pageData.totalElements === 1 ? '' : 's'} found`
                : 'Loading doctors…'}
            </p>
          </div>
          <div className="btn-row">
            <button type="button" className="btn btn--primary btn--sm" onClick={openCreateForm}>
              Add doctor
            </button>
          </div>
        </div>

        <form className="filters filters--wide" onSubmit={handleFilterSubmit}>
          <div className="field field--inline">
            <label htmlFor="doctor-filter-department">Department</label>
            <select
              id="doctor-filter-department"
              value={departmentFilter}
              onChange={(event) => {
                setDepartmentFilter(event.target.value);
                setPage(0);
              }}
            >
              <option value="">All departments</option>
              {departmentOptions.map((option) => (
                <option key={option.id} value={option.id}>
                  {option.hospitalName} · {option.branchName} · {option.name}
                </option>
              ))}
            </select>
          </div>
          <div className="field field--inline">
            <label htmlFor="doctor-filter-query">Search</label>
            <input
              id="doctor-filter-query"
              type="search"
              value={queryInput}
              onChange={(event) => setQueryInput(event.target.value)}
              placeholder="Name, email or specialization"
            />
          </div>
          <div className="filters__actions">
            <button type="submit" className="btn btn--primary btn--sm">Search</button>
            <button type="button" className="btn btn--ghost btn--sm" onClick={handleResetFilters}>Reset</button>
          </div>
        </form>

        {formOpen && (
          <form className="form subcard" onSubmit={handleDoctorSubmit} noValidate>
            <div className="card__header card__header--row">
              <div>
                <h3 className="card__title card__title--sm">
                  {editingDoctor ? `Edit ${editingDoctor.fullName}` : 'Add doctor'}
                </h3>
                <p className="card__subtitle">
                  {editingDoctor
                    ? 'Update the doctor profile and department assignment. The sign-in email cannot be changed here.'
                    : 'Creates a DOCTOR login account and the linked clinical profile in one step.'}
                </p>
              </div>
              <button type="button" className="btn btn--ghost btn--sm" onClick={closeForm} disabled={savingDoctor}>
                Close
              </button>
            </div>

            <Alert type="error">{formError}</Alert>

            <div className="form-grid">
              <div className="field">
                <label htmlFor="doctor-fullName">Full name</label>
                <input {...doctorInputProps('fullName')} type="text" placeholder="e.g. Dr. Vikram Mehta" />
                {doctorErrorFor('fullName')}
              </div>
              <div className="field">
                <label htmlFor="doctor-email">Email address</label>
                <input
                  {...doctorInputProps('email')}
                  type="email"
                  autoComplete="off"
                  placeholder="dr.name@mediqueue.test"
                  disabled={Boolean(editingDoctor)}
                />
                {doctorErrorFor('email')}
              </div>
            </div>

            <div className="form-grid form-grid--three">
              <div className="field">
                <label htmlFor="doctor-phone">Phone <span className="field__optional">(optional)</span></label>
                <input {...doctorInputProps('phone')} type="tel" placeholder="9876501001" />
                {doctorErrorFor('phone')}
              </div>
              {!editingDoctor && (
                <div className="field">
                  <label htmlFor="doctor-password">Temporary password</label>
                  <input
                    {...doctorInputProps('password')}
                    type="password"
                    autoComplete="new-password"
                    placeholder="Min 8 chars, letter + number"
                  />
                  {doctorErrorFor('password')}
                </div>
              )}
              <div className="field">
                <label htmlFor="doctor-departmentId">Department</label>
                <select {...doctorInputProps('departmentId')}>
                  <option value="">Choose a department…</option>
                  {departmentOptions.map((option) => (
                    <option key={option.id} value={option.id}>
                      {option.hospitalName} · {option.branchName} · {option.name}
                      {option.enabled ? '' : ' (disabled)'}
                    </option>
                  ))}
                </select>
                {doctorErrorFor('departmentId')}
              </div>
            </div>

            <div className="form-grid">
              <div className="field">
                <label htmlFor="doctor-specialization">Specialization</label>
                <input {...doctorInputProps('specialization')} type="text" placeholder="e.g. Cardiology" />
                {doctorErrorFor('specialization')}
              </div>
              <div className="field">
                <label htmlFor="doctor-qualification">Qualification <span className="field__optional">(optional)</span></label>
                <input {...doctorInputProps('qualification')} type="text" placeholder="e.g. MBBS, MD (Cardiology)" />
                {doctorErrorFor('qualification')}
              </div>
            </div>

            <div className="form-grid form-grid--three">
              <div className="field">
                <label htmlFor="doctor-registrationNumber">Registration no. <span className="field__optional">(optional)</span></label>
                <input {...doctorInputProps('registrationNumber')} type="text" autoComplete="off" placeholder="MCI-DEMO-1001" />
                {doctorErrorFor('registrationNumber')}
              </div>
              <div className="field">
                <label htmlFor="doctor-experienceYears">Experience (years)</label>
                <input {...doctorInputProps('experienceYears')} type="number" min="0" max="70" step="1" />
                {doctorErrorFor('experienceYears')}
              </div>
              <div className="field">
                <label htmlFor="doctor-consultationFee">Consultation fee (₹)</label>
                <input {...doctorInputProps('consultationFee')} type="number" min="0" step="0.01" />
                {doctorErrorFor('consultationFee')}
              </div>
            </div>

            <div className="form-grid">
              <div className="field">
                <label htmlFor="doctor-consultationDurationMinutes">Default consultation duration (minutes)</label>
                <input {...doctorInputProps('consultationDurationMinutes')} type="number" min="5" max="120" step="5" />
                {doctorErrorFor('consultationDurationMinutes')}
              </div>
              <div className="field">
                <label htmlFor="doctor-bio">Profile note <span className="field__optional">(optional)</span></label>
                <input {...doctorInputProps('bio')} type="text" placeholder="Short note shown to patients" />
                {doctorErrorFor('bio')}
              </div>
            </div>

            <div className="form-actions">
              <button type="submit" className="btn btn--primary" disabled={savingDoctor}>
                {savingDoctor ? 'Saving…' : editingDoctor ? 'Save changes' : 'Add doctor'}
              </button>
              <button type="button" className="btn btn--ghost" onClick={closeForm} disabled={savingDoctor}>
                Cancel
              </button>
            </div>
          </form>
        )}

        <Alert type="error">{listError}</Alert>
        <Alert type="success">{listNotice}</Alert>

        {loading && (
          <div className="loading-row" role="status">
            <span className="spinner" aria-hidden="true" />
            <span>Loading doctors…</span>
          </div>
        )}

        {!loading && doctors.length === 0 && !listError && (
          <p className="empty-state">
            No doctors match the current filters. Use &quot;Add doctor&quot; to create the first
            doctor profile.
          </p>
        )}

        {!loading && doctors.length > 0 && (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Doctor</th>
                  <th scope="col">Department</th>
                  <th scope="col">Specialization</th>
                  <th scope="col">Fee / Duration</th>
                  <th scope="col">Schedules</th>
                  <th scope="col">Status</th>
                  <th scope="col"><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                {doctors.map((doctor) => {
                  const busy = busyId === doctor.id;
                  const confirming = confirmDeleteId === doctor.id;
                  return (
                    <tr key={doctor.id}>
                      <td>
                        <span className="cell-strong">{doctor.fullName}</span>
                        <div className="muted cell-sub">{doctor.email}</div>
                      </td>
                      <td>
                        {doctor.departmentName}
                        <div className="muted cell-sub">
                          {doctor.branchName} · {doctor.hospitalName}
                        </div>
                      </td>
                      <td>
                        {doctor.specialization}
                        <div className="muted cell-sub">{doctor.experienceYears} yrs experience</div>
                      </td>
                      <td className="cell-nowrap">
                        {formatFee(doctor.consultationFee)}
                        <div className="muted cell-sub">{doctor.consultationDurationMinutes} min</div>
                      </td>
                      <td>
                        <button
                          type="button"
                          className="btn btn--ghost btn--sm"
                          onClick={() => openSchedules(doctor)}
                        >
                          {doctor.scheduleCount} schedule{doctor.scheduleCount === 1 ? '' : 's'}
                        </button>
                      </td>
                      <td>
                        <span className={`pill ${doctor.enabled ? 'pill--ok' : 'pill--bad'}`}>
                          {doctor.enabled ? 'ACTIVE' : 'DISABLED'}
                        </span>
                      </td>
                      <td className="table-actions">
                        <div className="btn-row">
                          {confirming ? (
                            <>
                              <button
                                type="button"
                                className="btn btn--danger btn--sm"
                                onClick={() => handleDelete(doctor)}
                                disabled={busy}
                              >
                                {busy ? 'Removing…' : 'Confirm remove'}
                              </button>
                              <button
                                type="button"
                                className="btn btn--ghost btn--sm"
                                onClick={() => setConfirmDeleteId(null)}
                                disabled={busy}
                              >
                                Cancel
                              </button>
                            </>
                          ) : (
                            <>
                              <button
                                type="button"
                                className="btn btn--ghost btn--sm"
                                onClick={() => openEditForm(doctor)}
                              >
                                Edit
                              </button>
                              <button
                                type="button"
                                className={`btn btn--sm ${doctor.enabled ? 'btn--danger' : 'btn--ghost'}`}
                                onClick={() => handleToggle(doctor)}
                                disabled={busy}
                              >
                                {busy ? 'Saving…' : doctor.enabled ? 'Disable' : 'Enable'}
                              </button>
                              <button
                                type="button"
                                className="btn btn--ghost btn--sm"
                                onClick={() => setConfirmDeleteId(doctor.id)}
                              >
                                Remove
                              </button>
                            </>
                          )}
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

      {scheduleDoctor && (
        <div className="card">
          <div className="card__header card__header--row">
            <div>
              <h2 className="card__title">Weekly schedules — {scheduleDoctor.fullName}</h2>
              <p className="card__subtitle">
                {scheduleDoctor.departmentName} · {scheduleDoctor.branchName},{' '}
                {scheduleDoctor.hospitalName}. Schedules on the same day cannot overlap.
              </p>
            </div>
            <button
              type="button"
              className="btn btn--ghost btn--sm"
              onClick={() => {
                setScheduleDoctor(null);
                setSchedules([]);
                resetScheduleForm();
              }}
            >
              Close schedules
            </button>
          </div>

          <Alert type="error">{scheduleError}</Alert>
          <Alert type="success">{scheduleNotice}</Alert>

          <form className="form subcard" onSubmit={handleScheduleSubmit} noValidate>
            <h3 className="card__title card__title--sm">
              {editingScheduleId ? 'Edit schedule slot' : 'Add schedule slot'}
            </h3>
            <div className="form-grid form-grid--three">
              <div className="field">
                <label htmlFor="schedule-dayOfWeek">Day of week</label>
                <select {...scheduleInputProps('dayOfWeek')}>
                  {DAYS.map((day) => (
                    <option key={day.value} value={day.value}>{day.label}</option>
                  ))}
                </select>
                {scheduleErrorFor('dayOfWeek')}
              </div>
              <div className="field">
                <label htmlFor="schedule-startTime">Start time</label>
                <input {...scheduleInputProps('startTime')} type="time" />
                {scheduleErrorFor('startTime')}
              </div>
              <div className="field">
                <label htmlFor="schedule-endTime">End time</label>
                <input {...scheduleInputProps('endTime')} type="time" />
                {scheduleErrorFor('endTime')}
              </div>
            </div>

            <div className="form-grid">
              <div className="field">
                <label htmlFor="schedule-slotDurationMinutes">Slot duration (minutes)</label>
                <input {...scheduleInputProps('slotDurationMinutes')} type="number" min="5" max="120" step="5" />
                {scheduleErrorFor('slotDurationMinutes')}
              </div>
              <div className="field">
                <label htmlFor="schedule-maxTokens">Maximum tokens per day</label>
                <input {...scheduleInputProps('maxTokens')} type="number" min="1" max="200" step="1" />
                {scheduleErrorFor('maxTokens')}
              </div>
            </div>

            <div className="form-actions">
              <button type="submit" className="btn btn--primary" disabled={savingSchedule}>
                {savingSchedule ? 'Saving…' : editingScheduleId ? 'Save slot changes' : 'Add schedule slot'}
              </button>
              {editingScheduleId && (
                <button
                  type="button"
                  className="btn btn--ghost"
                  onClick={resetScheduleForm}
                  disabled={savingSchedule}
                >
                  Cancel edit
                </button>
              )}
            </div>
          </form>

          {schedulesLoading && (
            <div className="loading-row" role="status">
              <span className="spinner" aria-hidden="true" />
              <span>Loading schedules…</span>
            </div>
          )}

          {!schedulesLoading && schedules.length === 0 && !scheduleError && (
            <p className="empty-state">No schedule slots configured for this doctor yet.</p>
          )}

          {!schedulesLoading && schedules.length > 0 && (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th scope="col">Day</th>
                    <th scope="col">Time window</th>
                    <th scope="col">Slot length</th>
                    <th scope="col">Slots per day</th>
                    <th scope="col">Max tokens</th>
                    <th scope="col"><span className="sr-only">Actions</span></th>
                  </tr>
                </thead>
                <tbody>
                  {schedules.map((schedule) => {
                    const busy = busyScheduleId === schedule.id;
                    return (
                      <tr key={schedule.id}>
                        <td className="cell-strong">{schedule.dayName}</td>
                        <td className="cell-nowrap">{hhmm(schedule.startTime)} – {hhmm(schedule.endTime)}</td>
                        <td>{schedule.slotDurationMinutes} min</td>
                        <td>{schedule.slotsPerDay}</td>
                        <td>{schedule.maxTokens}</td>
                        <td className="table-actions">
                          <div className="btn-row">
                            <button
                              type="button"
                              className="btn btn--ghost btn--sm"
                              onClick={() => startEditSchedule(schedule)}
                            >
                              Edit
                            </button>
                            <button
                              type="button"
                              className="btn btn--danger btn--sm"
                              onClick={() => handleScheduleDelete(schedule)}
                              disabled={busy}
                            >
                              {busy ? 'Removing…' : 'Delete'}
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
      )}
    </section>
  );
}
