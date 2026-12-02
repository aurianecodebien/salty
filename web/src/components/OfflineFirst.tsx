import './OfflineFirst.css'

const steps = [
  {
    title: 'Tu notes, tu photographies',
    text: 'Une critique, un ticket, une photo : tout est enregistré d’abord sur ton téléphone.',
  },
  {
    title: 'Rien ne bloque',
    text: 'Pas de réseau dans la salle ou dans le métro ? Tes données restent accessibles.',
  },
  {
    title: 'Ça se synchronise',
    text: 'Au retour du réseau, tes modifications en attente partent toutes seules.',
  },
]

export function OfflineFirst() {
  return (
    <section className="section offline" id="hors-ligne" aria-labelledby="offline-title">
      <div className="container">
        <div className="offline-panel">
          <div className="offline-head">
            <span className="eyebrow">Hors ligne d’abord</span>
            <h2 className="section-title" id="offline-title">
              Le réseau, c’est un bonus
            </h2>
            <p className="section-lead">
              Salty garde tes données sur ton appareil. Internet sert à synchroniser et à
              découvrir, jamais à te laisser en plan.
            </p>
          </div>
          <ol className="offline-steps">
            {steps.map((step, index) => (
              <li key={step.title} className="offline-step">
                <span className="offline-number">{index + 1}</span>
                <h3>{step.title}</h3>
                <p>{step.text}</p>
              </li>
            ))}
          </ol>
        </div>
      </div>
    </section>
  )
}
