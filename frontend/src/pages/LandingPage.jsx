import { Link, useNavigate } from 'react-router-dom';
import AccessibilityControls from '../components/AccessibilityControls.jsx';
import BrandMark from '../components/BrandMark.jsx';
import SkipLink from '../components/SkipLink.jsx';
import SystemStatusCard from '../components/SystemStatusCard.jsx';
import { useAuth } from '../context/AuthContext.jsx';
import { useTranslation } from '../context/PreferencesContext.jsx';
import { roleHome } from '../utils/roleHome.js';

export default function LandingPage() {
  const { isAuthenticated, user } = useAuth();
  const t = useTranslation();
  const navigate = useNavigate();

  return (
    <div className="page">
      <SkipLink />
      <header className="topbar">
        <div className="brand">
          <BrandMark />
          <span className="brand-name">MediQueue</span>
        </div>
        <div className="topbar__tools">
          <nav className="topnav" aria-label={t('nav.main')}>
            <Link to="/kiosk" className="btn btn--ghost btn--sm">{t('nav.kioskCheckIn')}</Link>
            <Link to="/queue-display" className="btn btn--ghost btn--sm">{t('nav.liveQueueDisplay')}</Link>
            <Link to="/service-display" className="btn btn--ghost btn--sm">{t('nav.serviceDisplay')}</Link>
            {isAuthenticated ? (
              <>
                <span className="topnav__user">
                  {t('nav.signedInAs')} <strong>{user.fullName}</strong>
                </span>
                <button
                  type="button"
                  className="btn btn--primary btn--sm"
                  onClick={() => navigate(roleHome(user.role))}
                >
                  {t('nav.openDashboard')}
                </button>
              </>
            ) : (
              <>
                <Link to="/login" className="btn btn--ghost btn--sm">{t('nav.signIn')}</Link>
                <Link to="/register" className="btn btn--primary btn--sm">{t('nav.register')}</Link>
              </>
            )}
          </nav>
          <AccessibilityControls showVoice />
        </div>
      </header>

      <main className="hero" id="main-content" tabIndex={-1}>
        <section className="hero-copy">
          <p className="eyebrow">{t('landing.eyebrow')}</p>
          <h1>{t('landing.title')}</h1>
          <p className="lead">{t('landing.lead')}</p>
          <ul className="hero-points">
            <li>{t('landing.point1')}</li>
            <li>{t('landing.point2')}</li>
            <li>{t('landing.point3')}</li>
          </ul>
          <p className="hero-note">
            <strong>{t('landing.phaseTitle')}</strong> {t('landing.phaseBody')}
          </p>
        </section>

        <SystemStatusCard />
      </main>

      <footer className="site-footer">
        {t('common.footer.full')}
      </footer>
    </div>
  );
}
