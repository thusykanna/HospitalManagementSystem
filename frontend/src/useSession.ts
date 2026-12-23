import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useState } from 'react'
import { currentUser, isSession, type CurrentUser, type Session } from './api/auth'
import { ApiError } from './api/errors'

const storageKey = 'qless.session'
const userKey = ['auth', 'me']

function restore(): Session | null {
  try {
    const saved: unknown = JSON.parse(sessionStorage.getItem(storageKey) ?? 'null')
    if (isSession(saved) && Date.parse(saved.expiresAt) > Date.now()) {
      return { accessToken: saved.accessToken, expiresAt: saved.expiresAt }
    }
  } catch {
    // Storage can be unavailable or contain malformed data.
  }
  return null
}

function persist(session: Session | null) {
  try {
    if (session) sessionStorage.setItem(storageKey, JSON.stringify(session))
    else sessionStorage.removeItem(storageKey)
  } catch {
    // In a storage-restricted tab the session lasts only until reload.
  }
}

export function useSession() {
  const client = useQueryClient()
  const [session, setSession] = useState(restore)
  const [hospital, setHospital] = useState('')
  const signOut = useCallback(() => {
    client.clear()
    setSession(null)
    setHospital('')
    persist(null)
  }, [client])

  const identity = useQuery({
    queryKey: userKey,
    enabled: !!session,
    queryFn: async ({ signal }) => {
      if (!session) return null
      try {
        return await currentUser(session, signal)
      } catch (error) {
        if (!signal.aborted && error instanceof ApiError && error.status === 401) {
          signOut()
          return null
        }
        throw error
      }
    },
    // Login already returns the user. Revalidate on reload and when returning to the tab.
    staleTime: Infinity,
    refetchOnWindowFocus: 'always',
  })

  function signIn({ accessToken, expiresAt, user }: Session & { user: CurrentUser }) {
    const next = { accessToken, expiresAt }
    client.clear()
    client.setQueryData(userKey, user)
    persist(next)
    setSession(next)
  }

  useEffect(() => {
    if (!session) {
      persist(null)
      return
    }
    const remaining = Date.parse(session.expiresAt) - Date.now()
    const timer = window.setTimeout(signOut, Math.max(0, remaining))
    return () => window.clearTimeout(timer)
  }, [session, signOut])

  const user = session && !identity.isError ? identity.data : null
  const memberships = user?.hospitalMemberships ?? []
  const membership = memberships.find(item => item.hospitalId === hospital) ?? memberships[0]

  return {
    user, signIn, signOut, membership, setHospital,
    checking: !!session && identity.isPending,
    error: session ? identity.error : null,
    retry: () => void identity.refetch(),
  }
}

export type Auth = ReturnType<typeof useSession>
