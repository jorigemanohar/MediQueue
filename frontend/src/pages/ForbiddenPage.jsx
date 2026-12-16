import { Link } from 'react-router-dom';
import BrandMark from '../components/BrandMark.jsx';
import { useAuth } from '../context/AuthContext.jsx';
import { roleHome } from '../utils/roleHome.js';

export default function ForbiddenPage() {
  const { isAuthenticated, user } = useAuth();

  return (
    <div className="auth-shell">
      <main className="auth-card auth-card--centered">
        <span className="status-code" aria-hidden="true">403</span>
        <h1>Access restricted</h1>
        <p className="auth-card__subtitle">
          Your account does not have permission to open this page. Each MediQueue portal is
          limited to its own role.
        </p>
        <div className="auth-card__actions">
          {isAuthenticated ? (
            <Link to={roleHome(user.role)} className="btn btn--primary">Go to my portal</Link>
          ) : (
            <Link to="/login" className="btn btn--primary">Sign in</Link>
          )}
          <Link to="/" className="btn btn--ghost">Back to home</Link>
        </div>
        <div className="auth-card__foot">
          <BrandMark />
          <span>MediQueue</span>
        </div>
      </main>
    </div>
  );
}
