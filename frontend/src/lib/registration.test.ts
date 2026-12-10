import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { validateRegistration } from './registration.ts'

describe('validateRegistration', () => {
  it('aceita dados válidos e normaliza nome e e-mail', () => {
    assert.deepEqual(validateRegistration({ name: ' Ana ', email: ' ana@ferragista.com ', password: 'senha-segura', confirm: 'senha-segura' }), {
      request: { name: 'Ana', email: 'ana@ferragista.com', password: 'senha-segura' },
    })
  })

  it('exige nome, e-mail válido e senha de 8 a 72 caracteres', () => {
    const result = validateRegistration({ name: ' ', email: 'sem-arroba', password: 'curta' })
    assert.ok('errors' in result)
    assert.deepEqual(Object.keys(result.errors).sort(), ['email', 'name', 'password'])
    assert.ok('errors' in validateRegistration({ name: 'A', email: 'a@b.co', password: 'x'.repeat(73) }))
    assert.ok('request' in validateRegistration({ name: 'A', email: 'a@b.co', password: 'x'.repeat(72) }))
  })

  it('respeita o limite de 72 bytes em UTF-8', () => {
    const result = validateRegistration({ name: 'A', email: 'a@b.co', password: 'ç'.repeat(40) })
    assert.ok('errors' in result)
    assert.ok(result.errors.password)
  })

  it('confere a confirmação de senha quando informada', () => {
    const result = validateRegistration({ name: 'A', email: 'a@b.co', password: 'senha-segura', confirm: 'outra-senha' })
    assert.ok('errors' in result)
    assert.ok(result.errors.confirm)
  })
})
