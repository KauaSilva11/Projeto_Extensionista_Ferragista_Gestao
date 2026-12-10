import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { ApiContext } from './api/context.ts'
import { createApi } from './api/endpoints.ts'
import { createHttpClient } from './api/http.ts'
import { AuthContext, type AuthState } from './auth/context.ts'
import { clearToken, loadSession, readSession, saveToken, type Session } from './auth/session.ts'
import { tokenStore } from './auth/tokenStore.ts'
import { API_BASE_URL } from './config.ts'
import { ThemeContext, type Theme } from './theme/context.ts'

const MAX_TIMER_MS = 2_147_483_647

/** Cria o cliente HTTP (único ponto de saída para o API Gateway) e mantém a sessão do usuário. */
export function AppProviders({ children }: { children: ReactNode }) {
  const [theme, setTheme] = useState<Theme>(() => {
    const stored = window.localStorage.getItem('ferragista-theme')
    return stored === 'dark' ? 'dark' : 'light'
  })
  const [session, setSession] = useState<Session | null>(() => {
    const saved = loadSession(window.sessionStorage)
    tokenStore.set(saved?.token ?? null)
    return saved
  })
  const [notice, setNotice] = useState<string | null>(null)

  const endSession = useCallback(
    (message: string | null) => {
      clearToken(window.sessionStorage)
      tokenStore.set(null)
      setSession(null)
      setNotice(message)
      window.location.hash = '#/'
    },
    [],
  )

  const api = useMemo(
    () =>
      createApi(
        createHttpClient({
          baseUrl: API_BASE_URL,
          getToken: tokenStore.get,
          onUnauthorized: () => endSession('Sua sessão expirou ou é inválida. Entre novamente.'),
        }),
      ),
    [endSession],
  )

  useEffect(() => {
    if (!session) {
      return
    }
    const remaining = session.expiresAt - Date.now()
    const timer = window.setTimeout(
      () => endSession('Sua sessão expirou. Entre novamente.'),
      Math.max(0, Math.min(remaining, MAX_TIMER_MS)),
    )
    return () => window.clearTimeout(timer)
  }, [session, endSession])

  const login = useCallback(
    async (email: string, password: string) => {
      const { accessToken } = await api.auth.login(email.trim(), password)
      const next = readSession(accessToken)
      if (!next) {
        throw new Error('Token de acesso inválido recebido do servidor.')
      }
      saveToken(window.sessionStorage, accessToken)
      tokenStore.set(accessToken)
      setNotice(null)
      setSession(next)
    },
    [api],
  )

  const value = useMemo<AuthState>(
    () => ({
      session,
      notice,
      login,
      registerFirstOwner: async (request) => {
        await api.auth.register(request, { authenticated: false })
        await login(request.email, request.password)
      },
      logout: () => endSession(null),
    }),
    [session, notice, login, api, endSession],
  )

  useEffect(() => {
    window.localStorage.setItem('ferragista-theme', theme)
  }, [theme])

  return (
    <ThemeContext.Provider value={{ theme, setTheme }}>
      <ApiContext.Provider value={api}>
        <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
      </ApiContext.Provider>
    </ThemeContext.Provider>
  )
}
