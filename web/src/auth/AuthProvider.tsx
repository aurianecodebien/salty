import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { fetchAuthConfig, loginRequest, registerRequest } from './api.ts'
import type { AuthConfig } from './api.ts'
import { AuthContext } from './context.ts'
import type { AuthContextValue, AuthStatus } from './context.ts'
import { completeOidcFlow, logoutFromOidc, refreshOidcSession, startOidcFlow } from './oidc.ts'
import { clearSessions, isFresh, loadSession, saveSession } from './session.ts'
import type { Session } from './session.ts'

async function restoreSession(config: AuthConfig): Promise<Session | null> {
  const stored = loadSession(config.mode)
  if (!stored) {
    return null
  }
  if (isFresh(stored)) {
    return stored
  }
  if (config.mode === 'oidc' && stored.refreshToken) {
    try {
      const refreshed = await refreshOidcSession(config, stored)
      saveSession('oidc', refreshed)
      return refreshed
    } catch {
      clearSessions()
      return null
    }
  }
  clearSessions()
  return null
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>('loading')
  const [config, setConfig] = useState<AuthConfig | null>(null)
  const [session, setSession] = useState<Session | null>(null)
  const sessionRef = useRef<Session | null>(null)
  const refreshing = useRef<Promise<Session | null> | null>(null)

  const applySession = useCallback((next: Session | null) => {
    sessionRef.current = next
    setSession(next)
  }, [])

  useEffect(() => {
    let cancelled = false

    async function initialize() {
      try {
        const loaded = await fetchAuthConfig()
        const restored = await restoreSession(loaded)
        if (cancelled) {
          return
        }
        setConfig(loaded)
        applySession(restored)
        setStatus('ready')
      } catch {
        if (!cancelled) {
          setStatus('error')
        }
      }
    }

    void initialize()
    return () => {
      cancelled = true
    }
  }, [applySession])

  const loginWithPassword = useCallback(
    async (email: string, password: string) => {
      const next = await loginRequest(email, password)
      saveSession('local', next)
      applySession(next)
    },
    [applySession],
  )

  const registerWithPassword = useCallback(
    async (email: string, password: string) => {
      const next = await registerRequest(email, password)
      saveSession('local', next)
      applySession(next)
    },
    [applySession],
  )

  const startOidc = useCallback(
    async (kind: 'login' | 'register') => {
      if (config?.mode !== 'oidc') {
        return
      }
      await startOidcFlow(config, kind)
    },
    [config],
  )

  const completeOidc = useCallback(
    async (search: string) => {
      if (config?.mode !== 'oidc') {
        return
      }
      const next = await completeOidcFlow(config, search)
      saveSession('oidc', next)
      applySession(next)
    },
    [applySession, config],
  )

  const getToken = useCallback(async () => {
    const current = sessionRef.current
    if (!current) {
      return null
    }
    if (isFresh(current)) {
      return current.token
    }
    if (config?.mode !== 'oidc' || !current.refreshToken) {
      clearSessions()
      applySession(null)
      return null
    }

    refreshing.current ??= refreshOidcSession(config, current)
      .then((next) => {
        saveSession('oidc', next)
        applySession(next)
        return next
      })
      .catch(() => {
        clearSessions()
        applySession(null)
        return null
      })
      .finally(() => {
        refreshing.current = null
      })

    const next = await refreshing.current
    return next?.token ?? null
  }, [applySession, config])

  const logout = useCallback(() => {
    const previous = sessionRef.current
    clearSessions()
    if (config?.mode === 'oidc') {
      logoutFromOidc(config, previous)
      return
    }
    applySession(null)
  }, [applySession, config])

  const value = useMemo<AuthContextValue>(
    () => ({
      status,
      config,
      user: session ? { email: session.email } : null,
      loginWithPassword,
      registerWithPassword,
      startOidc,
      completeOidc,
      getToken,
      logout,
    }),
    [status, config, session, loginWithPassword, registerWithPassword, startOidc, completeOidc, getToken, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
