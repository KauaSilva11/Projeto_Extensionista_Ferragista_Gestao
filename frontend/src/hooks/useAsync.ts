import { useCallback, useEffect, useMemo, useState } from 'react'

export interface AsyncState<T> {
  data: T | null
  error: unknown
  loading: boolean
  reload: () => void
}

interface Settled<T> {
  /** Identifica a execução (combinação de dependências e recarga) a que este resultado pertence. */
  run: object
  data: T | null
  error: unknown
}

/**
 * Carrega dados ao montar e sempre que `deps` mudar; `reload` repete a chamada. Resultados de execuções antigas são
 * ignorados. `loading` é verdadeiro enquanto o resultado guardado não for o da execução atual.
 */
export function useAsync<T>(loader: () => Promise<T>, deps: readonly unknown[]): AsyncState<T> {
  const [tick, setTick] = useState(0)
  const [settled, setSettled] = useState<Settled<T> | null>(null)
  // eslint-disable-next-line -- as dependências são informadas pelo chamador
  const run = useMemo(() => ({}), [...deps, tick])

  useEffect(() => {
    const guard = { active: true }
    loader().then(
      (data) => {
        if (guard.active) {
          setSettled({ run, data, error: null })
        }
      },
      (error: unknown) => {
        if (guard.active) {
          setSettled({ run, data: null, error })
        }
      },
    )
    return () => {
      guard.active = false
    }
    // eslint-disable-next-line -- o carregamento só deve reiniciar quando a execução (deps/recarga) mudar
  }, [run])

  const reload = useCallback(() => setTick((value) => value + 1), [])
  const current = settled && settled.run === run ? settled : null
  const previous = settled
  return {
    // Durante uma recarga, mantém os dados anteriores na tela em vez de piscar.
    data: current ? current.data : (previous?.data ?? null),
    error: current ? current.error : null,
    loading: current === null,
    reload,
  }
}
