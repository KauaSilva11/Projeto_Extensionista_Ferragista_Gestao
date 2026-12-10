import type { Role } from '../lib/permissions.ts'

export interface Session {
  token: string
  userId: string
  email: string
  role: Role
  /** Instante de expiração do token, em milissegundos desde a época. */
  expiresAt: number
}

function base64UrlDecode(segment: string): string {
  const base64 = segment.replace(/-/g, '+').replace(/_/g, '/')
  const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4)
  const binary = atob(padded)
  const bytes = Uint8Array.from(binary, (char) => char.charCodeAt(0))
  return new TextDecoder().decode(bytes)
}

/**
 * Lê as claims do JWT do Auth (`sub`, `email`, `role`, `exp`) para mostrar o usuário e esconder opções. Não
 * verifica a assinatura: quem valida o token são os serviços. Retorna `null` para token malformado.
 */
export function readSession(token: string): Session | null {
  const parts = token.split('.')
  if (parts.length !== 3) {
    return null
  }
  try {
    const claims = JSON.parse(base64UrlDecode(parts[1])) as Record<string, unknown>
    const { sub, email, role, exp } = claims
    if (typeof sub !== 'string' || typeof exp !== 'number') {
      return null
    }
    if (role !== 'PROPRIETARIO' && role !== 'FUNCIONARIO') {
      return null
    }
    return { token, userId: sub, email: typeof email === 'string' ? email : '', role, expiresAt: exp * 1000 }
  } catch {
    return null
  }
}

export function isExpired(session: Session, nowMs: number = Date.now()): boolean {
  return session.expiresAt <= nowMs
}

/** Subconjunto de `Storage` usado aqui, para permitir testes sem navegador. */
export interface StorageLike {
  getItem(key: string): string | null
  setItem(key: string, value: string): void
  removeItem(key: string): void
}

export const SESSION_KEY = 'ferragista.token'

/** O token fica no `sessionStorage`: some ao fechar a aba e não é compartilhado entre abas. */
export function saveToken(storage: StorageLike, token: string): void {
  storage.setItem(SESSION_KEY, token)
}

export function clearToken(storage: StorageLike): void {
  storage.removeItem(SESSION_KEY)
}

/** Recupera a sessão salva; descarta (e apaga) token malformado ou expirado. */
export function loadSession(storage: StorageLike, nowMs: number = Date.now()): Session | null {
  const token = storage.getItem(SESSION_KEY)
  if (!token) {
    return null
  }
  const session = readSession(token)
  if (!session || isExpired(session, nowMs)) {
    clearToken(storage)
    return null
  }
  return session
}
