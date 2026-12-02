import type { Session } from './session.ts'

export type OidcSettings = { issuer: string; clientId: string }

type TokenResponse = {
  access_token: string
  expires_in: number
  refresh_token?: string
  id_token?: string
}

type PendingLogin = { state: string; verifier: string }

const PENDING_KEY = 'salty.oidc.pending'
const SCOPE = 'openid profile email'

export class OidcError extends Error {}

function endpoints(settings: OidcSettings) {
  const base = `${settings.issuer}/protocol/openid-connect`
  return {
    authorize: `${base}/auth`,
    register: `${base}/registrations`,
    token: `${base}/token`,
    logout: `${base}/logout`,
  }
}

function redirectUri(): string {
  return `${window.location.origin}/auth/callback`
}

function base64Url(bytes: Uint8Array): string {
  return btoa(String.fromCharCode(...bytes))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '')
}

function randomString(byteLength: number): string {
  const bytes = new Uint8Array(byteLength)
  crypto.getRandomValues(bytes)
  return base64Url(bytes)
}

async function challengeFor(verifier: string): Promise<string> {
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier))
  return base64Url(new Uint8Array(digest))
}

export async function startOidcFlow(settings: OidcSettings, kind: 'login' | 'register'): Promise<void> {
  const pending: PendingLogin = { state: randomString(16), verifier: randomString(48) }
  window.sessionStorage.setItem(PENDING_KEY, JSON.stringify(pending))

  const params = new URLSearchParams({
    client_id: settings.clientId,
    redirect_uri: redirectUri(),
    response_type: 'code',
    scope: SCOPE,
    code_challenge: await challengeFor(pending.verifier),
    code_challenge_method: 'S256',
    state: pending.state,
  })

  const target = kind === 'register' ? endpoints(settings).register : endpoints(settings).authorize
  window.location.assign(`${target}?${params.toString()}`)
}

function emailFromIdToken(idToken: string | undefined): string {
  if (!idToken) {
    return ''
  }
  try {
    const payload = idToken.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    const decoded = JSON.parse(atob(payload.padEnd(Math.ceil(payload.length / 4) * 4, '='))) as {
      email?: string
    }
    return decoded.email ?? ''
  } catch {
    return ''
  }
}

function toSession(response: TokenResponse, previous?: Session): Session {
  const idToken = response.id_token ?? previous?.idToken
  return {
    token: response.access_token,
    expiresAt: Date.now() + response.expires_in * 1000,
    refreshToken: response.refresh_token ?? previous?.refreshToken,
    idToken,
    email: emailFromIdToken(idToken) || previous?.email || '',
  }
}

async function requestTokens(settings: OidcSettings, body: Record<string, string>): Promise<TokenResponse> {
  let response: Response
  try {
    response = await fetch(endpoints(settings).token, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({ client_id: settings.clientId, ...body }),
    })
  } catch {
    throw new OidcError('network')
  }
  if (!response.ok) {
    throw new OidcError(`token endpoint answered ${response.status}`)
  }
  return (await response.json()) as TokenResponse
}

export async function completeOidcFlow(settings: OidcSettings, search: string): Promise<Session> {
  const params = new URLSearchParams(search)
  const error = params.get('error')
  if (error) {
    throw new OidcError(error)
  }

  const rawPending = window.sessionStorage.getItem(PENDING_KEY)
  window.sessionStorage.removeItem(PENDING_KEY)
  const code = params.get('code')
  if (!rawPending || !code) {
    throw new OidcError('missing login context')
  }

  const pending = JSON.parse(rawPending) as PendingLogin
  if (pending.state !== params.get('state')) {
    throw new OidcError('state mismatch')
  }

  const tokens = await requestTokens(settings, {
    grant_type: 'authorization_code',
    code,
    redirect_uri: redirectUri(),
    code_verifier: pending.verifier,
  })
  return toSession(tokens)
}

export async function refreshOidcSession(settings: OidcSettings, session: Session): Promise<Session> {
  if (!session.refreshToken) {
    throw new OidcError('no refresh token')
  }
  const tokens = await requestTokens(settings, {
    grant_type: 'refresh_token',
    refresh_token: session.refreshToken,
  })
  return toSession(tokens, session)
}

export function logoutFromOidc(settings: OidcSettings, session: Session | null): void {
  const params = new URLSearchParams({
    client_id: settings.clientId,
    post_logout_redirect_uri: `${window.location.origin}/`,
  })
  if (session?.idToken) {
    params.set('id_token_hint', session.idToken)
  }
  window.location.assign(`${endpoints(settings).logout}?${params.toString()}`)
}
