import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { buildSaleItems, saleStatusLabel, saleStatusTone } from './sale.ts'

const row = (key: string, produtoId: string, quantidade: string) => ({ key, produtoId, quantidade })

describe('buildSaleItems', () => {
  it('monta itens só com produtoId e quantidade inteira (sem preço)', () => {
    const result = buildSaleItems([row('a', 'p-1', '2'), row('b', 'p-2', ' 10 ')])
    assert.deepEqual(result, {
      items: [
        { produtoId: 'p-1', quantidade: 2 },
        { produtoId: 'p-2', quantidade: 10 },
      ],
    })
  })

  it('exige ao menos um item e um produto escolhido', () => {
    assert.ok('error' in buildSaleItems([]))
    assert.ok('error' in buildSaleItems([row('a', '', '1')]))
  })

  it('rejeita quantidade zero, negativa, fracionária ou vazia', () => {
    for (const quantidade of ['0', '-1', '1,5', '1.5', '', 'abc']) {
      assert.ok('error' in buildSaleItems([row('a', 'p-1', quantidade)]), `"${quantidade}"`)
    }
  })

  it('rejeita produto repetido, como o Sales', () => {
    const result = buildSaleItems([row('a', 'p-1', '1'), row('b', 'p-1', '2')])
    assert.ok('error' in result)
    assert.match(result.error, /Item 2/)
  })
})

describe('estado da venda', () => {
  it('rótulos e cores dos cinco estados documentados', () => {
    assert.equal(saleStatusLabel('CONCLUIDA'), 'Concluída')
    assert.equal(saleStatusLabel('PENDENTE_RECONCILIACAO'), 'Pendente de reconciliação')
    assert.equal(saleStatusLabel('OUTRO'), 'OUTRO')
    assert.equal(saleStatusTone('CONCLUIDA'), 'green')
    assert.equal(saleStatusTone('REJEITADA'), 'red')
    assert.equal(saleStatusTone('CANCELADA'), 'red')
    assert.equal(saleStatusTone('PENDENTE'), 'amber')
    assert.equal(saleStatusTone('PENDENTE_RECONCILIACAO'), 'amber')
    assert.equal(saleStatusTone('OUTRO'), 'gray')
  })
})
