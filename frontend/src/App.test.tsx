import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import App from './App'

function renderApp(path = '/') {
  // MemoryRouter lets a test choose a URL without changing the browser address.
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  )
}

describe('Day 1 frontend scaffold', () => {
  it('shows the welcome page and all four workspace links', () => {
    renderApp()

    expect(
      screen.getByRole('heading', { level: 1, name: 'Welcome to QLess Hospital.' }),
    ).toBeInTheDocument()

    const navigation = within(screen.getByRole('navigation', { name: 'Main navigation' }))
    for (const label of ['Patient', 'Reception', 'Doctor', 'Hospital admin']) {
      expect(navigation.getByRole('link', { name: label })).toBeInTheDocument()
    }
  })

  it.each([
    { label: 'Patient', path: '/patient' },
    { label: 'Reception', path: '/reception' },
    { label: 'Doctor', path: '/doctor' },
    { label: 'Hospital admin', path: '/admin' },
  ])('navigates to the $label placeholder and preserves the shared layout', async ({ label, path }) => {
    const user = userEvent.setup()
    renderApp()

    const navigation = within(screen.getByRole('navigation', { name: 'Main navigation' }))
    const link = navigation.getByRole('link', { name: label })
    expect(link).toHaveAttribute('href', path)
    await user.click(link)

    expect(await screen.findByRole('heading', { level: 1, name: `${label} workspace` })).toBeInTheDocument()
    expect(link).toHaveAttribute('aria-current', 'page')
    expect(screen.getByRole('link', { name: 'QLess Hospital home' })).toBeInTheDocument()
    expect(screen.getByRole('contentinfo')).toBeInTheDocument()
  })

  it('recovers from an unknown URL using the return-home link', async () => {
    const user = userEvent.setup()
    renderApp('/unknown-page')

    expect(screen.getByRole('heading', { level: 1, name: 'Page not found' })).toBeInTheDocument()
    await user.click(screen.getByRole('link', { name: 'Return to welcome' }))
    expect(
      screen.getByRole('heading', { level: 1, name: 'Welcome to QLess Hospital.' }),
    ).toBeInTheDocument()
  })

  it('renders every workspace without contacting a backend', async () => {
    const user = userEvent.setup()
    const fetchMock = vi.fn()
    vi.stubGlobal('fetch', fetchMock)
    const xhrOpen = vi.spyOn(XMLHttpRequest.prototype, 'open')
    renderApp()

    const navigation = within(screen.getByRole('navigation', { name: 'Main navigation' }))
    for (const label of ['Patient', 'Reception', 'Doctor', 'Hospital admin']) {
      await user.click(navigation.getByRole('link', { name: label }))
      expect(await screen.findByRole('heading', { level: 1, name: `${label} workspace` })).toBeInTheDocument()
    }

    expect(fetchMock).not.toHaveBeenCalled()
    expect(xhrOpen).not.toHaveBeenCalled()
  })
})
