import { useEffect, useRef } from 'react'
import { Link, Navigate } from 'react-router'
import { useAuth } from '../auth/useAuth.ts'
import { AuthLayout } from '../components/AuthLayout.tsx'
import { CredentialsForm } from './CredentialsForm.tsx'

type AuthPageProps = { kind: 'login' | 'register' }

const copy = {
  login: {
    title: 'Content de te revoir',
    subtitle: 'Connecte-toi pour retrouver ton journal.',
  },
  register: {
    title: 'Crée ton compte',
    subtitle: 'Un compte pour ton journal, tes souvenirs et CinéMatch.',
  },
}

function OidcRedirect({ kind }: AuthPageProps) {
  const { startOidc } = useAuth()
  const started = useRef(false)

  useEffect(() => {
    if (started.current) {
      return
    }
    started.current = true
    void startOidc(kind)
  }, [kind, startOidc])

  return (
    <p className="auth-subtitle" role="status">
      Redirection vers la page de connexion sécurisée…
    </p>
  )
}

export function AuthPage({ kind }: AuthPageProps) {
  const { status, config, user } = useAuth()

  if (user) {
    return <Navigate to="/account" replace />
  }

  let content
  if (status === 'loading') {
    content = (
      <p className="auth-subtitle" role="status">
        Chargement…
      </p>
    )
  } else if (status === 'error' || !config) {
    content = (
      <p className="credentials-error" role="alert">
        Le service d’authentification est indisponible pour le moment. <Link to="/">Retour à l’accueil</Link>
      </p>
    )
  } else if (config.mode === 'oidc') {
    content = <OidcRedirect kind={kind} />
  } else {
    content = <CredentialsForm kind={kind} />
  }

  return (
    <AuthLayout title={copy[kind].title} subtitle={copy[kind].subtitle}>
      {content}
    </AuthLayout>
  )
}
