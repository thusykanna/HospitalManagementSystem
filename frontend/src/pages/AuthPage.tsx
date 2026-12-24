import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { login, registerPatient } from '../api/auth'
import { ApiError } from '../api/errors'
import type { Auth } from '../useSession'

interface AuthPageProps {
  mode: 'login' | 'register'
  signIn: Auth['signIn']
}

function explain(error: unknown) {
  if (!(error instanceof ApiError)) return 'Something went wrong. Please try again.'
  if (error.status === 401) return 'Invalid email or password.'
  if (error.status === 409) return 'An account with those details already exists. Try signing in.'
  return error.message
}

export function AuthPage({ mode, signIn }: AuthPageProps) {
  const registering = mode === 'register'
  const { state } = useLocation()
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [visible, setVisible] = useState(false)
  const request = useRef<AbortController | null>(null)

  useEffect(() => () => request.current?.abort(), [])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    const form = new FormData(event.currentTarget)
    const email = String(form.get('email')).trim()
    const password = String(form.get('password'))
    const displayName = String(form.get('displayName') ?? '').trim()

    if (registering && !displayName) return setError('Enter your display name.')
    if (!password.trim()) return setError('Enter your password.')
    if (registering && ([...password].length < 15 || new TextEncoder().encode(password).length > 72)) {
      return setError('Your password must have at least 15 characters and use at most 72 UTF-8 bytes.')
    }

    const controller = new AbortController()
    request.current = controller
    setBusy(true)
    setError('')
    try {
      if (registering) {
        await registerPatient({ email, password, displayName }, controller.signal)
        if (!controller.signal.aborted) {
          navigate('/login', { replace: true, state: { registered: true, from: state?.from } })
        }
      } else {
        const result = await login({ email, password }, controller.signal)
        if (!controller.signal.aborted) signIn(result)
      }
    } catch (failure) {
      if (!controller.signal.aborted) setError(explain(failure))
    } finally {
      if (!controller.signal.aborted) setBusy(false)
    }
  }

  return (
    <div className="auth-panel">
      <div className="auth-intro">
        <p className="eyebrow">QLess Hospital</p>
        <h1 className="display-heading mt-4">{registering ? 'Create a patient account' : 'Welcome back'}</h1>
        <p className="mt-5 max-w-sm leading-relaxed text-muted">
          {registering ? 'Register as a patient. Hospital staff receive their accounts from an administrator.'
            : 'Sign in with your patient or staff account to open your workspace.'}
        </p>
        <img src="/hospital.svg" alt="" className="mt-10 hidden w-full md:block" />
      </div>
      <form onSubmit={submit} className="auth-form">
        <h2 className="text-2xl font-semibold tracking-tight">{registering ? 'Patient details' : 'Sign in'}</h2>
        {state?.registered && !error && <p role="status" className="text-accent">Account created. Sign in to continue.</p>}
        {registering && (
          <label>Display name
            <input name="displayName" required maxLength={100} autoComplete="name" />
          </label>
        )}
        <label>Email address
          <input name="email" type="email" required maxLength={254} autoComplete={registering ? 'email' : 'username'} />
        </label>
        <div>
          <label htmlFor="password">Password</label>
          <div className="relative">
            <input id="password" name="password" type={visible ? 'text' : 'password'} required
              autoComplete={registering ? 'new-password' : 'current-password'}
              aria-describedby={registering ? 'password-hint' : undefined} />
            <button type="button" className="absolute inset-y-0 right-0 cursor-pointer px-4 font-semibold text-accent"
              aria-label={visible ? 'Hide password' : 'Show password'} onClick={() => setVisible(!visible)}>
              {visible ? 'Hide' : 'Show'}
            </button>
          </div>
          {registering && <p id="password-hint" className="mt-2 text-sm text-muted">At least 15 characters, up to 72 UTF-8 bytes.</p>}
        </div>
        {error && <p role="alert" className="text-red-800">{error}</p>}
        <button className="auth-submit" disabled={busy} type="submit">
          {registering ? (busy ? 'Creating account…' : 'Create account') : (busy ? 'Signing in…' : 'Sign in')}
        </button>
        <p className="text-center text-muted">
          {registering ? 'Already registered? ' : 'New patient? '}
          <Link className="return-link" to={registering ? '/login' : '/register'} state={{ from: state?.from }}>
            {registering ? 'Sign in' : 'Create a patient account'}
          </Link>
        </p>
      </form>
    </div>
  )
}
