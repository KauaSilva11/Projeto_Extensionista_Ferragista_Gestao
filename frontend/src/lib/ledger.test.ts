import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { emptyLedgerValues, ledgerValuesFrom, validateLedger } from './ledger.ts'

describe('validateLedger', () => {
  it('aceita e normaliza descrição, valor e data', () => {
    assert.deepEqual(validateLedger({ descricao: '  Conta de luz ', valor: '320,50', data: '2026-12-05' }), {
      input: { descricao: 'Conta de luz', valor: 320.5, data: '2026-12-05' },
    })
  })

  it('aceita data passada e futura e descrição de exatamente 255 caracteres', () => {
    assert.ok('input' in validateLedger({ descricao: 'x'.repeat(255), valor: '1', data: '2001-01-01' }))
    assert.ok('input' in validateLedger({ descricao: 'ok', valor: '1', data: '2099-12-31' }))
  })

  it('devolve erros por campo', () => {
    const result = validateLedger({ descricao: '   ', valor: '0', data: '2026-02-30' })
    assert.ok('errors' in result)
    assert.deepEqual(Object.keys(result.errors).sort(), ['data', 'descricao', 'valor'])
  })

  it('rejeita descrição acima de 255 caracteres e valor com 3 casas', () => {
    const long = validateLedger({ descricao: 'x'.repeat(256), valor: '1,001', data: '2026-12-05' })
    assert.ok('errors' in long)
    assert.ok(long.errors.descricao)
    assert.ok(long.errors.valor)
  })
})

describe('valores iniciais', () => {
  it('formulário vazio começa com a data de hoje', () => {
    assert.deepEqual(emptyLedgerValues(new Date(2026, 11, 7)), { descricao: '', valor: '', data: '2026-12-07' })
  })

  it('edição mostra o valor com vírgula e 2 casas e trata descrição nula', () => {
    assert.deepEqual(ledgerValuesFrom({ descricao: 'Chaves', valor: 45.5, data: '2026-12-07' }), {
      descricao: 'Chaves',
      valor: '45,50',
      data: '2026-12-07',
    })
    assert.equal(ledgerValuesFrom({ descricao: null, valor: 1, data: '2026-12-07' }).descricao, '')
  })
})
