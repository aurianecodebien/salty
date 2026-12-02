import { CameraIcon } from '../Icons.tsx'
import './Mockups.css'

const tags = ['Avec Léa', 'Pluie', 'Cinéma de quartier']

export function MemoriesMockup() {
  return (
    <div className="phone" aria-hidden="true">
      <div className="phone-screen memories">
        <div className="memories-cover">
          <span className="memories-date">Mardi 1 déc. · Le Champo · avec Léa</span>
          <span className="memories-title">Perfect Days</span>
          <span className="memories-rating">
            ★★★★½ <span>· Wim Wenders, 2023</span>
          </span>
        </div>
        <div className="memories-body">
          <div className="memories-grid">
            <span className="memories-photo memories-photo-wide">Photo · la façade au néon</span>
            <span className="memories-photo memories-photo-warm">Photo · Léa</span>
            <span className="memories-add">
              <CameraIcon size={16} />
              Ajouter
            </span>
          </div>
          <div className="ticket">
            <div className="ticket-main">
              <span className="ticket-label">Ticket reconnu</span>
              <dl className="ticket-fields">
                <div>
                  <dt>Cinéma</dt>
                  <dd>Le Champo</dd>
                </div>
                <div>
                  <dt>Séance</dt>
                  <dd>20:30 · VOST</dd>
                </div>
                <div>
                  <dt>Salle</dt>
                  <dd>1 · rang F</dd>
                </div>
              </dl>
            </div>
            <span className="ticket-stub" />
          </div>
          <p className="memories-text">
            Salle pleine pour un mardi. On a marché jusqu’à la Seine sans rien dire.
          </p>
          <ul className="memories-tags">
            {tags.map((tag) => (
              <li key={tag}>{tag}</li>
            ))}
          </ul>
        </div>
      </div>
    </div>
  )
}
