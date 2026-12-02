import { SearchIcon, CameraIcon } from '../Icons.tsx'
import './Mockups.css'

const entries = [
  {
    title: 'Perfect Days',
    short: 'PERFECT DAYS',
    year: '2023',
    poster: '#3d5a6c',
    context: 'Hier · Le Champo · avec Léa',
    stars: '★★★★½',
    memory: '3 souvenirs',
  },
  {
    title: 'Anatomie d’une chute',
    short: 'ANATOMIE',
    year: '2023',
    poster: '#7a4b3a',
    context: 'Samedi · à la maison',
    stars: '★★★★',
    memory: null,
  },
  {
    title: 'Past Lives',
    short: 'PAST LIVES',
    year: '2023',
    poster: '#4e4a6e',
    context: 'Mercredi · MK2 Bibliothèque · avec Sam',
    stars: '★★★★★',
    memory: 'Ticket',
  },
]

export function JournalMockup() {
  return (
    <div className="phone" aria-hidden="true">
      <div className="phone-screen journal">
        <div className="journal-top">
          <span className="journal-brand">
            salty<span className="journal-dot">.</span>
          </span>
          <span className="sync-pill">
            <span className="sync-dot" />
            Hors ligne · 3 en attente
          </span>
        </div>
        <div className="journal-heading">
          <span className="journal-title">Mon journal</span>
          <span className="journal-sub">Décembre · 14 films vus · 6 souvenirs ajoutés</span>
        </div>
        <div className="journal-search">
          <SearchIcon size={16} />
          <span>« un film qui m’a fait pleurer en hiver »</span>
          <span className="journal-search-tag">Local</span>
        </div>
        <span className="journal-section">Derniers visionnages</span>
        <ul className="journal-list">
          {entries.map((entry) => (
            <li key={entry.title} className="journal-entry">
              <span className="journal-poster" style={{ background: entry.poster }}>
                {entry.short}
              </span>
              <span className="journal-body">
                <span className="journal-name">
                  {entry.title} <span className="journal-year">{entry.year}</span>
                </span>
                <span className="journal-context">{entry.context}</span>
                <span className="journal-meta">
                  <span className="journal-stars">{entry.stars}</span>
                  {entry.memory ? (
                    <span className="journal-chip">
                      <CameraIcon size={11} />
                      {entry.memory}
                    </span>
                  ) : null}
                </span>
              </span>
            </li>
          ))}
        </ul>
      </div>
    </div>
  )
}
