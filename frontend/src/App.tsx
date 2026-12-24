import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { useState } from 'react'
import { Navigate, Route, Routes, useLocation } from 'react-router'
import { RoleGuard } from './components/RoleGuard'
import { RootLayout } from './components/RootLayout'
import { AuthPage } from './pages/AuthPage'
import { DiscoveryPage } from './pages/DiscoveryPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { WelcomePage } from './pages/WelcomePage'
import { WorkspacePage } from './pages/WorkspacePage'
import { useSession } from './useSession'
import { workspaces } from './workspaces'

export default function App() {
  const [client] = useState(() => new QueryClient({
    defaultOptions: { queries: { retry: false } },
  }))
  return <QueryClientProvider client={client}><AppRoutes /></QueryClientProvider>
}

function AppRoutes() {
  const auth = useSession()
  const location = useLocation()
  const allowed = workspaces.filter(({ requiredRole }) => requiredRole === 'PATIENT'
    ? auth.user?.roles.includes('PATIENT')
    : auth.membership?.roles.includes(requiredRole))
  // Only redirect to a known, permitted route after signing in.
  const intended = allowed.find(item => item.path === location.state?.from)
  const destination = intended?.path ?? allowed[0]?.path ?? '/'

  return (
    <Routes>
      <Route element={<RootLayout auth={auth} allowed={allowed} />}>
        <Route index element={auth.user
          ? <WelcomePage allowed={allowed} />
          : <Navigate to="/login" replace />} />
        <Route path="/login" element={auth.user
          ? <Navigate to={destination} replace />
          : <AuthPage key="login" mode="login" signIn={auth.signIn} />} />
        <Route path="/register" element={auth.user
          ? <Navigate to={destination} replace />
          : <AuthPage key="register" mode="register" signIn={auth.signIn} />} />
        <Route path="/hospitals" element={<DiscoveryPage />} />
        <Route path="/hospitals/:hospitalId" element={<DiscoveryPage />} />
        <Route path="/hospitals/:hospitalId/departments/:departmentId" element={<DiscoveryPage />} />
        <Route path="/hospitals/:hospitalId/departments/:departmentId/doctors/:doctorId" element={<DiscoveryPage />} />
        {workspaces.map(workspace => (
          <Route key={workspace.path} element={
            <RoleGuard signedIn={!!auth.user} allowed={allowed.includes(workspace)} />
          }>
            <Route path={workspace.path} element={workspace.requiredRole === 'PATIENT'
              ? <DiscoveryPage />
              : <WorkspacePage workspace={workspace} />} />
          </Route>
        ))}
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
