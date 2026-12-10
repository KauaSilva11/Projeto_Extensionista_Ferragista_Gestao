import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { validatePeriod } from './period.ts'

describe('validatePeriod', () => {
  it('aceita período válido, inclusive de um dia', () => {
    assert.equal(validatePeriod('2026-12-01', '2026-12-31'), null)
    assert.equal(validatePeriod('2026-12-01', '2026-12-01'), null)
  })

  it('rejeita datas vazias, inexistentes e período invertido', () => {
    assert.ok(validatePeriod('', '2026-12-31'))
    assert.ok(validatePeriod('2026-12-01', ''))
    assert.ok(validatePeriod('2026-02-30', '2026-12-31'))
    assert.ok(validatePeriod('2026-12-31', '2026-12-01'))
  })
})
