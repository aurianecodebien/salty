import { Link } from 'react-router'
import { useAuth } from '../auth/useAuth.ts'
import { Logo } from './Logo.tsx'
import './Header.css'

export function Header() {
  const { status, user } = useAuth()

  return (
    <header className="site-header">
      <div className="container site-header-inner">
        <a href="#top" className="site-header-logo" aria-label="Salty, retour en haut">
          <Logo />
        </a>
        <nav className="site-nav" aria-label="Navigation principale">
          <a href="#fonctionnalites">Fonctionnalités</a>
          <a href="#memories">Memories</a>
          <a href="#cinematch">CinéMatch</a>
          <a href="#hors-ligne">Hors ligne</a>
        </nav>
        <div className="site-actions">
          {status === 'ready' && user ? (
            <Link className="button button-primary button-small" to="/account">
              Mon espace
            </Link>
          ) : null}
          {status === 'ready' && !user ? (
            <>
              <Link className="site-login" to="/login">
                Se connecter
              </Link>
              <Link className="button button-primary button-small site-register" to="/register">
                Créer un compte
              </Link>
            </>
          ) : null}
        </div>
      </div>
    </header>
  )
}
