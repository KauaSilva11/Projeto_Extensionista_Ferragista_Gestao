import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { firstDayOfMonthIso, formatInstant, formatIsoDate, formatPeriod, isIsoDate, todayIso } from './dates.ts'
import { newIdempotencyKey, parseQuantity } from './numbers.ts'

describe('isIsoDate', () => {
  it('aceita datas existentes no calendário', () => {
    for (const text of ['2026-12-07', '2024-02-29', '2000-01-01', '2099-12-31']) {
      assert.equal(isIsoDate(text), true, text)
    }
  })

  it('rejeita formato errado e datas inexistentes', () => {
    for (const text of ['', '2026-02-30', '2025-02-29', '2026-13-01', '2026-00-10', '26-12-07', '07/12/2026', '2026-12-7', '2026-12-07T10:00:00']) {
      assert.equal(isIsoDate(text), false, text)
    }
  })
})

describe('datas de exibição', () => {
  it('todayIso e firstDayOfMonthIso usam a data local', () => {
    const now = new Date(2026, 11, 7, 23, 30)
    assert.equal(todayIso(now), '2026-12-07')
    assert.equal(firstDayOfMonthIso(now), '2026-12-01')
    assert.equal(todayIso(new Date(2026, 0, 5)), '2026-01-05')
  })

  it('formatIsoDate não desloca o dia por fuso', () => {
    assert.equal(formatIsoDate('2026-12-07'), '07/12/2026')
    assert.equal(formatIsoDate(null), '—')
    assert.equal(formatIsoDate('lixo'), '—')
  })

  it('formatPeriod mostra mês ou dia', () => {
    assert.equal(formatPeriod('2026-12'), '12/2026')
    assert.equal(formatPeriod('2026-12-07'), '07/12/2026')
  })

  it('formatInstant trata vazio e inválido', () => {
    assert.equal(formatInstant(null), '—')
    assert.equal(formatInstant('não é data'), '—')
    assert.notEqual(formatInstant('2026-12-08T01:30:00Z'), '—')
  })
})

describe('parseQuantity', () => {
  it('aceita inteiros dentro do mínimo', () => {
    assert.deepEqual(parseQuantity('3', 1), { ok: true, value: 3 })
    assert.deepEqual(parseQuantity(' 0 ', 0), { ok: true, value: 0 })
  })

  it('rejeita vazio, fracionário, negativo, abaixo do mínimo e grande demais', () => {
    for (const [text, min] of [['', 1], ['1,5', 1], ['1.5', 1], ['-1', 0], ['0', 1], ['abc', 1], ['99999999999', 1]] as const) {
      assert.equal(parseQuantity(text, min).ok, false, `"${text}" min ${min}`)
    }
  })
})

describe('newIdempotencyKey', () => {
  it('gera UUIDs distintos', () => {
    const a = newIdempotencyKey()
    const b = newIdempotencyKey()
    assert.match(a, /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/)
    assert.notEqual(a, b)
  })
})
