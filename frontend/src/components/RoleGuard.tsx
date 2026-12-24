import { Navigate, Outlet, useLocation } from 'react-router'

interface RoleGuardProps {
  signedIn: boolean
  allowed: boolean
}

export function RoleGuard({ signedIn, allowed }: RoleGuardProps) {
  const { pathname } = useLocation()
  if (!signedIn) return <Navigate to="/login" state={{ from: pathname }} replace />
  if (!allowed) return <Navigate to="/" state={{ denied: true }} replace />
  return <Outlet />
}
