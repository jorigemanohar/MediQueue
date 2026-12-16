import { useCallback, useEffect, useState } from 'react';
import Alert from '../../components/Alert.jsx';
import { useAuth } from '../../context/AuthContext.jsx';
import { changeMyPassword, fetchMyProfile, updateMyProfile } from '../../services/patientService.js';
import { getErrorMessage, getFieldErrors } from '../../utils/apiError.js';

const PHONE_PATTERN = /^[0-9+() -]{7,20}$/;
const BLOOD_GROUPS = ['', 'A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'];

const EMPTY_PROFILE_FORM = {
  fullName: '',
  phone: '',
  dateOfBirth: '',
  gender: '',
  bloodGroup: '',
  address: '',
  emergencyContactName: '',
  emergencyContactPhone: '',
};

function profileToForm(profile) {
  return {
    fullName: profile.fullName || '',
    phone: profile.phone || '',
    dateOfBirth: profile.dateOfBirth || '',
    gender: profile.gender || '',
    bloodGroup: profile.bloodGroup || '',
    address: profile.address || '',
    emergencyContactName: profile.emergencyContactName || '',
    emergencyContactPhone: profile.emergencyContactPhone || '',
  };
}

function validateProfile(form) {
  const errors = {};
  if (!form.fullName.trim()) {
    errors.fullName = 'Full name is required.';
  } else if (form.fullName.trim().length > 120) {
    errors.fullName = 'Full name must be 120 characters or fewer.';
  }
  if (form.phone.trim() && !PHONE_PATTERN.test(form.phone.trim())) {
    errors.phone = 'Phone must contain 7 to 20 digits (spaces, +, -, ( ) allowed).';
  }
  if (form.emergencyContactPhone.trim() && !PHONE_PATTERN.test(form.emergencyContactPhone.trim())) {
    errors.emergencyContactPhone = 'Emergency phone must contain 7 to 20 digits.';
  }
  if (form.emergencyContactName.trim().length > 120) {
    errors.emergencyContactName = 'Emergency contact name must be 120 characters or fewer.';
  }
  if (form.address.trim().length > 500) {
    errors.address = 'Address must be 500 characters or fewer.';
  }
  return errors;
}

