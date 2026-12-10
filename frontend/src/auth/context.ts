import { createContext } from 'react'
import type { RegisterRequest } from '../api/types.ts'
import type { Session } from './session.ts'

export interface AuthState {
  session: Session | null
  /** Mensagem a mostrar na tela de entrada (por exemplo, sessão expirada). */
  notice: string | null
  login(email: string, password: string): Promise<void>
  /** Primeiro cadastro (cria o proprietário, sem token) seguido de login. */
  registerFirstOwner(request: RegisterRequest): Promise<void>
  logout(): void
}

export const AuthContext = createContext<AuthState | null>(null)
