import { requestJson } from './client'

export interface Membership {
  hospitalId: string
  roles: string[]
  doctorId?: string | null
}

export interface CurrentUser {
  userId: string
  roles: string[]
  hospitalMemberships: Membership[]
}

export interface Session {
  accessToken: string
  expiresAt: string
}

interface Credentials {
  email: string
  password: string
}

function isObject(value: unknown): value is Record<string, unknown> {
  return value !== null && typeof value === 'object'
}

function isText(value: unknown): value is string {
  return typeof value === 'string' && value.trim().length > 0
}

function isRoles(value: unknown): value is string[] {
  return Array.isArray(value) && value.every(isText)
}

function isMembership(value: unknown): value is Membership {
  return isObject(value) && isText(value.hospitalId) && isRoles(value.roles)
    && (value.doctorId == null || isText(value.doctorId))
}

function isUser(value: unknown): value is CurrentUser {
  return isObject(value) && isText(value.userId) && isRoles(value.roles)
    && Array.isArray(value.hospitalMemberships) && value.hospitalMemberships.every(isMembership)
}

export function isSession(value: unknown): value is Session {
  return isObject(value) && isText(value.accessToken) && isText(value.expiresAt)
    && Number.isFinite(Date.parse(value.expiresAt))
}

function isLogin(value: unknown): value is Session & { user: CurrentUser } {
  return isSession(value) && 'user' in value && isUser(value.user)
}

function isRegistration(value: unknown): value is { userId: string, email: string, displayName: string } {
  return isObject(value) && isText(value.userId) && isText(value.email) && isText(value.displayName)
}

export function registerPatient(body: Credentials & { displayName: string }, signal: AbortSignal) {
  return requestJson('/api/auth/register', isRegistration, { method: 'POST', body, signal })
}

export function login(body: Credentials, signal: AbortSignal) {
  return requestJson('/api/auth/login', isLogin, { method: 'POST', body, signal })
}

export function currentUser(session: Session, signal: AbortSignal) {
  return requestJson('/api/auth/me', isUser, {
    headers: { Authorization: `Bearer ${session.accessToken}` },
    signal,
  })
}
