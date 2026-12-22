const messages: Record<number, string> = {
  400: 'Check your information and try again.',
  401: 'Please sign in to continue.',
  403: 'You do not have access to this workspace.',
  404: 'The requested information could not be found.',
  409: 'This request conflicts with a recent change. Refresh and try again.',
}

export class ApiError extends Error {
  readonly status: number
  readonly code?: string

  constructor(status: number, message: string, code?: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
  }
}

// Keep the HTTP status authoritative, even when a gateway sends an HTML error.
export function httpError(status: number, problem?: unknown): ApiError {
  const code = problem && typeof problem === 'object' && 'code' in problem
    && typeof problem.code === 'string' ? problem.code : undefined
  return new ApiError(status, messages[status] ?? 'The request failed. Please try again later.', code)
}
