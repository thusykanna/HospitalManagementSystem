import { Link, useLocation } from 'react-router'
import type { Workspace } from '../workspaces'

export function WelcomePage({ allowed }: { allowed: Workspace[] }) {
  const { state } = useLocation()
  return (
    <section>
      <h1 className="page-heading">Your workspaces</h1>
      {state?.denied && <p role="alert" className="mt-4">You do not have access to that workspace.</p>}
      {!allowed.length && <p className="mt-4">No workspaces are assigned. Contact your hospital administrator.</p>}
      <ul className="workspace-list mt-10">
        {allowed.map(workspace => (
          <li key={workspace.path}>
            <Link className="workspace-link" to={workspace.path}>
              <span className="workspace-label">{workspace.label}</span>{' '}
              <span className="workspace-description">{workspace.description}</span>
              <span className="workspace-arrow" aria-hidden="true">→</span>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  )
}
