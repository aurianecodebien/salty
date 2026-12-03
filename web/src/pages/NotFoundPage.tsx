import { Link } from 'react-router'
import { AuthLayout } from '../components/AuthLayout.tsx'

export function NotFoundPage() {
  return (
    <AuthLayout title="Page introuvable" subtitle="Cette page n’existe pas, ou plus.">
      <Link className="button button-primary" to="/">
        Retour à l’accueil
      </Link>
    </AuthLayout>
  )
}
