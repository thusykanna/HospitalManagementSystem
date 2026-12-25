import { requestJson } from './client'

export interface Hospital {
  hospitalId: string
  name: string
  timeZone: string
}

export interface Department {
  hospitalId: string
  departmentId: string
  name: string
}

export interface Doctor {
  hospitalId: string
  departmentId: string
  doctorId: string
  displayName: string
}

const root = '/api/public/hospitals'

function hasText(value: unknown): value is string {
  return typeof value === 'string' && value.trim().length > 0
}

function isId(value: unknown): value is string {
  return typeof value === 'string' && /^[\da-f]{8}-(?:[\da-f]{4}-){3}[\da-f]{12}$/i.test(value)
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

export function getHospitals(signal: AbortSignal) {
  return requestJson(root, (data): data is Hospital[] =>
    Array.isArray(data) && data.every(h => isRecord(h) && isId(h.hospitalId)
      && hasText(h.name) && hasText(h.timeZone)), { signal })
}

export function getDepartments(hospitalId: string, signal: AbortSignal) {
  return requestJson(`${root}/${hospitalId}/departments`, (data): data is Department[] =>
    Array.isArray(data) && data.every(d => isRecord(d) && d.hospitalId === hospitalId
      && isId(d.departmentId) && hasText(d.name)), { signal })
}

export function getDoctors(hospitalId: string, departmentId: string, signal: AbortSignal) {
  return requestJson(`${root}/${hospitalId}/doctors?departmentId=${departmentId}`, (data): data is Doctor[] =>
    Array.isArray(data) && data.every(d => isRecord(d) && d.hospitalId === hospitalId
      && d.departmentId === departmentId && isId(d.doctorId) && hasText(d.displayName)), { signal })
}
