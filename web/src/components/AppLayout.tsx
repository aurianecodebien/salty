import { useEffect } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router'
import { useAuth } from '../auth/useAuth.ts'
import { Footer } from './Footer.tsx'
import { Logo } from './Logo.tsx'
import { APP_NAV } from './navigation.ts'
import './AppLayout.css'

function ScrollToTop() {
  const { pathname } = useLocation()
  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'instant' })
  }, [pathname])
  return null
}

export function AppLayout() {
  const { status, user, logout } = useAuth()
  const items = APP_NAV.filter((item) => !item.requiresAuth || user)

  return (
    <div className="app-shell">
      <ScrollToTop />
      <a className="skip-link" href="#contenu">
        Aller au contenu
      </a>
      <header className="site-header app-header">
        <div className="container app-header-inner">
          <Link to="/" className="app-header-logo" aria-label="Salty, retour à l’accueil">
            <Logo />
          </Link>
          {items.length > 0 ? (
            <nav className="app-nav" aria-label="Navigation principale">
              {items.map((item) => (
                <NavLink key={item.to} to={item.to} className="app-nav-link">
                  {item.label}
                </NavLink>
              ))}
            </nav>
          ) : null}
          <div className="app-actions">
            {status === 'ready' && user ? (
              <button className="button button-ghost button-small" type="button" onClick={logout}>
                Se déconnecter
              </button>
            ) : null}
            {status === 'ready' && !user ? (
              <>
                <Link className="app-login" to="/login">
                  Se connecter
                </Link>
                <Link className="button button-primary button-small" to="/register">
                  Créer un compte
                </Link>
              </>
            ) : null}
          </div>
        </div>
      </header>
      <main id="contenu" className="app-main">
        <Outlet />
      </main>
      <Footer />
    </div>
  )
}
