import type { CSSProperties, ReactElement } from 'react'
import { CameraIcon, CheckIcon, GroupIcon, JournalIcon } from './Icons.tsx'
import './Pillars.css'

type Pillar = {
  title: string
  text: string
  points: string[]
  accent: string
  icon: ReactElement
}

const pillars: Pillar[] = [
  {
    title: 'Ton journal',
    text: 'Chaque film vu, noté, retrouvé. Ton historique te ressemble et reste à toi.',
    points: [
      'Notes et critiques',
      'Historique de tes visionnages',
      'Listes personnalisées',
      'Statistiques personnelles',
    ],
    accent: 'var(--amber)',
    icon: <JournalIcon />,
  },
  {
    title: 'Memories',
    text: 'Garde la trace de la séance, pas seulement du film : photos, ticket, anecdotes.',
    points: [
      'Photos prises dans l’app ou importées',
      'Tickets de cinéma conservés',
      'Une galerie de souvenirs',
      'Un album par visionnage',
    ],
    accent: 'var(--sky)',
    icon: <CameraIcon />,
  },
  {
    title: 'CinéMatch',
    text: 'Fini les « et toi, tu veux voir quoi ? ». Swipez, le groupe trouve son film.',
    points: [
      'Invitation par QR code',
      'Swipe pour accepter ou refuser',
      'Match détecté en temps réel',
      'Propositions selon vos goûts',
    ],
    accent: 'var(--coral)',
    icon: <GroupIcon />,
  },
]

export function Pillars() {
  return (
    <section className="section" id="fonctionnalites" aria-labelledby="pillars-title">
      <div className="container">
        <span className="eyebrow">Fonctionnalités</span>
        <h2 className="section-title" id="pillars-title">
          Trois façons d’aimer le cinéma
        </h2>
        <p className="section-lead">
          Découvre, note, garde des souvenirs et choisis à plusieurs, avec le catalogue TMDB sous
          la main.
        </p>
        <ul className="pillars">
          {pillars.map((pillar) => (
            <li
              key={pillar.title}
              className="pillar"
              style={{ '--accent': pillar.accent } as CSSProperties}
            >
              <span className="pillar-icon">{pillar.icon}</span>
              <h3>{pillar.title}</h3>
              <p className="pillar-text">{pillar.text}</p>
              <ul className="pillar-points">
                {pillar.points.map((point) => (
                  <li key={point}>
                    <CheckIcon />
                    {point}
                  </li>
                ))}
              </ul>
            </li>
          ))}
        </ul>
      </div>
    </section>
  )
}
