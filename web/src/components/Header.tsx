import { Logo } from './Logo.tsx'
import './Header.css'

export function Header() {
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
      </div>
    </header>
  )
}
