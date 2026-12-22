import { ApiError, httpError } from './errors'

type JsonOptions = Omit<RequestInit, 'body'> & { body?: unknown }

// A type guard checks the actual payload before the caller can treat it as T.
export async function requestJson<T>(
  path: `/api/${string}`,
  isValid: (value: unknown) => value is T,
  { body, ...options }: JsonOptions = {},
): Promise<T> {
  const headers = new Headers(options.headers)
  headers.set('Accept', 'application/json, application/problem+json')
  if (body !== undefined) headers.set('Content-Type', 'application/json')
  const json = JSON.stringify(body)

  let response: Response
  let text: string
  try {
    response = await fetch(path, { ...options, headers, body: json })
    text = await response.text()
  } catch (error) {
    // Browser DOMExceptions can come from a different realm than the local Error class.
    const cancelled = error && typeof error === 'object' && 'name' in error && error.name === 'AbortError'
    if (options.signal?.aborted || cancelled) throw error
    throw new ApiError(0, 'Check your connection and try again.', 'NETWORK_ERROR')
  }

  let data: unknown
  if (text) {
    try {
      data = JSON.parse(text)
    } catch {
      if (!response.ok) throw httpError(response.status)
      throw new ApiError(response.status, 'The server returned unreadable data.', 'INVALID_RESPONSE')
    }
  }

  if (!response.ok) throw httpError(response.status, data)
  if (!isValid(data)) {
    throw new ApiError(response.status, 'The server returned unexpected data.', 'INVALID_RESPONSE')
  }
  return data
}
