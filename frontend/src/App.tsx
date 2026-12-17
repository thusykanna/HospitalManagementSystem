import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { useState } from 'react'
import { Route, Routes } from 'react-router'
import { RoleGuard } from './components/RoleGuard'
import { RootLayout } from './components/RootLayout'
import { NotFoundPage } from './pages/NotFoundPage'
import { WelcomePage } from './pages/WelcomePage'
import { WorkspacePage } from './pages/WorkspacePage'
import { loadPreviewRoles, workspaces, type Role } from './workspaces'

interface AppProps {
  loadRoles?: (signal: AbortSignal) => Promise<readonly Role[]>
}

export default function App({ loadRoles = loadPreviewRoles }: AppProps) {
  // Keep the cache across navigation, but isolate separate app instances and tests.
  const [client] = useState(() => new QueryClient({
    defaultOptions: { queries: { retry: false } },
  }))

  return (
    <QueryClientProvider client={client}>
      <Routes>
        <Route element={<RootLayout />}>
          <Route index element={<WelcomePage />} />
          {workspaces.map((workspace) => (
            <Route
              key={workspace.path}
              element={<RoleGuard required={workspace.requiredRole} loadRoles={loadRoles} />}
            >
              <Route path={workspace.path} element={<WorkspacePage workspace={workspace} />} />
            </Route>
          ))}
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Routes>
    </QueryClientProvider>
  )
}
