import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, it, vi } from 'vitest'
import App from './App'

afterEach(() => sessionStorage.clear())

function open(path = '/') {
  return render(<MemoryRouter initialEntries={[path]}><App /></MemoryRouter>)
}

const patient = { userId: 'one', roles: ['PATIENT'], hospitalMemberships: [] }
const login = { user: patient, accessToken: 'test-token', expiresAt: new Date(Date.now() + 900000).toISOString() }
const password = 'sample password for tests'
const email = 'visit@example.test'

async function submit(user: ReturnType<typeof userEvent.setup>, registering = false) {
  if (registering) await user.type(screen.getByLabelText('Display name'), 'Sam Test')
  const input = screen.getByLabelText('Email address')
  if (!(input as HTMLInputElement).value) await user.type(input, email)
  await user.type(screen.getByLabelText('Password'), password)
  await user.click(screen.getByRole('button', { name: registering ? 'Create account' : 'Sign in' }))
}

it('registers a patient, signs in, restores through /me on reload and signs out', async () => {
  const user = userEvent.setup()
  const fetchMock = vi.fn()
    .mockResolvedValueOnce(Response.json({ userId: 'one', email, displayName: 'Sam Test' }, { status: 201 }))
    .mockResolvedValueOnce(Response.json(login))
    .mockResolvedValueOnce(Response.json([]))
    .mockResolvedValueOnce(Response.json(patient))
    .mockResolvedValueOnce(Response.json([]))
  vi.stubGlobal('fetch', fetchMock)
  const app = open('/patient')
  await user.click(await screen.findByRole('link', { name: 'Create a patient account' }))
  await submit(user, true)
  expect(await screen.findByRole('status')).toHaveTextContent('Account created')
  expect(JSON.parse(fetchMock.mock.calls[0]![1].body)).toEqual({ email, password, displayName: 'Sam Test' })
  expect(fetchMock.mock.calls[0]![0]).toBe('/api/auth/register')
  expect(screen.getByLabelText('Password')).toHaveValue('')
  await submit(user)
  expect(await screen.findByRole('heading', { name: 'Find a doctor' })).toBeInTheDocument()
  expect(fetchMock.mock.calls[1]![0]).toBe('/api/auth/login')
  expect(JSON.parse(fetchMock.mock.calls[1]![1].body)).toEqual({ email, password })
  app.unmount()
  open('/patient')
  expect(await screen.findByRole('heading', { name: 'Find a doctor' })).toBeInTheDocument()
  const restore = fetchMock.mock.calls.find(([url]) => url === '/api/auth/me')
  expect(restore?.[1].headers.get('Authorization')).toBe('Bearer test-token')
  await user.click(screen.getByRole('button', { name: 'Sign out' }))
  expect(await screen.findByRole('button', { name: 'Sign in' })).toBeInTheDocument()
  expect(sessionStorage.length).toBe(0)
})

it.each(['too short', '😀'.repeat(19)])('checks registration password size before sending %s', async value => {
  const user = userEvent.setup()
  const fetchMock = vi.fn()
  vi.stubGlobal('fetch', fetchMock)
  open('/register')
  await user.type(screen.getByLabelText('Display name'), 'Sam')
  await user.type(screen.getByLabelText('Email address'), email)
  await user.type(screen.getByLabelText('Password'), value)
  await user.click(screen.getByRole('button', { name: 'Create account' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('password')
  expect(fetchMock).not.toHaveBeenCalled()
})

it.each([true, false])('shows a safe account error for registration=%s', async registering => {
  const user = userEvent.setup()
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('private detail', { status: registering ? 409 : 401 })))
  open(registering ? '/register' : '/login')
  await submit(user, registering)
  const alert = await screen.findByRole('alert')
  expect(alert).toHaveTextContent(registering ? /already exists/i : /invalid email or password/i)
  expect(alert).not.toHaveTextContent('private detail')
  expect(sessionStorage.length).toBe(0)
})

it('recovers from an unknown public URL', async () => {
  const user = userEvent.setup()
  open('/missing')
  expect(screen.getByRole('heading', { name: 'Page not found' })).toBeInTheDocument()
  await user.click(screen.getByRole('link', { name: 'Return to welcome' }))
  expect(await screen.findByRole('button', { name: 'Sign in' })).toBeInTheDocument()
})
