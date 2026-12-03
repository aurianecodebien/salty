import type { Session } from './session.ts'

const API_BASE = '/api'

export type AuthConfig =
  | { mode: 'local' }
  | { mode: 'oidc'; issuer: string; clientId: string }

type AuthConfigResponse = {
  mode: 'local' | 'oidc'
  issuer?: string
  client_id?: string
}

type SessionResponse = {
  token: string
  expires_at: string
  user: { id: string; email: string }
}

export type Profile = { id: string; email: string }

export class ApiError extends Error {
  status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  let response: Response
  try {
    response = await fetch(`${API_BASE}${path}`, init)
  } catch {
    throw new ApiError(0, 'network')
  }

  if (!response.ok) {
    let message = ''
    try {
      const body = (await response.json()) as { error?: string }
      message = body.error ?? ''
    } catch {
      message = ''
    }
    throw new ApiError(response.status, message)
  }

  return (await response.json()) as T
}

export async function fetchAuthConfig(): Promise<AuthConfig> {
  const body = await request<AuthConfigResponse>('/v1/auth/config')
  if (body.mode === 'oidc' && body.issuer && body.client_id) {
    return { mode: 'oidc', issuer: body.issuer, clientId: body.client_id }
  }
  return { mode: 'local' }
}

function toSession(body: SessionResponse): Session {
  return {
    token: body.token,
    expiresAt: Date.parse(body.expires_at),
    email: body.user.email,
  }
}

async function submitCredentials(path: string, email: string, password: string): Promise<Session> {
  const body = await request<SessionResponse>(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password }),
  })
  return toSession(body)
}

export function loginRequest(email: string, password: string): Promise<Session> {
  return submitCredentials('/v1/auth/login', email, password)
}

export function registerRequest(email: string, password: string): Promise<Session> {
  return submitCredentials('/v1/auth/register', email, password)
}

export function fetchProfile(token: string): Promise<Profile> {
  return request<Profile>('/v1/me', { headers: { Authorization: `Bearer ${token}` } })
}
