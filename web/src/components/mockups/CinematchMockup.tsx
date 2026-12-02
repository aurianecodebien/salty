import { CloseIcon, HeartIcon } from '../Icons.tsx'
import './Mockups.css'

const people = [
  { initial: 'M', color: '#f0806a' },
  { initial: 'L', color: '#f2b84b' },
  { initial: 'S', color: '#8fb8f2' },
  { initial: 'T', color: '#b8d99a' },
]

const reasons = [
  'Léa et Sam l’ont dans leur watchlist',
  'Vous avez adoré Le Voyage de Chihiro',
]

export function CinematchMockup() {
  return (
    <div className="phone" aria-hidden="true">
      <div className="phone-screen cinematch">
        <div className="cinematch-top">
          <span className="cinematch-name">Soirée vendredi</span>
          <span className="cinematch-code">Code PIXEL-42 · film 1 sur 12</span>
        </div>
        <div className="cinematch-people">
          <span className="cinematch-avatars">
            {people.map((person) => (
              <span key={person.initial} style={{ background: person.color }}>
                {person.initial}
              </span>
            ))}
          </span>
          <span>4 participants</span>
        </div>
        <div className="cinematch-deck">
          <div className="cinematch-card">
            <div className="cinematch-poster">
              <span className="cinematch-score">92 % compatibles avec le groupe</span>
              <span className="cinematch-film">Le Garçon et le Héron</span>
              <span className="cinematch-meta">Hayao Miyazaki · 2023 · 2h04</span>
            </div>
            <div className="cinematch-why">
              <span className="cinematch-why-title">Pourquoi pour vous</span>
              {reasons.map((reason) => (
                <span key={reason} className="cinematch-reason">
                  {reason}
                </span>
              ))}
            </div>
          </div>
        </div>
        <div className="cinematch-actions">
          <span className="cinematch-pass">
            <CloseIcon size={22} />
          </span>
          <span className="cinematch-seen">Déjà vu</span>
          <span className="cinematch-like">
            <HeartIcon size={22} />
          </span>
        </div>
      </div>
    </div>
  )
}
