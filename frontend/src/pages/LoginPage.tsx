import { useState, type FormEvent } from 'react'
import { ApiError } from '../api/http.ts'
import { useAuth } from '../auth/useAuth.ts'
import { Alert, ErrorNotice, Field, PasswordField } from '../components/ui.tsx'
import { validateRegistration } from '../lib/registration.ts'

export function LoginPage() {
  const { login, registerFirstOwner, notice } = useAuth()
  const [mode, setMode] = useState<'login' | 'firstAccess'>('login')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [name, setName] = useState('')
  const [confirm, setConfirm] = useState('')
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<unknown>(null)

  async function handleLogin(event: FormEvent) {
    event.preventDefault()
    if (!email.trim() || !password) {
      setErrors({ email: email.trim() ? '' : 'Informe o e-mail.', password: password ? '' : 'Informe a senha.' })
      return
    }
    setErrors({})
    setPending(true)
    setError(null)
    try {
      await login(email, password)
    } catch (failure) {
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  async function handleFirstAccess(event: FormEvent) {
    event.preventDefault()
    const result = validateRegistration({ name, email, password, confirm })
    if ('errors' in result) {
      setErrors(result.errors)
      return
    }
    setErrors({})
    setPending(true)
    setError(null)
    try {
      await registerFirstOwner(result.request)
    } catch (failure) {
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  // Sem token, o cadastro só é aceito enquanto não existir nenhum usuário (seção 12.2).
  const ownerExists = error instanceof ApiError && mode === 'firstAccess' && error.status === 401

  return (
    <main className="auth-page">
      <header className="auth-header">
        <span className="brand-mark"><img src="/assets/figma/wrench.svg" alt="" /></span>
        <span><strong>Ferragista Mundial</strong><small>Gestão da loja</small></span>
      </header>
      <section className="login">
      <div className="auth-intro">
        <p className="section-kicker">ACESSO À LOJA</p>
        <h1>{mode === 'login' ? 'Bem-vindo à Ferragista Mundial' : 'Primeiro acesso'}</h1>
        <p className="muted">{mode === 'login' ? 'Entre com seu e-mail e senha para acessar a gestão da loja.' : 'Cadastre o proprietário para começar a usar o sistema.'}</p>
      </div>
      {notice ? <Alert kind="warning">{notice}</Alert> : null}

      <div className="tabs" role="tablist">
        <button type="button" role="tab" aria-selected={mode === 'login'} onClick={() => switchMode('login')}>
          Entrar
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={mode === 'firstAccess'}
          onClick={() => switchMode('firstAccess')}
        >
          Primeiro acesso
        </button>
      </div>

      {mode === 'login' ? (
        <form className="form-column" onSubmit={handleLogin} noValidate>
          <Field label="E-mail" error={errors.email}>
            <input type="email" autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} />
          </Field>
          <PasswordField label="Senha" error={errors.password} autoComplete="current-password" value={password} onChange={setPassword} />
          <button type="submit" disabled={pending}>
            {pending ? 'Entrando…' : 'Entrar'}
          </button>
        </form>
      ) : (
        <form className="form-column" onSubmit={handleFirstAccess} noValidate>
          <p className="muted">
            Use esta opção somente na primeira vez, para cadastrar o proprietário. Depois que o proprietário existe, os
            funcionários são cadastrados por ele, dentro do sistema.
          </p>
          <Field label="Nome" error={errors.name}>
            <input autoComplete="name" value={name} onChange={(e) => setName(e.target.value)} />
          </Field>
          <Field label="E-mail" error={errors.email}>
            <input type="email" autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} />
          </Field>
          <PasswordField label="Senha (8 a 72 caracteres)" error={errors.password} autoComplete="new-password" value={password} onChange={setPassword} />
          <PasswordField label="Confirmar senha" error={errors.confirm} autoComplete="new-password" value={confirm} onChange={setConfirm} />
          <button type="submit" disabled={pending}>
            {pending ? 'Cadastrando…' : 'Cadastrar proprietário'}
          </button>
        </form>
      )}

      {ownerExists ? (
        <Alert kind="warning">
          Já existe um proprietário cadastrado. Use a aba “Entrar”; novos funcionários são cadastrados pelo proprietário.
        </Alert>
      ) : (
        <ErrorNotice error={error} />
      )}
      </section>
      <p className="auth-footer"><img src="/assets/figma/lock.svg" alt="" /> Acesso protegido. Somente usuários autorizados.</p>
    </main>
  )

  function switchMode(next: 'login' | 'firstAccess') {
    setMode(next)
    setErrors({})
    setError(null)
  }
}
