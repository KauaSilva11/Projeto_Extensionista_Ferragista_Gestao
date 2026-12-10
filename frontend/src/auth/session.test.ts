import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { SESSION_KEY, clearToken, isExpired, loadSession, readSession, saveToken, type StorageLike } from './session.ts'

function b64url(value: unknown): string {
  return Buffer.from(JSON.stringify(value)).toString('base64url')
}

function makeToken(claims: Record<string, unknown>): string {
  return `${b64url({ alg: 'HS256', typ: 'JWT' })}.${b64url(claims)}.assinatura`
}

function memoryStorage(): StorageLike & { data: Map<string, string> } {
  const data = new Map<string, string>()
  return {
    data,
    getItem: (key) => data.get(key) ?? null,
    setItem: (key, value) => void data.set(key, value),
    removeItem: (key) => void data.delete(key),
  }
}

const NOW = Date.UTC(2026, 11, 8, 12, 0, 0)
const FUTURE = Math.floor(NOW / 1000) + 600
const PAST = Math.floor(NOW / 1000) - 5

describe('readSession', () => {
  it('lê sub, email, role e exp (inclusive com acentos no payload)', () => {
    const token = makeToken({ sub: 'u-1', email: 'josé@ferragista.com', role: 'FUNCIONARIO', exp: FUTURE })
    assert.deepEqual(readSession(token), {
      token,
      userId: 'u-1',
      email: 'josé@ferragista.com',
      role: 'FUNCIONARIO',
      expiresAt: FUTURE * 1000,
    })
  })

  it('rejeita token malformado, sem exp, sem sub ou com perfil desconhecido', () => {
    assert.equal(readSession('abc'), null)
    assert.equal(readSession('a.b.c'), null)
    assert.equal(readSession(makeToken({ sub: 'u', role: 'PROPRIETARIO' })), null)
    assert.equal(readSession(makeToken({ role: 'PROPRIETARIO', exp: FUTURE })), null)
    assert.equal(readSession(makeToken({ sub: 'u', role: 'ADMIN', exp: FUTURE })), null)
  })
})

describe('sessão no storage', () => {
  it('salva e recupera um token válido', () => {
    const storage = memoryStorage()
    const token = makeToken({ sub: 'u-1', email: 'a@b.c', role: 'PROPRIETARIO', exp: FUTURE })
    saveToken(storage, token)

    const session = loadSession(storage, NOW)
    assert.equal(session?.role, 'PROPRIETARIO')
    assert.equal(session?.token, token)
  })

  it('descarta e apaga token expirado ou malformado', () => {
    const expired = memoryStorage()
    saveToken(expired, makeToken({ sub: 'u', role: 'PROPRIETARIO', exp: PAST }))
    assert.equal(loadSession(expired, NOW), null)
    assert.equal(expired.data.has(SESSION_KEY), false)

    const garbage = memoryStorage()
    saveToken(garbage, 'lixo')
    assert.equal(loadSession(garbage, NOW), null)
    assert.equal(garbage.data.has(SESSION_KEY), false)
  })

  it('sem token salvo, não há sessão; clearToken remove', () => {
    const storage = memoryStorage()
    assert.equal(loadSession(storage, NOW), null)
    saveToken(storage, makeToken({ sub: 'u', role: 'FUNCIONARIO', exp: FUTURE }))
    clearToken(storage)
    assert.equal(loadSession(storage, NOW), null)
  })

  it('isExpired compara com o instante informado', () => {
    const session = readSession(makeToken({ sub: 'u', role: 'FUNCIONARIO', exp: FUTURE }))!
    assert.equal(isExpired(session, NOW), false)
    assert.equal(isExpired(session, FUTURE * 1000), true)
  })
})
