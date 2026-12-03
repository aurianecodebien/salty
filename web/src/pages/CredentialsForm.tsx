import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { ApiError } from '../auth/api.ts'
import { useAuth } from '../auth/useAuth.ts'
import { Field } from '../components/Field.tsx'
import './CredentialsForm.css'

type CredentialsFormProps = { kind: 'login' | 'register' }

const MIN_PASSWORD_LENGTH = 8

function messageFor(error: unknown, kind: 'login' | 'register'): string {
  if (error instanceof ApiError) {
    if (error.status === 0) {
      return 'Impossible de joindre le serveur. Réessaie dans un instant.'
    }
    if (error.status === 401) {
      return 'Email ou mot de passe incorrect.'
    }
    if (error.status === 409) {
      return 'Un compte existe déjà avec cet email.'
    }
    if (error.status === 400) {
      return kind === 'register'
        ? 'Vérifie ton email et choisis un mot de passe de 8 à 72 caractères.'
        : 'Vérifie ton email et ton mot de passe.'
    }
  }
  return 'Une erreur est survenue. Réessaie dans un instant.'
}

export function CredentialsForm({ kind }: CredentialsFormProps) {
  const { loginWithPassword, registerWithPassword } = useAuth()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirmation, setConfirmation] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const registering = kind === 'register'

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)

    if (registering && password.length < MIN_PASSWORD_LENGTH) {
      setError('Ton mot de passe doit faire au moins 8 caractères.')
      return
    }
    if (registering && password !== confirmation) {
      setError('Les deux mots de passe ne correspondent pas.')
      return
    }

    setSubmitting(true)
    try {
      if (registering) {
        await registerWithPassword(email, password)
      } else {
        await loginWithPassword(email, password)
      }
      navigate('/account', { replace: true })
    } catch (failure) {
      setError(messageFor(failure, kind))
      setSubmitting(false)
    }
  }

  return (
    <form className="credentials" onSubmit={handleSubmit} noValidate={false}>
      <Field
        label="Email"
        type="email"
        name="email"
        autoComplete="email"
        placeholder="toi@exemple.fr"
        required
        value={email}
        onChange={(event) => setEmail(event.target.value)}
      />
      <Field
        label="Mot de passe"
        type="password"
        name="password"
        autoComplete={registering ? 'new-password' : 'current-password'}
        required
        minLength={registering ? MIN_PASSWORD_LENGTH : undefined}
        hint={registering ? '8 caractères minimum.' : undefined}
        value={password}
        onChange={(event) => setPassword(event.target.value)}
      />
      {registering ? (
        <Field
          label="Confirme le mot de passe"
          type="password"
          name="confirmation"
          autoComplete="new-password"
          required
          value={confirmation}
          onChange={(event) => setConfirmation(event.target.value)}
        />
      ) : null}
      {error ? (
        <p className="credentials-error" role="alert">
          {error}
        </p>
      ) : null}
      <button className="button button-primary credentials-submit" type="submit" disabled={submitting}>
        {submitting ? 'Un instant…' : registering ? 'Créer mon compte' : 'Se connecter'}
      </button>
      <p className="credentials-switch">
        {registering ? (
          <>
            Déjà un compte ? <Link to="/login">Se connecter</Link>
          </>
        ) : (
          <>
            Pas encore de compte ? <Link to="/register">Créer un compte</Link>
          </>
        )}
      </p>
    </form>
  )
}
