export type Session = {
  token: string
  expiresAt: number
  email: string
  refreshToken?: string
  idToken?: string
}

const SESSION_KEY = 'salty.session'
const EXPIRY_MARGIN_MS = 30_000

function storageFor(mode: 'local' | 'oidc'): Storage {
  return mode === 'local' ? window.localStorage : window.sessionStorage
}

export function loadSession(mode: 'local' | 'oidc'): Session | null {
  try {
    const raw = storageFor(mode).getItem(SESSION_KEY)
    if (!raw) {
      return null
    }
    const parsed = JSON.parse(raw) as Partial<Session>
    if (typeof parsed.token !== 'string' || typeof parsed.expiresAt !== 'number') {
      return null
    }
    return {
      token: parsed.token,
      expiresAt: parsed.expiresAt,
      email: typeof parsed.email === 'string' ? parsed.email : '',
      refreshToken: parsed.refreshToken,
      idToken: parsed.idToken,
    }
  } catch {
    return null
  }
}

export function saveSession(mode: 'local' | 'oidc', session: Session): void {
  try {
    storageFor(mode).setItem(SESSION_KEY, JSON.stringify(session))
  } catch {
    return
  }
}

export function clearSessions(): void {
  try {
    window.localStorage.removeItem(SESSION_KEY)
    window.sessionStorage.removeItem(SESSION_KEY)
  } catch {
    return
  }
}

export function isFresh(session: Session, now: number = Date.now()): boolean {
  return session.expiresAt - EXPIRY_MARGIN_MS > now
}
