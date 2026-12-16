import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import AccessibilityControls from '../components/AccessibilityControls.jsx';
import BrandMark from '../components/BrandMark.jsx';
import SkipLink from '../components/SkipLink.jsx';
import { useAuth } from '../context/AuthContext.jsx';
import { useTranslation } from '../context/PreferencesContext.jsx';
import useUnreadNotifications from '../hooks/useUnreadNotifications.js';
import { ROLE_LABELS } from '../utils/roleHome.js';

const NAV_BY_ROLE = {
  PATIENT: [
    { to: '/patient', labelKey: 'shell.nav.dashboard', end: true },
    { to: '/patient/find-care', labelKey: 'shell.nav.findCare' },
    { to: '/patient/appointments', labelKey: 'shell.nav.myAppointments' },
    { to: '/patient/tokens', labelKey: 'shell.nav.myTokens' },
    { to: '/patient/service-tokens', labelKey: 'shell.nav.serviceTokens' },
    { to: '/patient/profile', labelKey: 'shell.nav.myProfile' },
    { to: '/notifications', labelKey: 'shell.nav.notifications' },
  ],
  ADMIN: [
    { to: '/admin/users', labelKey: 'shell.nav.usersAccess' },
    { to: '/admin/hospitals', labelKey: 'shell.nav.hospitalsBranches' },
    { to: '/admin/departments', labelKey: 'shell.nav.departments' },
    { to: '/admin/doctors', labelKey: 'shell.nav.doctorsSchedules' },
    { to: '/admin/analytics', labelKey: 'shell.nav.analytics' },
    { to: '/admin/audit-logs', labelKey: 'shell.nav.auditTrail' },
    { to: '/notifications', labelKey: 'shell.nav.notifications' },
  ],
  DOCTOR: [
    { to: '/doctor/appointments', labelKey: 'shell.nav.myAppointments' },
    { to: '/doctor/queue', labelKey: 'shell.nav.liveQueue' },
    { to: '/doctor/service-orders', labelKey: 'shell.nav.serviceOrders' },
    { to: '/notifications', labelKey: 'shell.nav.notifications' },
  ],
  RECEPTIONIST: [
    { to: '/reception/appointments', labelKey: 'shell.nav.appointments' },
    { to: '/reception/check-in', labelKey: 'shell.nav.checkInTokens' },
    { to: '/reception/queue', labelKey: 'shell.nav.liveQueues' },
    { to: '/notifications', labelKey: 'shell.nav.notifications' },
  ],
  LAB_STAFF: [
    { to: '/lab/queue', labelKey: 'shell.nav.labQueue' },
    { to: '/notifications', labelKey: 'shell.nav.notifications' },
  ],
  PHARMACY_STAFF: [
    { to: '/pharmacy/queue', labelKey: 'shell.nav.pharmacyQueue' },
    { to: '/notifications', labelKey: 'shell.nav.notifications' },
  ],
};

function initialsOf(name) {
  return (name || '?')
    .split(/\s+/)
    .filter(Boolean)
    .map((part) => part[0])
    .slice(0, 2)
    .join('')
    .toUpperCase();
}

function badgeText(count) {
  return count > 99 ? '99+' : String(count);
}

export default function AppLayout() {
  const { user, logout } = useAuth();
  const t = useTranslation();
  const navigate = useNavigate();
  const { unread } = useUnreadNotifications();
  const links = NAV_BY_ROLE[user.role] || [{ to: '/portal', labelKey: 'shell.nav.portal' }];

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="app-shell">
      <SkipLink />
      <aside className="sidebar">
        <Link to="/" className="brand sidebar__brand">
          <BrandMark />
          <span className="brand-name">MediQueue</span>
        </Link>
        <nav className="sidebar__nav" aria-label={t('shell.navLabel')}>
          {links.map((link) => (
            <NavLink
              key={link.to}
              to={link.to}
              end={link.end}
              className={({ isActive }) => `nav-link${isActive ? ' nav-link--active' : ''}`}
            >
              {t(link.labelKey)}
              {link.to === '/notifications' && unread > 0 && (
                <span className="nav-badge" aria-label={t('shell.unread', { count: unread })}>
                  {badgeText(unread)}
                </span>
              )}
            </NavLink>
          ))}
        </nav>
        <p className="sidebar__foot">{t('shell.sidebarFoot')}</p>
      </aside>

      <div className="app-body">
        <header className="app-topbar">
          <div className="user-chip">
            <span className="user-chip__avatar" aria-hidden="true">{initialsOf(user.fullName)}</span>
            <span className="user-chip__meta">
              <span className="user-chip__name">{user.fullName}</span>
              <span className={`role-badge role-badge--${user.role.toLowerCase()}`}>
                {ROLE_LABELS[user.role] || user.role}
              </span>
            </span>
          </div>
          <div className="topbar-actions">
            <AccessibilityControls />
            <Link
              to="/notifications"
              className="notif-link"
              aria-label={
                unread > 0
                  ? t('shell.notificationsUnread', { count: unread })
                  : t('shell.notificationsNone')
              }
            >
              <svg
                viewBox="0 0 24 24"
                width="18"
                height="18"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                strokeLinejoin="round"
                aria-hidden="true"
              >
                <path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" />
                <path d="M13.73 21a2 2 0 0 1-3.46 0" />
              </svg>
              <span>{t('shell.notifications')}</span>
              {unread > 0 && <span className="notif-badge">{badgeText(unread)}</span>}
            </Link>
            <button type="button" className="btn btn--ghost" onClick={handleLogout}>
              {t('shell.logout')}
            </button>
          </div>
        </header>

        <main className="app-content" id="main-content" tabIndex={-1}>
          <Outlet />
        </main>
      </div>
    </div>
  );
}
