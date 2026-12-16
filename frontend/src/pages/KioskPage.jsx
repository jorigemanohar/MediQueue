import { useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import AccessibilityControls from '../components/AccessibilityControls.jsx';
import Alert from '../components/Alert.jsx';
import BrandMark from '../components/BrandMark.jsx';
import SkipLink from '../components/SkipLink.jsx';
import { useTranslation } from '../context/PreferencesContext.jsx';
import { kioskCheckIn } from '../services/tokenService.js';
import { getErrorMessage } from '../utils/apiError.js';
import { formatDateLong, formatDateTime } from '../utils/format.js';

export default function KioskPage() {
  const t = useTranslation();
  const [payload, setPayload] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState(null);
  const inputRef = useRef(null);

  const focusInput = () => {
    window.requestAnimationFrame(() => {
      inputRef.current?.focus();
    });
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError('');
    const value = payload.trim();
    if (!value) {
      setError(t('kiosk.errorEmpty'));
      return;
    }
    setBusy(true);
    try {
      const data = await kioskCheckIn(value);
      setResult(data);
      setPayload('');
    } catch (err) {
      setResult(null);
      setError(getErrorMessage(err, t('kiosk.errorDefault')));
    } finally {
      setBusy(false);
    }
  };

  const reset = () => {
    setResult(null);
    setError('');
    setPayload('');
    focusInput();
  };

  return (
    <div className="kiosk-page">
      <SkipLink />
      <header className="kiosk-topbar">
        <Link to="/" className="brand">
          <BrandMark />
          <span className="brand-name">MediQueue</span>
        </Link>
        <span className="kiosk-topbar__label">{t('kiosk.topbarLabel')}</span>
        <div className="topbar__tools">
          <Link to="/login" className="btn btn--ghost btn--sm">{t('kiosk.staffSignIn')}</Link>
          <AccessibilityControls />
        </div>
      </header>

      <main className="kiosk-main" id="main-content" tabIndex={-1}>
        {result ? (
          <section className="kiosk-card kiosk-card--result" aria-live="polite">
            <p className="eyebrow">{t('kiosk.confirmed')}</p>
            <p className="kiosk-token-label">{t('kiosk.yourToken')}</p>
            <p className="kiosk-token-number">{result.tokenNumber}</p>
            <p className="kiosk-message">{result.message}</p>

            <dl className="kiosk-meta">
              <div><dt>{t('kiosk.meta.doctor')}</dt><dd>{result.doctorName}</dd></div>
              <div><dt>{t('kiosk.meta.department')}</dt><dd>{result.departmentName}</dd></div>
              <div><dt>{t('kiosk.meta.branch')}</dt><dd>{result.branchName}</dd></div>
              <div><dt>{t('kiosk.meta.hospital')}</dt><dd>{result.hospitalName}</dd></div>
              <div><dt>{t('kiosk.meta.date')}</dt><dd>{formatDateLong(result.tokenDate)}</dd></div>
              <div><dt>{t('kiosk.meta.checkedInAt')}</dt><dd>{formatDateTime(result.checkedInAt)}</dd></div>
            </dl>

            <p className="kiosk-note">{t('kiosk.keepTokenNote')}</p>
            <button type="button" className="btn btn--primary kiosk-btn" onClick={reset}>
              {t('kiosk.nextPatient')}
            </button>
          </section>
        ) : (
          <section className="kiosk-card">
            <p className="eyebrow">{t('kiosk.eyebrow')}</p>
            <h1 className="kiosk-title">{t('kiosk.title')}</h1>
            <p className="kiosk-subtitle">
              {t('kiosk.subtitlePrefix')} <strong>{t('kiosk.myTokens')}</strong> {t('kiosk.subtitleSuffix')}
            </p>

            <Alert type="error">{error}</Alert>

            <form className="kiosk-form" onSubmit={handleSubmit} noValidate>
              <label htmlFor="kiosk-payload" className="kiosk-label">{t('kiosk.payloadLabel')}</label>
              <input
                id="kiosk-payload"
                ref={inputRef}
                className="kiosk-input"
                type="text"
                value={payload}
                onChange={(event) => setPayload(event.target.value)}
                placeholder="MQ1.…"
                autoComplete="off"
                spellCheck="false"
                maxLength={512}
                disabled={busy}
                autoFocus
              />
              <button
                type="submit"
                className="btn btn--primary kiosk-btn"
                disabled={busy || !payload.trim()}
              >
                {busy ? t('kiosk.checkingIn') : t('kiosk.checkIn')}
              </button>
            </form>

            <p className="kiosk-note">{t('kiosk.qrNote')}</p>
          </section>
        )}
      </main>

      <footer className="site-footer kiosk-footer">
        {t('common.footer.short')}
      </footer>
    </div>
  );
}
