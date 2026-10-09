// Navigation descriptions only: these are not authentication roles or API DTOs.
export interface Workspace {
  path: '/patient' | '/reception' | '/doctor' | '/admin'
  label: string
  description: string
}

export const workspaces = [
  { path: '/patient', label: 'Patient', description: 'Your space for hospital visits.' },
  { path: '/reception', label: 'Reception', description: 'A workspace for the reception team.' },
  { path: '/doctor', label: 'Doctor', description: 'A workspace for doctors.' },
  { path: '/admin', label: 'Hospital admin', description: 'A workspace for hospital administration.' },
] satisfies readonly Workspace[]
