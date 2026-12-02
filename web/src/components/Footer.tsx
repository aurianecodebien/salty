import tmdbLogo from '../assets/tmdb.svg'
import { Logo } from './Logo.tsx'
import './Footer.css'

export function Footer() {
  return (
    <footer className="site-footer">
      <div className="container site-footer-inner">
        <div className="site-footer-brand">
          <Logo size="sm" />
          <p>Projet étudiant autour du cinéma.</p>
        </div>
        <div className="site-footer-tmdb">
          <a
            href="https://www.themoviedb.org"
            target="_blank"
            rel="noopener noreferrer"
            aria-label="The Movie Database (TMDB)"
          >
            <img src={tmdbLogo} alt="TMDB" width="136" height="18" />
          </a>
          <p lang="en">
            This product uses the TMDB API but is not endorsed or certified by TMDB.
          </p>
        </div>
      </div>
    </footer>
  )
}
