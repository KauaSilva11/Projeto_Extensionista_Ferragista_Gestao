import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { ApiError, NetworkError } from '../api/http.ts'
import { errorMessage, saleOutcomeOf, shortagesOf } from './errors.ts'

describe('errorMessage', () => {
  it('rede: orienta a verificar o Gateway', () => {
    assert.match(errorMessage(new NetworkError()), /API Gateway/)
  })

  it('usa a mensagem do serviço quando existe', () => {
    assert.equal(
      errorMessage(new ApiError(409, { code: 'INSUFFICIENT_STOCK', message: 'Não há estoque suficiente.' }, 'x')),
      'Não há estoque suficiente.',
    )
    assert.equal(errorMessage(new ApiError(401, { code: 'INVALID_CREDENTIALS', message: 'Credenciais inválidas.' }, 'x')), 'Credenciais inválidas.')
  })

  it('401 sessão, 403 permissão e erro desconhecido', () => {
    assert.match(errorMessage(new ApiError(401, { code: 'UNAUTHORIZED', message: 'Autenticação necessária.' }, 'x')), /sessão/)
    assert.match(errorMessage(new ApiError(403, { code: 'FORBIDDEN', message: 'Acesso restrito ao proprietário.' }, 'x')), /permissão/)
    assert.equal(errorMessage(new Error('boom')), 'Ocorreu um erro inesperado.')
  })
})

describe('shortagesOf e saleOutcomeOf', () => {
  it('extrai os itens sem estoque e ignora formatos inesperados', () => {
    const shortages = [{ produtoId: 'p', quantidadeSolicitada: 3, quantidadeDisponivel: 1 }]
    assert.deepEqual(shortagesOf(new ApiError(409, { code: 'INSUFFICIENT_STOCK', detalhes: shortages }, 'x')), shortages)
    assert.deepEqual(shortagesOf(new ApiError(409, { code: 'INSUFFICIENT_STOCK', detalhes: [{ foo: 1 }] }, 'x')), [])
    assert.deepEqual(shortagesOf(new ApiError(500, null, 'x')), [])
    assert.deepEqual(shortagesOf(new Error('x')), [])
  })

  it('saleOutcomeOf só existe com saleId e estado (503 de reconciliação ou venda cancelada)', () => {
    assert.deepEqual(
      saleOutcomeOf(new ApiError(503, { code: 'STOCK_RESULT_UNCONFIRMED', saleId: 's-1', estado: 'PENDENTE_RECONCILIACAO' }, 'x')),
      { saleId: 's-1', estado: 'PENDENTE_RECONCILIACAO' },
    )
    assert.equal(saleOutcomeOf(new ApiError(409, { code: 'INSUFFICIENT_STOCK', saleId: 's-2' }, 'x')), null)
    assert.equal(saleOutcomeOf(new NetworkError()), null)
  })
})
