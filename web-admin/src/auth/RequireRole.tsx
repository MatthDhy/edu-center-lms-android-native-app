import { Navigate, Outlet, useLocation } from 'react-router-dom';
import type { Role } from '@/api/types';
import { getPortalHome, useAuth } from './AuthProvider';

export function RequireRole({ allowed }: { allowed: Role[] }) {
  const { isAuthenticated, user, mustChangePassword } = useAuth();
  const location = useLocation();

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace state={{ from: location }} />;
  }

  if (user.role === 'STUDENT') {
    return <Navigate to="/login" replace />;
  }

  if (mustChangePassword) {
    return <Navigate to="/change-password?forced=1" replace />;
  }

  if (!allowed.includes(user.role)) {
    return <Navigate to={getPortalHome(user.role)} replace />;
  }

  return <Outlet />;
}
