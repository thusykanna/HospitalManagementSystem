import { Route, Routes } from 'react-router'
import { RootLayout } from './components/RootLayout'
import { NotFoundPage } from './pages/NotFoundPage'
import { WelcomePage } from './pages/WelcomePage'
import { WorkspacePage } from './pages/WorkspacePage'
import { workspaces } from './workspaces'

export default function App() {
  return (
    <Routes>
      <Route element={<RootLayout />}>
        <Route index element={<WelcomePage />} />
        {workspaces.map((workspace) => (
          <Route
            key={workspace.path}
            path={workspace.path}
            element={<WorkspacePage workspace={workspace} />}
          />
        ))}
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
