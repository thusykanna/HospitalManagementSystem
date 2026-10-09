import { Link, NavLink, Outlet } from 'react-router'
import { workspaces } from '../workspaces'

export function RootLayout() {
  return (
    <div className="flex min-h-svh flex-col">
      <a className="skip-link" href="#main-content">Skip to content</a>
      <header className="site-header">
        <div className="page-width flex flex-wrap items-center justify-between gap-x-8 gap-y-5 py-6">
          <Link className="brand" to="/" aria-label="QLess Hospital home">
            <span className="brand-mark" aria-hidden="true">Q</span>
            <span>QLess <span className="font-normal">Hospital</span></span>
          </Link>
          <nav aria-label="Main navigation" className="flex flex-wrap gap-1">
            {workspaces.map((workspace) => (
              <NavLink
                key={workspace.path}
                to={workspace.path}
                className={({ isActive }) => `nav-link${isActive ? ' nav-link-active' : ''}`}
              >
                {workspace.label}
              </NavLink>
            ))}
          </nav>
        </div>
      </header>

      {/* The selected page appears here; the header and footer stay shared. */}
      <main id="main-content" tabIndex={-1} className="page-width flex-1 py-12 sm:py-16">
        <Outlet />
      </main>

      <footer className="site-footer">
        <div className="page-width flex flex-wrap items-center justify-between gap-3 py-6 text-sm">
          <span className="font-semibold">QLess Hospital</span>
          <span>Workspace preview · Under construction</span>
        </div>
      </footer>
    </div>
  )
}
