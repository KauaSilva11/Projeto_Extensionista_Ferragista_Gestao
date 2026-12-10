import { useState, type ReactNode } from 'react'
import { errorMessage } from '../lib/errors.ts'

export function Alert({ kind, children }: { kind: 'error' | 'success' | 'warning' | 'info'; children: ReactNode }) {
  return (
    <div className={`alert alert-${kind}`} role={kind === 'error' ? 'alert' : 'status'}>
      {children}
    </div>
  )
}

/** Erro de chamada à API, com a mensagem do serviço quando existe. */
export function ErrorNotice({ error }: { error: unknown }) {
  if (!error) {
    return null
  }
  return <Alert kind="error">{errorMessage(error)}</Alert>
}

export function Loading({ label = 'Carregando…' }: { label?: string }) {
  return <p className="muted">{label}</p>
}

export function PageHeader({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="page-header">
      <h1>{title}</h1>
      <div className="page-actions">{children}</div>
    </div>
  )
}

export function Field({ label, error, children }: { label: string; error?: string | null; children: ReactNode }) {
  return (
    <label className="field">
      <span>{label}</span>
      {children}
      {error ? <small className="field-error">{error}</small> : null}
    </label>
  )
}

export function PasswordField({
  label,
  error,
  autoComplete,
  value,
  onChange,
}: {
  label: string
  error?: string | null
  autoComplete: string
  value: string
  onChange: (value: string) => void
}) {
  const [visible, setVisible] = useState(false)
  return (
    <Field label={label} error={error}>
      <span className="password-input">
        <input
          type={visible ? 'text' : 'password'}
          autoComplete={autoComplete}
          value={value}
          onChange={(event) => onChange(event.target.value)}
        />
        <button
          type="button"
          className="password-toggle"
          aria-label={visible ? 'Ocultar senha' : 'Mostrar senha'}
          aria-pressed={visible}
          onClick={() => setVisible((current) => !current)}
        >
          <img src="/assets/figma/eye.svg" alt="" />
          {visible ? 'Ocultar' : 'Mostrar'}
        </button>
      </span>
    </Field>
  )
}

export function Badge({ tone, children }: { tone: 'green' | 'red' | 'amber' | 'gray'; children: ReactNode }) {
  return <span className={`badge badge-${tone}`}>{children}</span>
}

export function Pagination({
  page,
  totalPages,
  totalElements,
  onPage,
}: {
  page: number
  totalPages: number
  totalElements: number
  onPage: (page: number) => void
}) {
  if (totalPages <= 1) {
    return <p className="muted">{totalElements} registro(s)</p>
  }
  return (
    <div className="pagination">
      <button type="button" onClick={() => onPage(page - 1)} disabled={page <= 0}>
        Anterior
      </button>
      <span>
        Página {page + 1} de {totalPages} ({totalElements} registros)
      </span>
      <button type="button" onClick={() => onPage(page + 1)} disabled={page + 1 >= totalPages}>
        Próxima
      </button>
    </div>
  )
}
