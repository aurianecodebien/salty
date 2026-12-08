import { apiRequest } from '../api/client.ts'
import type { Session } from './session.ts'

export { ApiError } from '../api/client.ts'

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

export async function fetchAuthConfig(): Promise<AuthConfig> {
  const body = await apiRequest<AuthConfigResponse>('/v1/auth/config')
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
  const body = await apiRequest<SessionResponse>(path, { method: 'POST', body: { email, password } })
  return toSession(body)
}

export function loginRequest(email: string, password: string): Promise<Session> {
  return submitCredentials('/v1/auth/login', email, password)
}

export function registerRequest(email: string, password: string): Promise<Session> {
  return submitCredentials('/v1/auth/register', email, password)
}

export function fetchProfile(token: string): Promise<Profile> {
  return apiRequest<Profile>('/v1/me', { token })
}
