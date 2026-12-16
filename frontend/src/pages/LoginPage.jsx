import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import AccessibilityControls from '../components/AccessibilityControls.jsx';
import Alert from '../components/Alert.jsx';
import BrandMark from '../components/BrandMark.jsx';
import SkipLink from '../components/SkipLink.jsx';
import { useAuth } from '../context/AuthContext.jsx';
import { useTranslation } from '../context/PreferencesContext.jsx';
import { getErrorMessage, getFieldErrors } from '../utils/apiError.js';
import { roleHome } from '../utils/roleHome.js';

export default function LoginPage() {
  const { isAuthenticated, user, login } = useAuth();
  const t = useTranslation();
  const navigate = useNavigate();
  const [form, setForm] = useState({ email: '', password: '' });
  const [fieldErrors, setFieldErrors] = useState({});
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  if (isAuthenticated) {
    return <Navigate to={roleHome(user.role)} replace />;
  }

  const handleChange = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    const errors = {};
    if (!form.email.trim()) {
      errors.email = t('login.emailRequired');
    }
    if (!form.password) {
      errors.password = t('login.passwordRequired');
    }
    setFieldErrors(errors);
    setError('');
    if (Object.keys(errors).length > 0) {
      return;
    }

    setSubmitting(true);
    try {
      const loggedIn = await login({ email: form.email.trim(), password: form.password });
      navigate(roleHome(loggedIn.role), { replace: true });
    } catch (err) {
      setFieldErrors(getFieldErrors(err));
      setError(getErrorMessage(err, t('login.errorDefault')));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-shell">
      <SkipLink />
      <div className="auth-wrap">
        <div className="auth-toolbar">
          <AccessibilityControls />
        </div>
        <main className="auth-card" id="main-content" tabIndex={-1}>
          <Link to="/" className="brand auth-card__brand">
            <BrandMark />
            <span className="brand-name">MediQueue</span>
          </Link>
          <h1>{t('login.title')}</h1>
          <p className="auth-card__subtitle">{t('login.subtitle')}</p>

          <Alert type="error">{error}</Alert>

          <form className="form" onSubmit={handleSubmit} noValidate>
            <div className="field">
              <label htmlFor="login-email">{t('login.emailLabel')}</label>
              <input
                id="login-email"
                name="email"
                type="email"
                autoComplete="email"
                value={form.email}
                onChange={handleChange}
                aria-invalid={Boolean(fieldErrors.email)}
                aria-describedby={fieldErrors.email ? 'login-email-error' : undefined}
                placeholder={t('login.emailPlaceholder')}
              />
              {fieldErrors.email && (
                <p className="field__error" id="login-email-error">{fieldErrors.email}</p>
              )}
            </div>

            <div className="field">
              <label htmlFor="login-password">{t('login.passwordLabel')}</label>
              <input
                id="login-password"
                name="password"
                type="password"
                autoComplete="current-password"
                value={form.password}
                onChange={handleChange}
                aria-invalid={Boolean(fieldErrors.password)}
                aria-describedby={fieldErrors.password ? 'login-password-error' : undefined}
                placeholder={t('login.passwordPlaceholder')}
              />
              {fieldErrors.password && (
                <p className="field__error" id="login-password-error">{fieldErrors.password}</p>
              )}
            </div>

            <button type="submit" className="btn btn--primary btn--block" disabled={submitting}>
              {submitting ? t('login.submitting') : t('login.submit')}
            </button>
          </form>

          <p className="auth-card__switch">
            {t('login.switchLabel')} <Link to="/register">{t('login.switchLink')}</Link>
          </p>

          <details className="auth-hint">
            <summary>{t('login.demoSummary')}</summary>
            <ul>
              <li><strong>{t('login.demoAdmin')}</strong>: admin@mediqueue.test / Admin@1234</li>
              <li><strong>{t('login.demoReception')}</strong>: ravi.reception@mediqueue.test / Staff@1234</li>
              <li><strong>{t('login.demoPatient')}</strong>: asha.rao@example.com / Patient@1234</li>
            </ul>
            <p>{t('login.demoNote')}</p>
          </details>
        </main>
      </div>
    </div>
  );
}
