/** Cliente HTTP único do frontend: toda chamada usa a base de API configurável (API Gateway). */

export interface ErrorBody {
  timestamp?: string
  status?: number
  code?: string
  message?: string
  path?: string
  saleId?: string
  estado?: string
  detalhes?: unknown
}

/** Resposta de erro no formato comum dos serviços (`code`, `message`, e `saleId`/`estado`/`detalhes` quando se aplicam). */
export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly path?: string
  readonly saleId?: string
  readonly estado?: string
  readonly detalhes?: unknown

  constructor(status: number, body: ErrorBody | null, fallbackMessage: string) {
    super(body?.message || fallbackMessage)
    this.name = 'ApiError'
    this.status = status
    this.code = body?.code || 'HTTP_ERROR'
    this.path = body?.path
    this.saleId = body?.saleId
    this.estado = body?.estado
    this.detalhes = body?.detalhes
  }
}

/** A requisição não chegou a uma resposta (rede fora do ar, Gateway inacessível, bloqueio de CORS). */
export class NetworkError extends Error {
  constructor(cause?: unknown) {
    super('Não foi possível conectar ao servidor.', { cause })
    this.name = 'NetworkError'
  }
}

export type Query = Record<string, string | number | undefined | null>

export interface RequestOptions {
  query?: Query
  body?: unknown
  /** Valor do cabeçalho `Idempotency-Key` (receita manual e despesa). */
  idempotencyKey?: string
  /** `false` para rotas públicas (login e primeiro cadastro): não envia token e não trata 401 como sessão expirada. */
  auth?: boolean
  signal?: AbortSignal
}

export interface HttpClient {
  request<T>(method: string, path: string, options?: RequestOptions): Promise<T>
}

export interface HttpClientConfig {
  /** Base da API (vazia = mesma origem, via proxy do Gateway). Sem barra no final. */
  baseUrl: string
  getToken: () => string | null
  /** Chamada quando uma rota autenticada responde 401 (token ausente, inválido ou expirado). */
  onUnauthorized?: () => void
  fetchImpl?: typeof fetch
}

export function buildQuery(query?: Query): string {
  if (!query) {
    return ''
  }
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(query)) {
    if (value !== undefined && value !== null && value !== '') {
      params.set(key, String(value))
    }
  }
  const text = params.toString()
  return text ? `?${text}` : ''
}

async function readBody(response: Response): Promise<unknown> {
  const text = await response.text()
  if (!text) {
    return null
  }
  try {
    return JSON.parse(text)
  } catch {
    return null
  }
}

export function createHttpClient(config: HttpClientConfig): HttpClient {
  return {
    async request<T>(method: string, path: string, options: RequestOptions = {}): Promise<T> {
      const useAuth = options.auth !== false
      const token = useAuth ? config.getToken() : null
      const headers: Record<string, string> = { Accept: 'application/json' }
      if (token) {
        headers.Authorization = `Bearer ${token}`
      }
      if (options.idempotencyKey) {
        headers['Idempotency-Key'] = options.idempotencyKey
      }
      const init: RequestInit = { method, headers, signal: options.signal }
      if (options.body !== undefined) {
        headers['Content-Type'] = 'application/json'
        init.body = JSON.stringify(options.body)
      }

      const doFetch = config.fetchImpl ?? globalThis.fetch.bind(globalThis)
      let response: Response
      try {
        response = await doFetch(`${config.baseUrl}${path}${buildQuery(options.query)}`, init)
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') {
          throw error
        }
        throw new NetworkError(error)
      }

      const body = await readBody(response)
      if (response.ok) {
        return body as T
      }
      if (response.status === 401 && useAuth && token) {
        config.onUnauthorized?.()
      }
      const errorBody = body && typeof body === 'object' ? (body as ErrorBody) : null
      throw new ApiError(response.status, errorBody, `Erro ${response.status} ao chamar o servidor.`)
    },
  }
}
