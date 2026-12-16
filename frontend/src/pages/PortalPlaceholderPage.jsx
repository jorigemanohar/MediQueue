import { Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import { roleHome } from '../utils/roleHome.js';

export default function PortalPlaceholderPage() {
  const { user } = useAuth();
  return <Navigate to={roleHome(user.role)} replace />;
}
