import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { ApiError, NetworkError } from '../api/http.ts'
import { IdempotencyKeyHolder } from './idempotency.ts'

function sequence() {
  let n = 0
  return () => `key-${++n}`
}

describe('IdempotencyKeyHolder', () => {
  it('mantém a chave quando o resultado é desconhecido (rede ou 5xx), para repetir sem duplicar', () => {
    const holder = new IdempotencyKeyHolder(sequence())
    const first = holder.key

    holder.onFailure(new NetworkError())
    assert.equal(holder.key, first)
    holder.onFailure(new ApiError(503, { code: 'HTTP_ERROR' }, 'x'))
    assert.equal(holder.key, first)
    holder.onFailure(new ApiError(500, { code: 'INTERNAL_ERROR' }, 'x'))
    assert.equal(holder.key, first)
  })

  it('troca a chave depois de sucesso e de resposta 4xx (nada foi criado com ela ou ela é de outros dados)', () => {
    const holder = new IdempotencyKeyHolder(sequence())
    const first = holder.key

    holder.onFailure(new ApiError(400, { code: 'VALIDATION_ERROR' }, 'x'))
    const second = holder.key
    assert.notEqual(second, first)

    holder.onFailure(new ApiError(409, { code: 'IDEMPOTENCY_KEY_CONFLICT' }, 'x'))
    const third = holder.key
    assert.notEqual(third, second)

    holder.onSuccess()
    assert.notEqual(holder.key, third)
  })

  it('usa UUIDs por padrão', () => {
    assert.match(new IdempotencyKeyHolder().key, /^[0-9a-f-]{36}$/)
  })
})
