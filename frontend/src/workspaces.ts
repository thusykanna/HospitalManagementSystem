export type Role = 'PATIENT' | 'RECEPTIONIST' | 'DOCTOR' | 'HOSPITAL_ADMIN'

export interface Workspace {
  path: '/patient' | '/reception' | '/doctor' | '/admin'
  requiredRole: Role
  label: string
  description: string
}

export const workspaces = [
  { path: '/patient', requiredRole: 'PATIENT', label: 'Patient', description: 'Your space for hospital visits.' },
  { path: '/reception', requiredRole: 'RECEPTIONIST', label: 'Reception', description: 'A workspace for the reception team.' },
  { path: '/doctor', requiredRole: 'DOCTOR', label: 'Doctor', description: 'A workspace for doctors.' },
  { path: '/admin', requiredRole: 'HOSPITAL_ADMIN', label: 'Hospital admin', description: 'A workspace for hospital administration.' },
] satisfies readonly Workspace[]

// Only local placeholder pages exist. Replace this fixture before connecting private data.
export async function loadPreviewRoles(): Promise<readonly Role[]> {
  return ['PATIENT', 'RECEPTIONIST', 'DOCTOR', 'HOSPITAL_ADMIN']
}