export default function PatientProfilePage() {
  const { updateUser } = useAuth();
  const [form, setForm] = useState(EMPTY_PROFILE_FORM);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [saving, setSaving] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [saveError, setSaveError] = useState('');
  const [saveNotice, setSaveNotice] = useState('');

  const [passwordForm, setPasswordForm] = useState({ currentPassword: '', newPassword: '', confirmPassword: '' });
  const [passwordErrors, setPasswordErrors] = useState({});
  const [passwordError, setPasswordError] = useState('');
  const [passwordNotice, setPasswordNotice] = useState('');
  const [changingPassword, setChangingPassword] = useState(false);

  const loadProfile = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const profile = await fetchMyProfile();
      setForm(profileToForm(profile));
    } catch (err) {
      setLoadError(getErrorMessage(err, 'Unable to load your profile.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadProfile();
  }, [loadProfile]);

  const handleProfileChange = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  };

  const handleProfileSubmit = async (event) => {
    event.preventDefault();
    setSaveNotice('');
    setSaveError('');
    const errors = validateProfile(form);
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    setSaving(true);
    try {
      const updated = await updateMyProfile({
        fullName: form.fullName.trim(),
        phone: form.phone.trim() || null,
        dateOfBirth: form.dateOfBirth || null,
        gender: form.gender || null,
        bloodGroup: form.bloodGroup || null,
        address: form.address.trim() || null,
        emergencyContactName: form.emergencyContactName.trim() || null,
        emergencyContactPhone: form.emergencyContactPhone.trim() || null,
      });
      setForm(profileToForm(updated));
      updateUser({ fullName: updated.fullName, phone: updated.phone });
      setSaveNotice('Profile updated successfully.');
    } catch (err) {
      setFieldErrors(getFieldErrors(err));
      setSaveError(getErrorMessage(err, 'Unable to save your profile.'));
    } finally {
      setSaving(false);
    }
  };

  const handlePasswordChange = (event) => {
    const { name, value } = event.target;
    setPasswordForm((current) => ({ ...current, [name]: value }));
  };

  const handlePasswordSubmit = async (event) => {
    event.preventDefault();
    setPasswordNotice('');
    setPasswordError('');
    const errors = {};
    if (!passwordForm.currentPassword) {
      errors.currentPassword = 'Current password is required.';
    }
    if (!passwordForm.newPassword) {
      errors.newPassword = 'New password is required.';
    } else if (passwordForm.newPassword.length < 8) {
      errors.newPassword = 'New password must be at least 8 characters.';
    } else if (passwordForm.newPassword.length > 72) {
      errors.newPassword = 'New password must be 72 characters or fewer.';
    } else if (!/(?=.*[A-Za-z])(?=.*\d)/.test(passwordForm.newPassword)) {
      errors.newPassword = 'New password must include at least one letter and one number.';
    } else if (passwordForm.newPassword === passwordForm.currentPassword) {
      errors.newPassword = 'New password must be different from the current password.';
    }
    if (passwordForm.confirmPassword !== passwordForm.newPassword) {
      errors.confirmPassword = 'Passwords do not match.';
    }
    setPasswordErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    setChangingPassword(true);
    try {
      await changeMyPassword({
        currentPassword: passwordForm.currentPassword,
        newPassword: passwordForm.newPassword,
      });
      setPasswordForm({ currentPassword: '', newPassword: '', confirmPassword: '' });
      setPasswordNotice('Password updated successfully. Use the new password the next time you sign in.');
    } catch (err) {
      setPasswordErrors(getFieldErrors(err));
      setPasswordError(getErrorMessage(err, 'Unable to update your password.'));
    } finally {
      setChangingPassword(false);
    }
  };

  const errorFor = (name) => (
    fieldErrors[name] ? (
      <p className="field__error" id={`profile-${name}-error`}>{fieldErrors[name]}</p>
    ) : null
  );

  const inputProps = (name) => ({
    id: `profile-${name}`,
    name,
    value: form[name],
    onChange: handleProfileChange,
    'aria-invalid': Boolean(fieldErrors[name]),
    'aria-describedby': fieldErrors[name] ? `profile-${name}-error` : undefined,
  });

  const passwordErrorFor = (name) => (
    passwordErrors[name] ? (
      <p className="field__error" id={`password-${name}-error`}>{passwordErrors[name]}</p>
    ) : null
  );

  const passwordInputProps = (name) => ({
    id: `password-${name}`,
    name,
    value: passwordForm[name],
    onChange: handlePasswordChange,
    'aria-invalid': Boolean(passwordErrors[name]),
    'aria-describedby': passwordErrors[name] ? `password-${name}-error` : undefined,
  });

  if (loading) {
    return (
      <div className="card loading-row" role="status">
        <span className="spinner" aria-hidden="true" />
        <span>Loading your profile…</span>
      </div>
    );
  }

  if (loadError) {
    return (
      <div className="stack-sm">
        <Alert type="error">{loadError}</Alert>
        <div>
          <button type="button" className="btn btn--ghost" onClick={loadProfile}>Try again</button>
        </div>
      </div>
    );
  }

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Patient Portal</p>
        <h1>My Profile</h1>
        <p className="page-head__subtitle">Keep your personal and emergency contact details up to date.</p>
      </header>

      <div className="card">
        <div className="card__header">
          <h2 className="card__title">Personal details</h2>
          <p className="card__subtitle">Fields left blank are stored as &ldquo;not provided&rdquo;.</p>
        </div>

        <Alert type="error">{saveError}</Alert>
        <Alert type="success">{saveNotice}</Alert>

        <form className="form" onSubmit={handleProfileSubmit} noValidate>
          <div className="form-grid">
            <div className="field">
              <label htmlFor="profile-fullName">Full name</label>
              <input {...inputProps('fullName')} type="text" autoComplete="name" />
              {errorFor('fullName')}
            </div>
            <div className="field">
              <label htmlFor="profile-phone">Phone number</label>
              <input {...inputProps('phone')} type="tel" autoComplete="tel" placeholder="9876543210" />
              {errorFor('phone')}
            </div>
          </div>

          <div className="form-grid form-grid--three">
            <div className="field">
              <label htmlFor="profile-dateOfBirth">Date of birth</label>
              <input {...inputProps('dateOfBirth')} type="date" max={new Date().toISOString().slice(0, 10)} />
              {errorFor('dateOfBirth')}
            </div>
            <div className="field">
              <label htmlFor="profile-gender">Gender</label>
              <select {...inputProps('gender')}>
                <option value="">Not specified</option>
                <option value="FEMALE">Female</option>
                <option value="MALE">Male</option>
                <option value="OTHER">Other</option>
              </select>
              {errorFor('gender')}
            </div>
            <div className="field">
              <label htmlFor="profile-bloodGroup">Blood group</label>
              <select {...inputProps('bloodGroup')}>
                {BLOOD_GROUPS.map((group) => (
                  <option key={group || 'none'} value={group}>{group || 'Not specified'}</option>
                ))}
              </select>
              {errorFor('bloodGroup')}
            </div>
          </div>

          <div className="field">
            <label htmlFor="profile-address">Address</label>
            <textarea {...inputProps('address')} rows="3" autoComplete="street-address" placeholder="House, street, city, PIN" />
            {errorFor('address')}
          </div>

          <div className="form-grid">
            <div className="field">
              <label htmlFor="profile-emergencyContactName">Emergency contact name</label>
              <input {...inputProps('emergencyContactName')} type="text" placeholder="e.g. Ravi Rao" />
              {errorFor('emergencyContactName')}
            </div>
            <div className="field">
              <label htmlFor="profile-emergencyContactPhone">Emergency contact phone</label>
              <input {...inputProps('emergencyContactPhone')} type="tel" placeholder="9876511111" />
              {errorFor('emergencyContactPhone')}
            </div>
          </div>

          <div className="form-actions">
            <button type="submit" className="btn btn--primary" disabled={saving}>
              {saving ? 'Saving…' : 'Save changes'}
            </button>
            <button
              type="button"
              className="btn btn--ghost"
              onClick={() => { setFieldErrors({}); setSaveError(''); setSaveNotice(''); loadProfile(); }}
              disabled={saving}
            >
              Reset
            </button>
          </div>
        </form>
      </div>

      <div className="card">
        <div className="card__header">
          <h2 className="card__title">Change password</h2>
          <p className="card__subtitle">Choose a new password with at least 8 characters, including a letter and a number.</p>
        </div>

        <Alert type="error">{passwordError}</Alert>
        <Alert type="success">{passwordNotice}</Alert>

        <form className="form" onSubmit={handlePasswordSubmit} noValidate>
          <div className="field">
            <label htmlFor="password-currentPassword">Current password</label>
            <input {...passwordInputProps('currentPassword')} type="password" autoComplete="current-password" />
            {passwordErrorFor('currentPassword')}
          </div>
          <div className="form-grid">
            <div className="field">
              <label htmlFor="password-newPassword">New password</label>
              <input {...passwordInputProps('newPassword')} type="password" autoComplete="new-password" />
              {passwordErrorFor('newPassword')}
            </div>
            <div className="field">
              <label htmlFor="password-confirmPassword">Confirm new password</label>
              <input {...passwordInputProps('confirmPassword')} type="password" autoComplete="new-password" />
              {passwordErrorFor('confirmPassword')}
            </div>
          </div>
          <div className="form-actions">
            <button type="submit" className="btn btn--primary" disabled={changingPassword}>
              {changingPassword ? 'Updating…' : 'Update password'}
            </button>
          </div>
        </form>
      </div>
    </section>
  );
}
