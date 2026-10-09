import { Link } from 'react-router'
import type { Workspace } from '../workspaces'

interface WorkspacePageProps {
  workspace: Workspace
}

export function WorkspacePage({ workspace }: WorkspacePageProps) {
  return (
    <section className="placeholder-page">
      <p className="eyebrow mb-5">Workspace preview</p>
      <h1 className="page-heading">{workspace.label} workspace</h1>
      <p className="mt-6 max-w-lg text-lg leading-relaxed text-muted">
        This workspace is being prepared. Features will appear here as they become available.
      </p>
      <Link className="return-link mt-9 inline-flex" to="/">
        <span aria-hidden="true">←</span> Return to welcome
      </Link>
    </section>
  )
}
