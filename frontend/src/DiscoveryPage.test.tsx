import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { expect, it, vi } from 'vitest'
import App from './App'

const hospitalId = '00000000-0000-4000-8000-000000000001'
const otherHospitalId = '00000000-0000-4000-8000-000000000003'
const departmentId = '00000000-0000-4000-8000-000000000011'
const doctorId = '00000000-0000-4000-8000-000000000002'
const hospitals = [
  { hospitalId, name: 'Lakeview Hospital', timeZone: 'Asia/Colombo' },
  { hospitalId: otherHospitalId, name: 'Riverside Hospital', timeZone: 'Asia/Colombo' },
]
const department = { hospitalId, departmentId, name: 'Cardiology' }
const doctor = { hospitalId, departmentId, doctorId, displayName: 'Demo Doctor' }
const profile = `/hospitals/${hospitalId}/departments/${departmentId}/doctors/${doctorId}`
const root = '/api/public/hospitals'

function open(path: string, ...responses: unknown[]) {
  const fetchMock = vi.fn()
  for (const body of responses) {
    fetchMock.mockResolvedValueOnce(body instanceof Response ? body : Response.json(body))
  }
  vi.stubGlobal('fetch', fetchMock)
  render(<MemoryRouter initialEntries={[path]}><App /></MemoryRouter>)
  return fetchMock
}

it('lets a visitor search, select a hospital and department, and open the matching profile', async () => {
  const user = userEvent.setup()
  const fetchMock = open('/login', hospitals, [department], [doctor])
  await user.click(screen.getByRole('link', { name: 'Find a doctor' }))
  await user.type(await screen.findByRole('searchbox', { name: 'Search hospitals' }), 'LAKE')
  expect(screen.queryByText('Riverside Hospital')).not.toBeInTheDocument()
  await user.click(screen.getByRole('link', { name: /Lakeview Hospital/ }))
  await user.type(await screen.findByRole('searchbox', { name: 'Search departments' }), 'card')
  await user.click(screen.getByRole('link', { name: /Cardiology/ }))
  await user.type(await screen.findByRole('searchbox', { name: 'Search doctors' }), 'absent')
  expect(screen.getByText(/No doctors match/)).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Clear search' }))
  await user.click(screen.getByRole('link', { name: /Demo Doctor/ }))
  expect(await screen.findByRole('heading', { name: 'Demo Doctor' })).toBeInTheDocument()
  expect(screen.getByText('Asia/Colombo')).toBeInTheDocument()
  expect(fetchMock.mock.calls.map(([url]) => url)).toEqual([
    root, `${root}/${hospitalId}/departments`, `${root}/${hospitalId}/doctors?departmentId=${departmentId}`,
  ])
  await user.click(screen.getByRole('link', { name: /Back to doctors/ }))
  expect(await screen.findByRole('searchbox', { name: 'Search doctors' })).toBeInTheDocument()
})

it('restores a directly linked profile from the public lists', async () => {
  open(profile, hospitals, [department], [doctor])
  expect(screen.getByRole('status')).toHaveTextContent('Loading hospitals')
  expect(await screen.findByRole('heading', { name: doctor.displayName })).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Sign out' })).not.toBeInTheDocument()
})

it('loads a fresh list when switching hospitals with the same department name', async () => {
  const user = userEvent.setup()
  const otherDepartment = {
    ...department, hospitalId: otherHospitalId, departmentId: '00000000-0000-4000-8000-000000000013',
  }
  const fetchMock = open('/hospitals', hospitals, [department], [doctor], [otherDepartment], [])
  await user.click(await screen.findByRole('link', { name: /Lakeview Hospital/ }))
  await user.click(await screen.findByRole('link', { name: /Cardiology/ }))
  expect(await screen.findByText('Demo Doctor')).toBeInTheDocument()
  await user.click(screen.getByRole('link', { name: /Hospitals/ }))
  await user.click(await screen.findByRole('link', { name: /Riverside Hospital/ }))
  await user.click(await screen.findByRole('link', { name: /Cardiology/ }))
  expect(await screen.findByText(/No doctors are listed/)).toBeInTheDocument()
  expect(screen.queryByText('Demo Doctor')).not.toBeInTheDocument()
  expect(fetchMock.mock.calls.at(-1)?.[0]).toBe(
    `${root}/${otherHospitalId}/doctors?departmentId=${otherDepartment.departmentId}`,
  )
})

it('stops before fetching doctors for a department outside the selected hospital', async () => {
  const fetchMock = open(profile.replace(hospitalId, otherHospitalId), hospitals, [])
  expect(await screen.findByRole('alert')).toHaveTextContent('department')
  expect(fetchMock).toHaveBeenCalledTimes(2)
})

it('rejects a mismatched doctor assignment in the response', async () => {
  open(profile, hospitals, [department], [{ ...doctor, hospitalId: otherHospitalId }])
  expect(await screen.findByRole('alert')).toHaveTextContent('unexpected data')
  expect(screen.queryByText(doctor.displayName)).not.toBeInTheDocument()
})

it('recovers from a failed request and distinguishes an empty catalog from a search miss', async () => {
  const user = userEvent.setup()
  open('/hospitals', new Response('private trace', { status: 500 }), [])
  expect(await screen.findByRole('alert')).not.toHaveTextContent('private trace')
  await user.click(screen.getByRole('button', { name: 'Try again' }))
  expect(await screen.findByText(/No hospitals are listed/)).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Clear search' })).not.toBeInTheDocument()
})

it('offers a way back when a doctor is no longer listed', async () => {
  const user = userEvent.setup()
  open(profile, hospitals, [department], [])
  expect(await screen.findByRole('alert')).toHaveTextContent('doctor')
  await user.click(screen.getByRole('link', { name: 'Browse hospitals' }))
  expect(await screen.findByText('Lakeview Hospital')).toBeInTheDocument()
})

it('keeps the patient workspace behind sign-in even though the directory is public', async () => {
  const fetchMock = open('/patient')
  expect(await screen.findByRole('button', { name: 'Sign in' })).toBeInTheDocument()
  expect(fetchMock).not.toHaveBeenCalled()
})
