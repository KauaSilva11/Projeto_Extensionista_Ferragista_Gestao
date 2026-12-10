import { createContext } from 'react'
import type { Api } from './endpoints.ts'

export const ApiContext = createContext<Api | null>(null)
