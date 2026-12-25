import { Link, NavLink, Outlet, useNavigate } from 'react-router'
import type { Auth } from '../useSession'
import type { Workspace } from '../workspaces'
import { ErrorMessage, LoadingMessage } from './RequestFeedback'

export function RootLayout({ auth, allowed }: { auth: Auth, allowed: Workspace[] }) {
  const memberships = auth.user?.hospitalMemberships ?? []
  const navigate = useNavigate()

  return (
    <div className="flex min-h-svh flex-col">
      <a className="skip-link" href="#main-content">Skip to content</a>
      <header className="site-header">
        <div className="page-width flex flex-wrap items-center justify-between gap-4 py-5">
          <Link className="brand" to="/" aria-label="QLess Hospital home">
            <span className="brand-mark" aria-hidden="true">Q</span>
            <span>QLess <span className="font-normal">Hospital</span></span>
          </Link>
          {!auth.user && !auth.checking && !auth.error && (
            <nav aria-label="Main navigation" className="flex items-center gap-2">
              <NavLink className="nav-link" to="/hospitals">Find a doctor</NavLink>
              <NavLink className="nav-link" to="/login">Sign in</NavLink>
            </nav>
          )}
          {auth.user && (
            <nav aria-label="Main navigation" className="flex flex-wrap items-center gap-1">
              {memberships.length > 1 && (
                <label className="text-sm">Hospital
                  <select className="ml-2 max-w-44 rounded border border-line p-2"
                    value={auth.membership?.hospitalId}
                    onChange={event => auth.setHospital(event.target.value)}>
                    {memberships.map(({ hospitalId }) => (
                      <option key={hospitalId} value={hospitalId}>{hospitalId}</option>
                    ))}
                  </select>
                </label>
              )}
              {allowed.map(workspace => (
                <NavLink key={workspace.path} to={workspace.path}
                  className={({ isActive }) => isActive ? 'nav-link nav-link-active' : 'nav-link'}>
                  {workspace.label}
                </NavLink>
              ))}
            </nav>
          )}
          {(auth.user || auth.error) && (
            <button className="return-link cursor-pointer" onClick={() => {
              auth.signOut()
              navigate('/login', { replace: true })
            }}>Sign out</button>
          )}
        </div>
      </header>
      <main id="main-content" tabIndex={-1} className="page-width flex-1 py-10 sm:py-14">
        {auth.checking ? <LoadingMessage label="Checking access…" />
          : auth.error ? <ErrorMessage error={auth.error} onRetry={auth.retry} />
          : <Outlet />}
      </main>
      <footer className="site-footer">
        <div className="page-width flex flex-wrap justify-between gap-3 py-5 text-sm">
          <span className="font-semibold">QLess Hospital</span>
          <span>Patient and staff portal</span>
        </div>
      </footer>
    </div>
  )
}
