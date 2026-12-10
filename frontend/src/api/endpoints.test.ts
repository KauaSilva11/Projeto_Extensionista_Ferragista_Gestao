import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { createApi } from './endpoints.ts'
import type { HttpClient, RequestOptions } from './http.ts'

interface Recorded {
  method: string
  path: string
  options: RequestOptions
}

function recorder() {
  const calls: Recorded[] = []
  const http: HttpClient = {
    request: (async (method: string, path: string, options: RequestOptions = {}) => {
      calls.push({ method, path, options })
      return null
    }) as HttpClient['request'],
  }
  return { calls, api: createApi(http) }
}

describe('contratos das APIs (caminhos do Gateway)', () => {
  it('Auth: login e cadastro; rotas públicas não enviam token', async () => {
    const { calls, api } = recorder()
    await api.auth.login('a@b.c', 'senha-segura')
    await api.auth.register({ name: 'Ana', email: 'a@b.c', password: 'senha-segura' }, { authenticated: false })
    await api.auth.register({ name: 'Bia', email: 'b@b.c', password: 'senha-segura' }, { authenticated: true })

    assert.deepEqual(calls[0], {
      method: 'POST',
      path: '/api/v1/auth/login',
      options: { body: { email: 'a@b.c', password: 'senha-segura' }, auth: false },
    })
    assert.equal(calls[1].path, '/api/v1/auth/register')
    assert.equal(calls[1].options.auth, false)
    assert.equal(calls[2].options.auth, true)
  })

  it('Product/Stock', async () => {
    const { calls, api } = recorder()
    await api.products.list()
    await api.products.create({ name: 'Martelo', price: 29.9, quantity: 5 })
    await api.products.update('p-1', { name: 'Martelo 500g', price: 31 })
    await api.products.remove('p-1')
    await api.stock.list()
    await api.stock.update('p-1', 12)

    assert.deepEqual(
      calls.map((c) => `${c.method} ${c.path}`),
      [
        'GET /api/v1/products',
        'POST /api/v1/products',
        'PUT /api/v1/products/p-1',
        'DELETE /api/v1/products/p-1',
        'GET /api/v1/stock',
        'PUT /api/v1/stock/p-1',
      ],
    )
    assert.deepEqual(calls[1].options.body, { name: 'Martelo', price: 29.9, quantity: 5 })
    assert.deepEqual(calls[2].options.body, { name: 'Martelo 500g', price: 31 })
    assert.deepEqual(calls[5].options.body, { quantity: 12 })
  })

  it('Sales: o corpo leva só produtoId e quantidade (o cliente não informa preço)', async () => {
    const { calls, api } = recorder()
    await api.sales.create([{ produtoId: 'p-1', quantidade: 2 }])
    await api.sales.list(1, 50)
    await api.sales.get('s-1')

    assert.deepEqual(calls[0], {
      method: 'POST',
      path: '/api/v1/sales',
      options: { body: { itens: [{ produtoId: 'p-1', quantidade: 2 }] } },
    })
    assert.deepEqual(calls[1].options.query, { page: 1, size: 50 })
    assert.equal(calls[2].path, '/api/v1/sales/s-1')
  })

  it('Financial: receitas e despesas, com Idempotency-Key só nas criações', async () => {
    const { calls, api } = recorder()
    const entry = { descricao: 'Chaves', valor: 45, data: '2026-12-07' }
    await api.financial.revenues.create(entry, 'k-rev')
    await api.financial.revenues.list(0, 20)
    await api.financial.revenues.update('r-1', entry)
    await api.financial.revenues.remove('r-1')
    await api.financial.expenses.create(entry, 'k-exp')
    await api.financial.expenses.list(0, 20)
    await api.financial.expenses.update('e-1', entry)
    await api.financial.expenses.remove('e-1')
    await api.financial.expenses.pay('e-1', '2026-12-08')

    assert.deepEqual(
      calls.map((c) => `${c.method} ${c.path}`),
      [
        'POST /api/v1/financial/revenues',
        'GET /api/v1/financial/revenues',
        'PUT /api/v1/financial/revenues/r-1',
        'DELETE /api/v1/financial/revenues/r-1',
        'POST /api/v1/financial/expenses',
        'GET /api/v1/financial/expenses',
        'PUT /api/v1/financial/expenses/e-1',
        'DELETE /api/v1/financial/expenses/e-1',
        'POST /api/v1/financial/expenses/e-1/payment',
      ],
    )
    assert.equal(calls[0].options.idempotencyKey, 'k-rev')
    assert.equal(calls[4].options.idempotencyKey, 'k-exp')
    for (const index of [1, 2, 3, 5, 6, 7, 8]) {
      assert.equal(calls[index].options.idempotencyKey, undefined, `chamada ${index}`)
    }
    assert.deepEqual(calls[8].options.body, { dataPagamento: '2026-12-08' })
  })

  it('Financial: fluxo de caixa e relatórios', async () => {
    const { calls, api } = recorder()
    await api.financial.cashFlow('2026-12-01', '2026-12-31')
    await api.financial.report('2026-12-01', '2026-12-31', 'MONTH')

    assert.equal(calls[0].path, '/api/v1/financial/cash-flow')
    assert.deepEqual(calls[0].options.query, { startDate: '2026-12-01', endDate: '2026-12-31' })
    assert.equal(calls[1].path, '/api/v1/financial/reports')
    assert.deepEqual(calls[1].options.query, { startDate: '2026-12-01', endDate: '2026-12-31', groupBy: 'MONTH' })
  })

  it('nenhuma rota chamada é interna (/internal) ou aponta para a porta de um serviço', async () => {
    const { calls, api } = recorder()
    await api.products.list()
    await api.sales.create([{ produtoId: 'p', quantidade: 1 }])
    await api.financial.cashFlow('2026-12-01', '2026-12-31')
    await api.auth.login('a@b.c', 'x')

    for (const call of calls) {
      assert.ok(call.path.startsWith('/api/v1/'), call.path)
      assert.ok(!call.path.includes('/internal'), call.path)
    }
  })
})
