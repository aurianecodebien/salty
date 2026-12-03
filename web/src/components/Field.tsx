import { useId } from 'react'
import type { InputHTMLAttributes } from 'react'
import './Field.css'

type FieldProps = Omit<InputHTMLAttributes<HTMLInputElement>, 'id'> & {
  label: string
  hint?: string
}

export function Field({ label, hint, ...inputProps }: FieldProps) {
  const id = useId()
  const hintId = `${id}-hint`

  return (
    <div className="field">
      <label className="field-label" htmlFor={id}>
        {label}
      </label>
      <input
        className="field-input"
        id={id}
        aria-describedby={hint ? hintId : undefined}
        {...inputProps}
      />
      {hint ? (
        <span className="field-hint" id={hintId}>
          {hint}
        </span>
      ) : null}
    </div>
  )
}
