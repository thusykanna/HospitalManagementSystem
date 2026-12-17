import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { expect, it, vi } from 'vitest'
import App from './App'
import { requestJson } from './api/client'
import type { Role } from './workspaces'

function openDoctor(loadRoles: (signal: AbortSignal) => Promise<readonly Role[]>) {
  render(
    <MemoryRouter initialEntries={['/doctor']}>
      <App loadRoles={loadRoles} />
    </MemoryRouter>,
  )
}

it('keeps the workspace hidden until the role check succeeds', async () => {
  let finish!: (roles: Role[]) => void
  const pending = new Promise<Role[]>(resolve => { finish = resolve })
  openDoctor(() => pending)

  expect(screen.getByRole('status')).toHaveTextContent('Checking access')
  expect(screen.queryByText('Doctor workspace')).not.toBeInTheDocument()
  finish(['DOCTOR'])
  expect(await screen.findByRole('heading', { name: 'Doctor workspace' })).toBeInTheDocument()
})

it('blocks a direct URL for the wrong role and reuses the result on navigation', async () => {
  const user = userEvent.setup()
  const load = vi.fn().mockResolvedValue(['PATIENT'])
  openDoctor(load)

  expect(await screen.findByRole('alert')).toHaveTextContent('access')
  expect(screen.queryByText('Doctor workspace')).not.toBeInTheDocument()
  await user.click(screen.getByRole('link', { name: 'Patient' }))
  expect(await screen.findByRole('heading', { name: 'Patient workspace' })).toBeInTheDocument()
  expect(load).toHaveBeenCalledTimes(1)
})

it('maps a non-JSON 401 to a sign-in message without retrying or showing private content', async () => {
  const fetchMock = vi.fn().mockResolvedValue(new Response('private gateway detail', { status: 401 }))
  vi.stubGlobal('fetch', fetchMock)
  openDoctor(loadTestRoles)

  const alert = await screen.findByRole('alert')
  expect(alert).toHaveTextContent(/sign in/i)
  expect(alert).not.toHaveTextContent('private gateway detail')
  expect(screen.queryByText('Doctor workspace')).not.toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Try again' })).not.toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledTimes(1)
})

it('offers a manual retry after a network failure', async () => {
  const user = userEvent.setup()
  const fetchMock = vi.fn().mockRejectedValueOnce(new TypeError('Failed to fetch'))
    .mockResolvedValueOnce(Response.json({ roles: ['DOCTOR'] }))
  vi.stubGlobal('fetch', fetchMock)
  openDoctor(loadTestRoles)

  expect(await screen.findByRole('alert')).toHaveTextContent(/connection/i)
  await user.click(screen.getByRole('button', { name: 'Try again' }))
  expect(await screen.findByRole('heading', { name: 'Doctor workspace' })).toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledTimes(2)
})

// Only these tests exercise a simulated HTTP response. The app uses local previews.
async function loadTestRoles(signal: AbortSignal) {
  const user = await requestJson('/api/auth/me', isDoctor, { signal })
  return user.roles
}

function isDoctor(data: unknown): data is { roles: ['DOCTOR'] } {
  return !!data && typeof data === 'object' && 'roles' in data && Array.isArray(data.roles)
    && data.roles.length === 1 && data.roles[0] === 'DOCTOR'
}
