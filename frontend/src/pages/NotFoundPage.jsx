import { Link } from 'react-router-dom';
import BrandMark from '../components/BrandMark.jsx';
import { useAuth } from '../context/AuthContext.jsx';
import { roleHome } from '../utils/roleHome.js';

export default function NotFoundPage() {
  const { isAuthenticated, user } = useAuth();

  return (
    <div className="auth-shell">
      <main className="auth-card auth-card--centered">
        <span className="status-code" aria-hidden="true">404</span>
        <h1>Page not found</h1>
        <p className="auth-card__subtitle">
          The page you are looking for does not exist or may have moved.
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
