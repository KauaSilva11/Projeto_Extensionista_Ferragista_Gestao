import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { canAccess, roleLabel, type Feature } from './permissions.ts'
import { hrefs, parseRoute, routeFeature } from './router.ts'

const ALL: Feature[] = ['products', 'stock', 'sales', 'revenues', 'expenses', 'cashFlow', 'reports', 'users']

describe('canAccess', () => {
  it('proprietário acessa tudo', () => {
    for (const feature of ALL) {
      assert.equal(canAccess('PROPRIETARIO', feature), true, feature)
    }
  })

  it('funcionário opera produtos, estoque, vendas, receitas e despesas, mas não caixa, relatórios nem usuários', () => {
    for (const feature of ['products', 'stock', 'sales', 'revenues', 'expenses'] as Feature[]) {
      assert.equal(canAccess('FUNCIONARIO', feature), true, feature)
    }
    for (const feature of ['cashFlow', 'reports', 'users'] as Feature[]) {
      assert.equal(canAccess('FUNCIONARIO', feature), false, feature)
    }
  })

  it('sem perfil não acessa nada', () => {
    for (const feature of ALL) {
      assert.equal(canAccess(null, feature), false)
      assert.equal(canAccess(undefined, feature), false)
    }
  })

  it('roleLabel', () => {
    assert.equal(roleLabel('PROPRIETARIO'), 'Proprietário')
    assert.equal(roleLabel('FUNCIONARIO'), 'Funcionário')
  })
})

describe('parseRoute', () => {
  const saleId = '123e4567-e89b-12d3-a456-426614174000'

  it('reconhece as rotas', () => {
    assert.deepEqual(parseRoute(''), { name: 'home' })
    assert.deepEqual(parseRoute('#/'), { name: 'home' })
    assert.deepEqual(parseRoute('#/produtos'), { name: 'products' })
    assert.deepEqual(parseRoute('#/estoque/'), { name: 'stock' })
    assert.deepEqual(parseRoute('#/vendas'), { name: 'sales' })
    assert.deepEqual(parseRoute('#/vendas/nova'), { name: 'newSale' })
    assert.deepEqual(parseRoute(`#/vendas/${saleId}`), { name: 'saleDetail', saleId })
    assert.deepEqual(parseRoute('#/receitas'), { name: 'revenues' })
    assert.deepEqual(parseRoute('#/despesas'), { name: 'expenses' })
    assert.deepEqual(parseRoute('#/fluxo-de-caixa'), { name: 'cashFlow' })
    assert.deepEqual(parseRoute('#/relatorios'), { name: 'reports' })
    assert.deepEqual(parseRoute('#/usuarios'), { name: 'users' })
  })

  it('rota desconhecida ou id de venda inválido é notFound', () => {
    assert.deepEqual(parseRoute('#/nada'), { name: 'notFound' })
    assert.deepEqual(parseRoute('#/vendas/nao-e-uuid'), { name: 'notFound' })
  })

  it('hrefs e rotas são coerentes', () => {
    assert.deepEqual(parseRoute(hrefs.saleDetail(saleId)), { name: 'saleDetail', saleId })
    assert.deepEqual(parseRoute(hrefs.cashFlow), { name: 'cashFlow' })
  })

  it('routeFeature liga rotas protegidas às funcionalidades', () => {
    assert.equal(routeFeature({ name: 'cashFlow' }), 'cashFlow')
    assert.equal(routeFeature({ name: 'reports' }), 'reports')
    assert.equal(routeFeature({ name: 'users' }), 'users')
    assert.equal(routeFeature({ name: 'newSale' }), 'sales')
    assert.equal(routeFeature({ name: 'home' }), null)
  })
})
