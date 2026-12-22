import { Link } from 'react-router'
import { ApiError } from '../api/errors'

export function LoadingMessage({ label }: { label: string }) {
  return <p role="status" className="py-6 text-muted">{label}</p>
}

interface ErrorMessageProps {
  error: unknown
  onRetry?: () => void
}

export function ErrorMessage({ error, onRetry }: ErrorMessageProps) {
  const message = error instanceof ApiError ? error.message : 'Something went wrong. Please try again.'
  return (
    <section className="placeholder-page">
      <h1 className="page-heading">Unable to open this page</h1>
      <p role="alert" className="mt-6 text-lg text-muted">{message}</p>
      <div className="mt-8 flex flex-wrap items-center gap-6">
        {onRetry && (
          <button type="button" className="cursor-pointer rounded-md bg-accent px-4 py-2 font-semibold text-white" onClick={onRetry}>
            Try again
          </button>
        )}
        <Link className="return-link" to="/">Return to welcome</Link>
      </div>
    </section>
  )
}
