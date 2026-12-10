import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { ApiError, NetworkError, buildQuery, createHttpClient } from './http.ts'

interface Call {
  url: string
  init: RequestInit
}

function fakeFetch(responder: (call: Call) => Response | Promise<Response>) {
  const calls: Call[] = []
  const impl = (async (input: RequestInfo | URL, init?: RequestInit) => {
    const call = { url: String(input), init: init ?? {} }
    calls.push(call)
    return responder(call)
  }) as typeof fetch
  return { calls, impl }
}

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

function headersOf(call: Call): Record<string, string> {
  return call.init.headers as Record<string, string>
}

describe('createHttpClient', () => {
  it('usa a base configurável, envia o token e interpreta o JSON de sucesso', async () => {
    const { calls, impl } = fakeFetch(() => json(200, { ok: true }))
    const http = createHttpClient({ baseUrl: 'http://gateway:8080', getToken: () => 'tok', fetchImpl: impl })

    const result = await http.request<{ ok: boolean }>('GET', '/api/v1/products')

    assert.deepEqual(result, { ok: true })
    assert.equal(calls[0].url, 'http://gateway:8080/api/v1/products')
    assert.equal(calls[0].init.method, 'GET')
    assert.equal(headersOf(calls[0]).Authorization, 'Bearer tok')
    assert.equal(calls[0].init.body, undefined)
  })

  it('base vazia mantém a mesma origem e monta a query sem valores vazios', async () => {
    const { calls, impl } = fakeFetch(() => json(200, {}))
    const http = createHttpClient({ baseUrl: '', getToken: () => null, fetchImpl: impl })

    await http.request('GET', '/api/v1/sales', { query: { page: 0, size: 20, extra: undefined, vazio: '' } })

    assert.equal(calls[0].url, '/api/v1/sales?page=0&size=20')
    assert.equal(headersOf(calls[0]).Authorization, undefined)
  })

  it('envia corpo JSON e Idempotency-Key', async () => {
    const { calls, impl } = fakeFetch(() => json(201, { id: 1 }))
    const http = createHttpClient({ baseUrl: '', getToken: () => 't', fetchImpl: impl })

    await http.request('POST', '/x', { body: { a: 1 }, idempotencyKey: 'k-1' })

    assert.equal(calls[0].init.body, '{"a":1}')
    assert.equal(headersOf(calls[0])['Content-Type'], 'application/json')
    assert.equal(headersOf(calls[0])['Idempotency-Key'], 'k-1')
  })

  it('204 sem corpo devolve null', async () => {
    const { impl } = fakeFetch(() => new Response(null, { status: 204 }))
    const http = createHttpClient({ baseUrl: '', getToken: () => 't', fetchImpl: impl })

    assert.equal(await http.request('DELETE', '/x/1'), null)
  })

  it('rota pública (auth: false) não envia token e 401 não derruba a sessão', async () => {
    let unauthorized = 0
    const { calls, impl } = fakeFetch(() => json(401, { status: 401, code: 'INVALID_CREDENTIALS', message: 'Credenciais inválidas.' }))
    const http = createHttpClient({ baseUrl: '', getToken: () => 'tok', onUnauthorized: () => void unauthorized++, fetchImpl: impl })

    await assert.rejects(http.request('POST', '/api/v1/auth/login', { body: {}, auth: false }), (error: unknown) => {
      assert.ok(error instanceof ApiError)
      assert.equal(error.status, 401)
      assert.equal(error.code, 'INVALID_CREDENTIALS')
      assert.equal(error.message, 'Credenciais inválidas.')
      return true
    })
    assert.equal(headersOf(calls[0]).Authorization, undefined)
    assert.equal(unauthorized, 0)
  })

  it('401 em rota autenticada chama onUnauthorized', async () => {
    let unauthorized = 0
    const { impl } = fakeFetch(() => json(401, { status: 401, code: 'UNAUTHORIZED', message: 'Autenticação necessária.' }))
    const http = createHttpClient({ baseUrl: '', getToken: () => 'tok', onUnauthorized: () => void unauthorized++, fetchImpl: impl })

    await assert.rejects(http.request('GET', '/api/v1/products'), ApiError)
    assert.equal(unauthorized, 1)
  })

  it('preserva saleId, estado e detalhes do formato de erro comum', async () => {
    const detalhes = [{ produtoId: 'p', quantidadeSolicitada: 2, quantidadeDisponivel: 1 }]
    const { impl } = fakeFetch(() =>
      json(409, { status: 409, code: 'INSUFFICIENT_STOCK', message: 'Sem estoque.', path: '/api/v1/sales', saleId: 's-1', detalhes }),
    )
    const http = createHttpClient({ baseUrl: '', getToken: () => 't', fetchImpl: impl })

    await assert.rejects(http.request('POST', '/api/v1/sales', { body: {} }), (error: unknown) => {
      assert.ok(error instanceof ApiError)
      assert.equal(error.status, 409)
      assert.equal(error.code, 'INSUFFICIENT_STOCK')
      assert.equal(error.saleId, 's-1')
      assert.deepEqual(error.detalhes, detalhes)
      return true
    })
  })

  it('erro sem corpo JSON usa mensagem padrão e código HTTP_ERROR', async () => {
    const { impl } = fakeFetch(() => new Response('<html>Bad Gateway</html>', { status: 502 }))
    const http = createHttpClient({ baseUrl: '', getToken: () => 't', fetchImpl: impl })

    await assert.rejects(http.request('GET', '/x'), (error: unknown) => {
      assert.ok(error instanceof ApiError)
      assert.equal(error.status, 502)
      assert.equal(error.code, 'HTTP_ERROR')
      return true
    })
  })

  it('falha de rede vira NetworkError', async () => {
    const http = createHttpClient({
      baseUrl: '',
      getToken: () => 't',
      fetchImpl: (() => Promise.reject(new TypeError('failed to fetch'))) as typeof fetch,
    })

    await assert.rejects(http.request('GET', '/x'), NetworkError)
  })
})

describe('buildQuery', () => {
  it('codifica valores e ignora nulos', () => {
    assert.equal(buildQuery(), '')
    assert.equal(buildQuery({ a: 'x y', b: 2, c: null }), '?a=x+y&b=2')
  })
})
