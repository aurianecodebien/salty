import { Link } from 'react-router'
import { Logo } from './Logo.tsx'
import './Cta.css'

export function Cta() {
  return (
    <section className="section cta" aria-labelledby="cta-title">
      <div className="container cta-inner">
        <Logo />
        <h2 className="section-title" id="cta-title">
          Bientôt dans ta poche
        </h2>
        <p className="section-lead">
          Salty arrive sur Android. En attendant, garde un œil sur cette page.
        </p>
        <div className="cta-actions">
          <span className="button button-primary" role="button" aria-disabled="true">
            Bientôt sur Android
          </span>
          <Link className="button button-ghost" to="/register">
            Créer un compte
          </Link>
        </div>
      </div>
    </section>
  )
}
