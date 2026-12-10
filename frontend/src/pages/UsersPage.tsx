import { useState, type FormEvent } from 'react'
import { useApi } from '../api/useApi.ts'
import type { RegisteredUser } from '../api/types.ts'
import { Alert, ErrorNotice, Field, PageHeader, PasswordField } from '../components/ui.tsx'
import { roleLabel } from '../lib/permissions.ts'
import { validateRegistration } from '../lib/registration.ts'

/** Cadastro de funcionários pelo proprietário (`POST /api/v1/auth/register` com token). O Auth não tem listagem de usuários. */
export function UsersPage() {
  const api = useApi()
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [created, setCreated] = useState<RegisteredUser[]>([])

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    const result = validateRegistration({ name, email, password })
    if ('errors' in result) {
      setErrors(result.errors)
      return
    }
    setErrors({})
    setPending(true)
    setError(null)
    try {
      const user = await api.auth.register(result.request, { authenticated: true })
      setCreated((previous) => [user, ...previous])
      setName('')
      setEmail('')
      setPassword('')
    } catch (failure) {
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  return (
    <>
      <PageHeader title="Usuários" />
      <p className="muted">
        O proprietário cadastra funcionários. Cada novo usuário entra com o perfil de funcionário. Este sistema ainda não
        permite listar, editar nem desativar usuários.
      </p>
      <form className="form-row" onSubmit={handleSubmit} noValidate>
        <Field label="Nome" error={errors.name}>
          <input value={name} onChange={(e) => setName(e.target.value)} />
        </Field>
        <Field label="E-mail" error={errors.email}>
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
        </Field>
        <PasswordField label="Senha inicial (8 a 72 caracteres)" error={errors.password} autoComplete="new-password" value={password} onChange={setPassword} />
        <div className="form-actions">
          <button type="submit" disabled={pending}>
            {pending ? 'Cadastrando…' : 'Cadastrar funcionário'}
          </button>
        </div>
      </form>
      <ErrorNotice error={error} />
      {created.length > 0 ? (
        <>
          <h2>Cadastrados nesta sessão</h2>
          {created.map((user) => (
            <Alert key={user.id} kind="success">
              {user.name} ({user.email}) cadastrado como {roleLabel(user.role)}.
            </Alert>
          ))}
        </>
      ) : null}
    </>
  )
}
