import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, it, vi } from 'vitest'
import App from './App'

afterEach(() => {
  sessionStorage.clear()
  vi.useRealTimers()
})

function remember(expiresIn = 900000) {
  sessionStorage.setItem('qless.session', JSON.stringify({
    accessToken: 'test-token', expiresAt: new Date(Date.now() + expiresIn).toISOString(),
  }))
}

function open(path: string) {
  render(<MemoryRouter initialEntries={[path]}><App /></MemoryRouter>)
}

const staff = {
  userId: 'staff', roles: [],
  hospitalMemberships: [
    { hospitalId: 'a', roles: ['DOCTOR'], doctorId: 'doc' },
    { hospitalId: 'b', roles: ['HOSPITAL_ADMIN', 'RECEPTIONIST'], doctorId: null },
  ],
}

it('redirects a signed-out visitor without fetching a session', async () => {
  const fetchMock = vi.fn()
  vi.stubGlobal('fetch', fetchMock)
  open('/doctor')
  expect(await screen.findByRole('button', { name: 'Sign in' })).toBeInTheDocument()
  expect(fetchMock).not.toHaveBeenCalled()
})

it('hides the page while restoring and checks roles again when switching hospitals', async () => {
  remember()
  const user = userEvent.setup()
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(Response.json(staff)))
  open('/doctor')
  expect(screen.getByRole('status')).toHaveTextContent('Checking access')
  expect(screen.queryByText('Doctor workspace')).not.toBeInTheDocument()
  expect(await screen.findByRole('heading', { name: 'Doctor workspace' })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Reception' })).not.toBeInTheDocument()
  await user.selectOptions(screen.getByLabelText('Hospital'), 'b')
  expect(await screen.findByRole('alert')).toHaveTextContent('access')
  expect(screen.queryByText('Doctor workspace')).not.toBeInTheDocument()
  await user.click(screen.getByRole('link', { name: 'Reception' }))
  expect(screen.getByRole('heading', { name: 'Reception workspace' })).toBeInTheDocument()
  await user.click(screen.getByRole('link', { name: 'Hospital admin' }))
  expect(screen.getByRole('heading', { name: 'Hospital admin workspace' })).toBeInTheDocument()
})

it('blocks staff routes when a patient visits a direct link', async () => {
  remember()
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(Response.json({
    userId: 'one', roles: ['PATIENT'], hospitalMemberships: [],
  })))
  open('/admin')
  expect(await screen.findByRole('alert')).toHaveTextContent('access')
  expect(screen.queryByText('Hospital admin workspace')).not.toBeInTheDocument()
})

it('drops a rejected token without retrying a 401', async () => {
  remember()
  const fetchMock = vi.fn().mockResolvedValue(new Response('private detail', { status: 401 }))
  vi.stubGlobal('fetch', fetchMock)
  open('/doctor')
  expect(await screen.findByRole('button', { name: 'Sign in' })).toBeInTheDocument()
  expect(screen.queryByText('private detail')).not.toBeInTheDocument()
  expect(sessionStorage.length).toBe(0)
  expect(fetchMock).toHaveBeenCalledTimes(1)
})

it('allows retry after a network failure without exposing a workspace', async () => {
  remember()
  const user = userEvent.setup()
  const fetchMock = vi.fn().mockRejectedValueOnce(new TypeError('Failed to fetch'))
    .mockResolvedValueOnce(Response.json(staff))
  vi.stubGlobal('fetch', fetchMock)
  open('/doctor')
  expect(await screen.findByRole('alert')).toHaveTextContent(/connection/i)
  expect(screen.queryByText('Doctor workspace')).not.toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Try again' }))
  expect(await screen.findByRole('heading', { name: 'Doctor workspace' })).toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledTimes(2)
})

it('discards expired credentials before making a request', async () => {
  remember(-1000)
  const fetchMock = vi.fn()
  vi.stubGlobal('fetch', fetchMock)
  open('/doctor')
  expect(await screen.findByRole('button', { name: 'Sign in' })).toBeInTheDocument()
  expect(fetchMock).not.toHaveBeenCalled()
  expect(sessionStorage.length).toBe(0)
})
