import { useContext } from 'react'
import { AuthContext, type AuthState } from './context.ts'

export function useAuth(): AuthState {
  const auth = useContext(AuthContext)
  if (!auth) {
    throw new Error('useAuth fora do AppProviders')
  }
  return auth
}
