import { useQuery } from '@tanstack/react-query'
import { Outlet } from 'react-router'
import { ApiError, httpError } from '../api/errors'
import type { Role } from '../workspaces'
import { ErrorMessage, LoadingMessage } from './RequestFeedback'

interface RoleGuardProps {
  required: Role
  loadRoles: (signal: AbortSignal) => Promise<readonly Role[]>
}

// This controls the preview UI only. Hospital membership and access belong on the server.
export function RoleGuard({ required, loadRoles }: RoleGuardProps) {
  const roles = useQuery({
    queryKey: ['preview', 'roles'],
    queryFn: ({ signal }) => loadRoles(signal),
    staleTime: Infinity, // This preview has one fixed set of roles for its lifetime.
  })

  if (roles.isPending) return <LoadingMessage label="Checking access…" />
  if (roles.isError) {
    const { error } = roles
    const retryable = error instanceof ApiError && (error.status === 0 || error.status >= 500)
    return <ErrorMessage error={error} onRetry={retryable ? () => void roles.refetch() : undefined} />
  }
  if (!roles.data.includes(required)) return <ErrorMessage error={httpError(403)} />
  return <Outlet />
}
