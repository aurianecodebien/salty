import { Cta } from '../components/Cta.tsx'
import { Footer } from '../components/Footer.tsx'
import { Header } from '../components/Header.tsx'
import { Hero } from '../components/Hero.tsx'
import { CinematchMockup } from '../components/mockups/CinematchMockup.tsx'
import { MemoriesMockup } from '../components/mockups/MemoriesMockup.tsx'
import { OfflineFirst } from '../components/OfflineFirst.tsx'
import { Pillars } from '../components/Pillars.tsx'
import { Showcase } from '../components/Showcase.tsx'

export function LandingPage() {
  return (
    <>
      <a className="skip-link" href="#contenu">
        Aller au contenu
      </a>
      <Header />
      <main id="contenu">
        <Hero />
        <Pillars />
        <Showcase
          id="memories"
          eyebrow="Memories"
          title="Le film, et tout ce qui l’entoure"
          text="Associe des photos, le ticket et quelques lignes à chaque visionnage. Dans un an, tu retrouveras la soirée, pas juste le titre."
          points={[
            'Capture une photo directement depuis l’app',
            'Importe celles de ta galerie',
            'Reconnaissance du ticket de cinéma',
            'Tout reste accessible hors ligne',
          ]}
          accent="var(--sky)"
        >
          <MemoriesMockup />
        </Showcase>
        <Showcase
          id="cinematch"
          eyebrow="CinéMatch"
          title="Un film pour tout le groupe"
          text="Crée une session, invite tes amis avec un QR code et swipez chacun de votre côté. Salty met en avant les films qui font consensus."
          points={[
            'Propositions basées sur vos goûts, vos historiques et vos watchlists',
            'Les raisons de chaque suggestion, expliquées',
            'Résultat partagé : qui est partant, et pour quoi',
            'Ajout du film choisi au journal de chacun',
          ]}
          accent="var(--coral)"
          reverse
        >
          <CinematchMockup />
        </Showcase>
        <OfflineFirst />
        <Cta />
      </main>
      <Footer />
    </>
  )
}
