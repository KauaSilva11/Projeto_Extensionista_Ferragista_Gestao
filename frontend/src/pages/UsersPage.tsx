import { useState, type FormEvent } from 'react'
import { useApi } from '../api/useApi.ts'
import type { RegisteredUser } from '../api/types.ts'
import { Alert, ErrorNotice, Field, Loading, PageHeader, PasswordField } from '../components/ui.tsx'
import { useAsync } from '../hooks/useAsync.ts'
import { roleLabel } from '../lib/permissions.ts'
import { validateRegistration } from '../lib/registration.ts'

/** Cadastro e gestão de funcionários pelo proprietário. Remover o acesso inativa a conta. */
export function UsersPage() {
  const api = useApi()
  const users = useAsync(() => api.auth.listUsers(), [api])
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [editing, setEditing] = useState<RegisteredUser | null>(null)
  const [editName, setEditName] = useState('')
  const [editEmail, setEditEmail] = useState('')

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
      await api.auth.register(result.request, { authenticated: true })
      setName('')
      setEmail('')
      setPassword('')
      users.reload()
    } catch (failure) {
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  function beginEdit(user: RegisteredUser) {
    setEditing(user)
    setEditName(user.name)
    setEditEmail(user.email)
    setError(null)
  }

  async function saveEdit(event: FormEvent) {
    event.preventDefault()
    if (!editing) return
    const nextErrors: Record<string, string> = {}
    const normalizedName = editName.trim()
    const normalizedEmail = editEmail.trim()
    if (!normalizedName) nextErrors.name = 'Informe o nome.'
    else if (normalizedName.length > 255) nextErrors.name = 'O nome pode ter no máximo 255 caracteres.'
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalizedEmail) || normalizedEmail.length > 255) {
      nextErrors.email = 'Informe um e-mail válido (até 255 caracteres).'
    }
    setErrors(nextErrors)
    if (Object.keys(nextErrors).length) return

    setPending(true)
    setError(null)
    try {
      await api.auth.updateUser(editing.id, { name: normalizedName, email: normalizedEmail })
      setEditing(null)
      users.reload()
    } catch (failure) {
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  async function remove(user: RegisteredUser) {
    if (!window.confirm(`Remover o acesso de ${user.name}? A conta será inativada e não poderá mais entrar.`)) return
    setPending(true)
    setError(null)
    try {
      await api.auth.removeUser(user.id)
      if (editing?.id === user.id) setEditing(null)
      users.reload()
    } catch (failure) {
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  return (
    <>
      <PageHeader title="Usuários" />
      <p className="muted">Cadastre funcionários, atualize nome e e-mail ou remova o acesso à loja.</p>
      <form className="form-row" onSubmit={handleSubmit} noValidate>
        <Field label="Nome" error={errors.name}>
          <input value={name} onChange={(e) => setName(e.target.value)} />
        </Field>
        <Field label="E-mail" error={errors.email}>
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
        </Field>
        <PasswordField label="Senha inicial (8 a 72 caracteres)" error={errors.password} autoComplete="new-password" value={password} onChange={setPassword} />
        <div className="form-actions">
          <button type="submit" disabled={pending}>{pending ? 'Salvando…' : 'Cadastrar funcionário'}</button>
        </div>
      </form>

      <h2>Funcionários cadastrados</h2>
      <p className="muted">A lista mostra contas ativas. Remover o acesso inativa a conta e impede novos logins.</p>
      <ErrorNotice error={error ?? users.error} />
      {users.loading && !users.data ? <Loading label="Carregando funcionários…" /> : null}
      {users.data ? (
        users.data.length ? (
          <table>
            <thead><tr><th>Nome</th><th>E-mail</th><th>Perfil</th><th>Ações</th></tr></thead>
            <tbody>
              {users.data.map((user) => (
                <tr key={user.id}>
                  {editing?.id === user.id ? (
                    <td colSpan={4}>
                      <form className="form-row user-edit-form" onSubmit={saveEdit} noValidate>
                        <Field label="Nome" error={errors.name}>
                          <input value={editName} maxLength={255} onChange={(event) => setEditName(event.target.value)} />
                        </Field>
                        <Field label="E-mail" error={errors.email}>
                          <input type="email" value={editEmail} maxLength={255} onChange={(event) => setEditEmail(event.target.value)} />
                        </Field>
                        <div className="form-actions">
                          <button type="submit" disabled={pending}>{pending ? 'Salvando…' : 'Salvar'}</button>
                          <button type="button" className="secondary" onClick={() => { setEditing(null); setErrors({}) }} disabled={pending}>Cancelar</button>
                        </div>
                      </form>
                    </td>
                  ) : (
                    <>
                      <td>{user.name}</td>
                      <td>{user.email}</td>
                      <td>{roleLabel(user.role)}</td>
                      <td className="actions user-actions">
                        <button type="button" className="secondary" onClick={() => beginEdit(user)} disabled={pending}>Editar</button>
                        <button type="button" className="danger" onClick={() => void remove(user)} disabled={pending}>Remover acesso</button>
                      </td>
                    </>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        ) : <Alert kind="info">Nenhum funcionário cadastrado ainda.</Alert>
      ) : null}
    </>
  )
}
