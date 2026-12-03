import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { useAuth } from '../auth/useAuth.ts'
import { AuthLayout } from '../components/AuthLayout.tsx'

export function AuthCallbackPage() {
  const { status, config, completeOidc } = useAuth()
  const navigate = useNavigate()
  const handled = useRef(false)
  const [failed, setFailed] = useState(false)

  const unsupported = status === 'ready' && config?.mode !== 'oidc'

  useEffect(() => {
    if (status !== 'ready' || config?.mode !== 'oidc' || handled.current) {
      return
    }
    handled.current = true

    completeOidc(window.location.search)
      .then(() => navigate('/account', { replace: true }))
      .catch(() => setFailed(true))
  }, [status, config, completeOidc, navigate])

  if (failed || unsupported || status === 'error') {
    return (
      <AuthLayout title="Connexion impossible" subtitle="La connexion n’a pas pu aboutir.">
        <p className="credentials-error" role="alert">
          Réessaie dans un instant. Si le problème continue, reviens à l’accueil.
        </p>
        <Link className="button button-primary" to="/login">
          Réessayer
        </Link>
      </AuthLayout>
    )
  }

  return (
    <AuthLayout title="Connexion en cours">
      <p className="auth-subtitle" role="status">
        Un instant…
      </p>
    </AuthLayout>
  )
}
