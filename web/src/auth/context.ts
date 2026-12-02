import { createContext } from 'react'
import type { AuthConfig } from './api.ts'

export type AuthStatus = 'loading' | 'ready' | 'error'

export type AuthContextValue = {
  status: AuthStatus
  config: AuthConfig | null
  user: { email: string } | null
  loginWithPassword: (email: string, password: string) => Promise<void>
  registerWithPassword: (email: string, password: string) => Promise<void>
  startOidc: (kind: 'login' | 'register') => Promise<void>
  completeOidc: (search: string) => Promise<void>
  getToken: () => Promise<string | null>
  logout: () => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)
