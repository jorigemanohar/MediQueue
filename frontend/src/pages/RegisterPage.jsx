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

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_PATTERN = /^[0-9+() -]{7,20}$/;

const INITIAL_FORM = {
  fullName: '',
  email: '',
  phone: '',
  password: '',
  confirmPassword: '',
};

function validate(form, t) {
  const errors = {};
  if (!form.fullName.trim()) {
    errors.fullName = t('register.err.fullNameRequired');
  } else if (form.fullName.trim().length > 120) {
    errors.fullName = t('register.err.fullNameMax');
  }
  if (!form.email.trim()) {
    errors.email = t('register.err.emailRequired');
  } else if (!EMAIL_PATTERN.test(form.email.trim())) {
    errors.email = t('register.err.emailInvalid');
  }
  if (form.phone.trim() && !PHONE_PATTERN.test(form.phone.trim())) {
    errors.phone = t('register.err.phone');
  }
  if (!form.password) {
    errors.password = t('register.err.passwordRequired');
  } else if (form.password.length < 8) {
    errors.password = t('register.err.passwordMin');
  } else if (form.password.length > 72) {
    errors.password = t('register.err.passwordMax');
  } else if (!/(?=.*[A-Za-z])(?=.*\d)/.test(form.password)) {
    errors.password = t('register.err.passwordComplexity');
  }
  if (form.confirmPassword !== form.password) {
    errors.confirmPassword = t('register.err.passwordMatch');
  }
  return errors;
}

export default function RegisterPage() {
  const { isAuthenticated, user, register } = useAuth();
  const t = useTranslation();
  const navigate = useNavigate();
  const [form, setForm] = useState(INITIAL_FORM);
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
    const errors = validate(form, t);
    setFieldErrors(errors);
    setError('');
    if (Object.keys(errors).length > 0) {
      return;
    }

    setSubmitting(true);
    try {
      const created = await register({
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        phone: form.phone.trim(),
        password: form.password,
      });
      navigate(roleHome(created.role), { replace: true });
    } catch (err) {
      setFieldErrors(getFieldErrors(err));
      setError(getErrorMessage(err, t('register.errorDefault')));
    } finally {
      setSubmitting(false);
    }
  };

  const fieldProps = (name) => ({
    id: `register-${name}`,
    name,
    value: form[name],
    onChange: handleChange,
    'aria-invalid': Boolean(fieldErrors[name]),
    'aria-describedby': fieldErrors[name] ? `register-${name}-error` : undefined,
  });

  const fieldError = (name) => (
    fieldErrors[name] ? (
      <p className="field__error" id={`register-${name}-error`}>{fieldErrors[name]}</p>
    ) : null
  );

  return (
    <div className="auth-shell">
      <SkipLink />
      <div className="auth-wrap auth-wrap--wide">
        <div className="auth-toolbar">
          <AccessibilityControls />
        </div>
        <main className="auth-card auth-card--wide" id="main-content" tabIndex={-1}>
          <Link to="/" className="brand auth-card__brand">
            <BrandMark />
            <span className="brand-name">MediQueue</span>
          </Link>
          <h1>{t('register.title')}</h1>
          <p className="auth-card__subtitle">{t('register.subtitle')}</p>

          <Alert type="error">{error}</Alert>

          <form className="form" onSubmit={handleSubmit} noValidate>
            <div className="field">
              <label htmlFor="register-fullName">{t('register.fullName')}</label>
              <input
                {...fieldProps('fullName')}
                type="text"
                autoComplete="name"
                placeholder={t('register.fullNamePlaceholder')}
              />
              {fieldError('fullName')}
            </div>

            <div className="form-grid">
              <div className="field">
                <label htmlFor="register-email">{t('register.email')}</label>
                <input
                  {...fieldProps('email')}
                  type="email"
                  autoComplete="email"
                  placeholder={t('register.emailPlaceholder')}
                />
                {fieldError('email')}
              </div>

              <div className="field">
                <label htmlFor="register-phone">
                  {t('register.phone')}{' '}
                  <span className="field__optional">{t('register.phoneOptional')}</span>
                </label>
                <input
                  {...fieldProps('phone')}
                  type="tel"
                  autoComplete="tel"
                  placeholder={t('register.phonePlaceholder')}
                />
                {fieldError('phone')}
              </div>
            </div>

            <div className="form-grid">
              <div className="field">
                <label htmlFor="register-password">{t('register.password')}</label>
                <input
                  {...fieldProps('password')}
                  type="password"
                  autoComplete="new-password"
                  placeholder={t('register.passwordPlaceholder')}
                />
                {fieldErrors.password ? fieldError('password') : (
                  <p className="field__hint">{t('register.passwordHint')}</p>
                )}
              </div>

              <div className="field">
                <label htmlFor="register-confirmPassword">{t('register.confirmPassword')}</label>
                <input
                  {...fieldProps('confirmPassword')}
                  type="password"
                  autoComplete="new-password"
                  placeholder={t('register.confirmPasswordPlaceholder')}
                />
                {fieldError('confirmPassword')}
              </div>
            </div>

            <button type="submit" className="btn btn--primary btn--block" disabled={submitting}>
              {submitting ? t('register.submitting') : t('register.submit')}
            </button>
          </form>

          <p className="auth-card__switch">
            {t('register.switchLabel')} <Link to="/login">{t('register.switchLink')}</Link>
          </p>
        </main>
      </div>
    </div>
  );
}
