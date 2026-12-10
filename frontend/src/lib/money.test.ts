import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { MAX_AMOUNT, formatMoney, parseMoney } from './money.ts'

describe('parseMoney', () => {
  it('aceita vírgula ou ponto como separador decimal', () => {
    assert.deepEqual(parseMoney('45,90'), { ok: true, value: 45.9 })
    assert.deepEqual(parseMoney('45.9'), { ok: true, value: 45.9 })
    assert.deepEqual(parseMoney(' 45 '), { ok: true, value: 45 })
    assert.deepEqual(parseMoney('R$ 0,01'), { ok: true, value: 0.01 })
  })

  it('aceita o valor máximo do contrato e rejeita acima dele', () => {
    assert.deepEqual(parseMoney('9999999999,99'), { ok: true, value: MAX_AMOUNT })
    assert.equal(parseMoney('10000000000,00').ok, false)
  })

  it('rejeita zero, negativo, vazio, mais de 2 casas e formatos ambíguos', () => {
    for (const text of ['', '   ', '0', '0,00', '-1', '1,001', '1.234,56', '1,2,3', 'abc', '1e3', '12 34']) {
      assert.equal(parseMoney(text).ok, false, `deveria rejeitar "${text}"`)
    }
  })
})

describe('formatMoney', () => {
  it('formata em reais (pt-BR)', () => {
    assert.equal(formatMoney(1234.5).replace(/\s/g, ' '), 'R$ 1.234,50')
    assert.equal(formatMoney(0).replace(/\s/g, ' '), 'R$ 0,00')
  })

  it('mostra travessão para valor não confirmado, sem estimar', () => {
    assert.equal(formatMoney(null), '—')
    assert.equal(formatMoney(undefined), '—')
  })
})
