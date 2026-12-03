import type { ReactNode } from 'react'
import { Navigate } from 'react-router'
import { useAuth } from './useAuth.ts'

export function RequireAuth({ children }: { children: ReactNode }) {
  const { status, user } = useAuth()

  if (status === 'loading') {
    return (
      <p className="container" role="status" style={{ padding: '96px var(--gutter)' }}>
        Chargement…
      </p>
    )
  }
  if (!user) {
    return <Navigate to="/login" replace />
  }
  return <>{children}</>
}
