import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import Alert from '../../components/Alert.jsx';
import { useAuth } from '../../context/AuthContext.jsx';
import { fetchMyProfile } from '../../services/patientService.js';
import { getErrorMessage } from '../../utils/apiError.js';
import { formatDateOnly, formatDateTime } from '../../utils/format.js';
import { ROLE_LABELS } from '../../utils/roleHome.js';

export default function PatientDashboardPage() {
  const { user } = useAuth();
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadProfile = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setProfile(await fetchMyProfile());
    } catch (err) {
      setError(getErrorMessage(err, 'Unable to load your profile.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadProfile();
  }, [loadProfile]);

  return (
    <section className="stack">
      <header className="page-head">
        <p className="eyebrow">Patient Portal</p>
        <h1>Welcome, {user.fullName}</h1>
        <p className="page-head__subtitle">
          Your MediQueue account is active. Your patient profile below is loaded live from the
          hospital database.
        </p>
      </header>

      {loading && (
        <div className="card loading-row" role="status">
          <span className="spinner" aria-hidden="true" />
          <span>Loading your profile…</span>
        </div>
      )}

      {!loading && error && (
        <div className="stack-sm">
          <Alert type="error">{error}</Alert>
          <div>
            <button type="button" className="btn btn--ghost" onClick={loadProfile}>Try again</button>
          </div>
        </div>
      )}

      {!loading && !error && profile && (
        <>
          <div className="card">
            <div className="card__header card__header--row">
              <div>
                <h2 className="card__title">Patient profile</h2>
                <p className="card__subtitle">Used for appointments, tokens and emergency contact.</p>
              </div>
              <Link to="/patient/profile" className="btn btn--primary">Edit profile</Link>
            </div>
            <dl className="detail-list detail-list--grid">
              <div><dt>Full name</dt><dd>{profile.fullName}</dd></div>
              <div><dt>Email</dt><dd>{profile.email}</dd></div>
              <div><dt>Phone</dt><dd>{profile.phone || 'Not provided'}</dd></div>
              <div><dt>Date of birth</dt><dd>{formatDateOnly(profile.dateOfBirth)}</dd></div>
              <div><dt>Gender</dt><dd>{profile.gender ? profile.gender.charAt(0) + profile.gender.slice(1).toLowerCase() : 'Not provided'}</dd></div>
              <div><dt>Blood group</dt><dd>{profile.bloodGroup || 'Not provided'}</dd></div>
              <div className="detail-list__wide"><dt>Address</dt><dd>{profile.address || 'Not provided'}</dd></div>
              <div><dt>Emergency contact</dt><dd>{profile.emergencyContactName || 'Not provided'}</dd></div>
              <div><dt>Emergency phone</dt><dd>{profile.emergencyContactPhone || 'Not provided'}</dd></div>
            </dl>
          </div>

          <div className="card">
            <h2 className="card__title">Account</h2>
            <dl className="detail-list detail-list--grid">
              <div>
                <dt>Role</dt>
                <dd><span className="role-badge role-badge--patient">{ROLE_LABELS[user.role] || user.role}</span></dd>
              </div>
              <div><dt>Profile member since</dt><dd>{formatDateTime(profile.createdAt)}</dd></div>
              <div><dt>Last profile update</dt><dd>{formatDateTime(profile.updatedAt)}</dd></div>
            </dl>
            <p className="card__text card__text--muted">
              Book, reschedule or cancel consultations from Find Care and My Appointments. Every
              booking issues a digital token with a secure QR code in My Tokens, which you can show
              at reception or the self-service kiosk to check in. Live queue tracking will appear
              on this dashboard as later MediQueue phases are connected.
            </p>
            <div className="btn-row">
              <Link to="/patient/find-care" className="btn btn--primary btn--sm">Book an appointment</Link>
              <Link to="/patient/appointments" className="btn btn--ghost btn--sm">My appointments</Link>
              <Link to="/patient/tokens" className="btn btn--ghost btn--sm">My tokens</Link>
            </div>
          </div>
        </>
      )}
    </section>
  );
}
