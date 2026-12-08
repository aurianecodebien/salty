import { useEffect, useState } from 'react'
import { fetchProfile } from '../auth/api.ts'
import { useAuth } from '../auth/useAuth.ts'
import { usePageTitle } from '../hooks/usePageTitle.ts'
import './AccountPage.css'

type Check = 'pending' | 'ok' | 'failed'

export function AccountPage() {
  const { user, getToken, logout } = useAuth()
  const [check, setCheck] = useState<Check>('pending')
  usePageTitle('Mon espace')

  useEffect(() => {
    let cancelled = false

    async function verify() {
      const token = await getToken()
      if (!token) {
        if (!cancelled) {
          logout()
        }
        return
      }
      try {
        await fetchProfile(token)
        if (!cancelled) {
          setCheck('ok')
        }
      } catch {
        if (!cancelled) {
          setCheck('failed')
        }
      }
    }

    void verify()
    return () => {
      cancelled = true
    }
  }, [getToken, logout])

  return (
    <div className="container account-page">
      <header className="page-header">
        <h1 className="page-title">Mon espace</h1>
        <p className="page-subtitle">Te voilà connecté à Salty.</p>
      </header>
      <dl className="account-details">
        <div>
          <dt>Email</dt>
          <dd>{user?.email || 'Compte connecté'}</dd>
        </div>
        <div>
          <dt>Session</dt>
          <dd className={`account-status account-status-${check}`}>
            {check === 'pending' ? 'Vérification…' : null}
            {check === 'ok' ? 'Active' : null}
            {check === 'failed' ? 'Impossible de vérifier' : null}
          </dd>
        </div>
      </dl>
      <p className="account-note">
        Le journal, les souvenirs et CinéMatch arrivent bientôt sur le web. En attendant, tout se passe
        sur l’application mobile.
      </p>
      <div className="account-actions">
        <button className="button button-ghost" type="button" onClick={logout}>
          Se déconnecter
        </button>
      </div>
    </div>
  )
}
