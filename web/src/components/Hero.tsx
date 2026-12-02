import { JournalMockup } from './mockups/JournalMockup.tsx'
import './Hero.css'

export function Hero() {
  return (
    <section className="hero" id="top">
      <div className="container hero-inner">
        <div className="hero-copy">
          <span className="eyebrow">Application cinéma · hors ligne</span>
          <h1>
            Ton cinéma, <span className="hero-highlight">même sans réseau.</span>
          </h1>
          <p className="hero-lead">
            Salty est ton journal de visionnage, l’album de tes séances et l’outil pour choisir
            un film entre amis. Tout fonctionne hors ligne et se synchronise au retour du réseau.
          </p>
          <div className="hero-actions">
            <span className="button button-primary" role="button" aria-disabled="true">
              Bientôt sur Android
            </span>
            <a className="button button-ghost" href="#fonctionnalites">
              Découvrir Salty
            </a>
          </div>
        </div>
        <div className="hero-visual">
          <JournalMockup />
        </div>
      </div>
    </section>
  )
}
