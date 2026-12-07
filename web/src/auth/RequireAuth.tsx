import type { ReactNode } from 'react'
import { Navigate, Outlet } from 'react-router'
import { useAuth } from './useAuth.ts'

// Wrap a page, or use as a layout route to protect every nested route.
export function RequireAuth({ children }: { children?: ReactNode }) {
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
  return children ?? <Outlet />
}
