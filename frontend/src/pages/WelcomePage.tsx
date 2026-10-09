import { Link } from 'react-router'
import { workspaces } from '../workspaces'

export function WelcomePage() {
  return (
    <>
      <section className="welcome-intro" aria-labelledby="welcome-heading">
        <div>
          <p className="eyebrow mb-5">A place to begin</p>
          <h1 id="welcome-heading" className="display-heading">Welcome to{' '}<br />QLess Hospital.</h1>
          <p className="mt-6 max-w-md text-lg leading-relaxed text-muted">
            Choose a workspace to explore.
          </p>
        </div>
        <aside className="preview-note">
          <span className="preview-label">Preview</span>
          <h2 className="mt-5 text-xl font-semibold">Taking shape, one step at a time.</h2>
          <p className="mt-3 leading-relaxed text-muted">
            These workspaces are being prepared. For now, you can explore the layout and navigation.
          </p>
        </aside>
      </section>

      <section className="mt-14 sm:mt-16" aria-labelledby="workspaces-heading">
        <h2 id="workspaces-heading" className="mb-5 text-lg font-semibold">Browse workspaces</h2>
        <ul className="workspace-list">
          {workspaces.map((workspace) => (
            <li key={workspace.path}>
              <Link className="workspace-link" to={workspace.path}>
                <span className="workspace-label">{workspace.label}</span>{' '}
                <span className="workspace-description">{workspace.description}</span>
                <span className="workspace-arrow" aria-hidden="true">↗</span>
              </Link>
            </li>
          ))}
        </ul>
      </section>
    </>
  )
}
