import { Link } from 'react-router'

export function NotFoundPage() {
  return (
    <section className="placeholder-page">
      <p className="eyebrow mb-5">404</p>
      <h1 className="page-heading">Page not found</h1>
      <p className="mt-6 max-w-lg text-lg leading-relaxed text-muted">
        This address does not lead to a workspace. Return to the welcome page to choose one.
      </p>
      <Link className="return-link mt-9 inline-flex" to="/">
        <span aria-hidden="true">←</span> Return to welcome
      </Link>
    </section>
  )
}
