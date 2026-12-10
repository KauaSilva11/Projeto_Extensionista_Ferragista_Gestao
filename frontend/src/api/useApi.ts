import { useContext } from 'react'
import { ApiContext } from './context.ts'
import type { Api } from './endpoints.ts'

export function useApi(): Api {
  const api = useContext(ApiContext)
  if (!api) {
    throw new Error('useApi fora do AppProviders')
  }
  return api
}
