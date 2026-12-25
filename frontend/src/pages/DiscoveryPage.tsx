import { skipToken, useQuery } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useParams } from 'react-router'
import { getDepartments, getDoctors, getHospitals } from '../api/catalog'
import { ErrorMessage, LoadingMessage } from '../components/RequestFeedback'
import './discovery.css'

export function DiscoveryPage() {
  const { hospitalId, departmentId, doctorId } = useParams()
  const { pathname } = useLocation()
  const page = useRef<HTMLElement>(null)

  useEffect(() => {
    page.current?.focus()
  }, [pathname])

  const hospitals = useQuery({
    queryKey: ['hospitals'],
    queryFn: ({ signal }) => getHospitals(signal),
  })
  const hospital = hospitals.data?.find(h => h.hospitalId === hospitalId)

  // Only a parent found in the public catalog can enable its child request.
  const departments = useQuery({
    queryKey: ['departments', hospitalId],
    queryFn: hospital ? ({ signal }) => getDepartments(hospital.hospitalId, signal) : skipToken,
  })
  const department = departments.data?.find(d => d.departmentId === departmentId)

  const doctors = useQuery({
    queryKey: ['doctors', hospitalId, departmentId],
    queryFn: hospital && department
      ? ({ signal }) => getDoctors(hospital.hospitalId, department.departmentId, signal)
      : skipToken,
  })
  const doctor = doctors.data?.find(d => d.doctorId === doctorId)

  const hospitalPath = `/hospitals/${hospitalId}`
  const departmentPath = `${hospitalPath}/departments/${departmentId}`

  function content() {
    if (hospitals.isPending) return <LoadingMessage label="Loading hospitals…" />
    if (hospitals.isError) return <ErrorMessage error={hospitals.error} onRetry={() => void hospitals.refetch()} />
    if (!hospitalId) {
      return <Directory kind="hospitals" title="Find a doctor" hint="Choose a hospital to explore its departments and doctors."
        entries={hospitals.data.map(h => ({
          title: h.name, detail: h.timeZone, path: `/hospitals/${h.hospitalId}`,
        }))} />
    }
    if (!hospital) return <Missing item="hospital" />
    if (departments.isPending) return <LoadingMessage label="Loading departments…" />
    if (departments.isError) return <ErrorMessage error={departments.error} onRetry={() => void departments.refetch()} />
    if (!departmentId) {
      return <Directory kind="departments" title={hospital.name} hint="Choose a department to see its doctors."
        entries={departments.data.map(d => ({
          title: d.name, detail: 'View doctors', path: `${hospitalPath}/departments/${d.departmentId}`,
        }))} />
    }
    if (!department) return <Missing item="department" />
    if (doctors.isPending) return <LoadingMessage label="Loading doctors…" />
    if (doctors.isError) return <ErrorMessage error={doctors.error} onRetry={() => void doctors.refetch()} />
    if (!doctorId) {
      return <Directory kind="doctors" title={department.name} hint={hospital.name}
        entries={doctors.data.map(d => ({
          title: d.displayName, detail: 'View profile', path: `${departmentPath}/doctors/${d.doctorId}`,
        }))} />
    }
    if (!doctor) return <Missing item="doctor" />

    return (
      <div className="doctor-profile">
        <p className="eyebrow">Doctor profile</p>
        <h1 className="page-heading mt-3">{doctor.displayName}</h1>
        <dl className="mt-8 grid gap-6 sm:grid-cols-3">
          <div><dt>Department</dt><dd>{department.name}</dd></div>
          <div><dt>Hospital</dt><dd>{hospital.name}</dd></div>
          <div><dt>Hospital time zone</dt><dd>{hospital.timeZone}</dd></div>
        </dl>
        <Link className="return-link mt-9 inline-flex" to={departmentPath}>← Back to doctors</Link>
      </div>
    )
  }

  return (
    <section ref={page} tabIndex={-1} aria-label="Doctor directory" className="directory">
      {hospitalId && (
        <nav className="directory-trail" aria-label="Directory navigation">
          <Link to="/hospitals">Hospitals</Link>
          {departmentId && hospital && <Link to={hospitalPath}>{hospital.name}</Link>}
          {doctorId && department && <Link to={departmentPath}>{department.name}</Link>}
        </nav>
      )}
      <div key={pathname}>{content()}</div>
    </section>
  )
}

function Missing({ item }: { item: string }) {
  return (
    <>
      <h1 className="page-heading">Listing unavailable</h1>
      <p className="mt-4" role="alert">We couldn’t find this {item} in the current directory.</p>
      <Link className="return-link inline-flex mt-6" to="/hospitals">Browse hospitals</Link>
    </>
  )
}

interface Entry {
  title: string
  detail: string
  path: string
}

interface DirectoryProps {
  kind: 'hospitals' | 'departments' | 'doctors'
  title: string
  hint: string
  entries: Entry[]
}

function Directory({ kind, title, hint, entries }: DirectoryProps) {
  const [search, setSearch] = useState('')
  const term = search.trim().toLowerCase()
  const matches = entries.filter(entry => entry.title.toLowerCase().includes(term))
  const label = `Search ${kind}`

  return (
    <>
      <div className="directory-intro">
        <div>
          <p className="eyebrow">Doctor directory</p>
          <h1 className="page-heading mt-2">{title}</h1>
          <p className="mt-3 text-muted">{hint}</p>
          <label className="directory-search">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <circle cx="10" cy="10" r="7" /><path d="m15 15 6 6" />
            </svg>
            <input type="search" aria-label={label} placeholder={label} value={search}
              onChange={event => setSearch(event.target.value)} />
          </label>
        </div>
        <img src="/hospital.svg" alt="" />
      </div>
      <div className="mb-4 mt-9 flex items-center justify-between">
        <h2 className="text-2xl font-semibold capitalize">{kind}</h2>
        <p className="text-sm text-muted" role="status">{matches.length} of {entries.length} shown</p>
      </div>
      {matches.length > 0 ? (
        <ul className="grid gap-4 md:grid-cols-2">
          {matches.map(entry => <DirectoryCard key={entry.path} entry={entry} kind={kind} />)}
        </ul>
      ) : (
        <div className="directory-empty">
          {entries.length ? (
            <>
              <p>No {kind} match your search.</p>
              <button className="return-link cursor-pointer" onClick={() => setSearch('')}>Clear search</button>
            </>
          ) : <p>No {kind} are listed here yet. Please check back later.</p>}
        </div>
      )}
    </>
  )
}

const signs = {
  hospitals: 'M4 21V4h16v17M2 21h20M12 7v5M9.5 9.5h5M10 21v-5h4v5',
  departments: 'M12 2v20M3 5h15l3 3-3 3H3ZM21 14H6l-3 3 3 3h15Z',
  doctors: 'M4 4V3H7M4 4v4a5 5 0 0 0 10 0V3h-3M9 13v3a5 5 0 0 0 10 0v-3M19 13a2 2 0 1 0 0-4 2 2 0 1 0 0 4',
}

function DirectoryCard({ entry, kind }: { entry: Entry, kind: DirectoryProps['kind'] }) {
  return (
    <li>
      <Link to={entry.path} className="directory-card">
        <span className="directory-sign" aria-hidden="true">
          <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinejoin="round" strokeLinecap="round">
            <path d={signs[kind]} />
          </svg>
        </span>
        <span>
          <strong className="block text-lg font-semibold">{entry.title}</strong>
          <span className="text-sm text-muted">{entry.detail}</span>
        </span>
        <span className="text-2xl text-accent" aria-hidden="true">→</span>
      </Link>
    </li>
  )
}
