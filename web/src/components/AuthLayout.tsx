import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { Logo } from './Logo.tsx'
import './AuthLayout.css'

type AuthLayoutProps = {
  title: string
  subtitle?: string
  children: ReactNode
}

export function AuthLayout({ title, subtitle, children }: AuthLayoutProps) {
  return (
    <div className="auth-page">
      <header className="container auth-header">
        <Link to="/" className="auth-logo" aria-label="Salty, retour à l’accueil">
          <Logo />
        </Link>
        <Link to="/" className="auth-back">
          Retour au site
        </Link>
      </header>
      <main className="auth-main">
        <div className="auth-card">
          <h1 className="auth-title">{title}</h1>
          {subtitle ? <p className="auth-subtitle">{subtitle}</p> : null}
          {children}
        </div>
      </main>
    </div>
  )
}
