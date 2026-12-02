import type { CSSProperties, ReactNode } from 'react'
import './Showcase.css'

type ShowcaseProps = {
  id: string
  eyebrow: string
  title: string
  text: string
  points: string[]
  accent: string
  reverse?: boolean
  children: ReactNode
}

export function Showcase({
  id,
  eyebrow,
  title,
  text,
  points,
  accent,
  reverse = false,
  children,
}: ShowcaseProps) {
  return (
    <section
      className="section showcase"
      id={id}
      aria-labelledby={`${id}-title`}
      style={{ '--accent': accent } as CSSProperties}
    >
      <div className={`container showcase-inner${reverse ? ' showcase-reverse' : ''}`}>
        <div className="showcase-copy">
          <span className="eyebrow">{eyebrow}</span>
          <h2 className="section-title" id={`${id}-title`}>
            {title}
          </h2>
          <p className="section-lead">{text}</p>
          <ul className="showcase-points">
            {points.map((point) => (
              <li key={point}>{point}</li>
            ))}
          </ul>
        </div>
        <div className="showcase-visual">{children}</div>
      </div>
    </section>
  )
}
