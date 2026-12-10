import type { ParseResult } from './money.ts'

/** Quantidade inteira em texto. `min` é 1 para itens de venda e 0 para a quantidade em estoque. */
export function parseQuantity(input: string, min: number): ParseResult {
  const text = input.trim()
  if (text === '') {
    return { ok: false, error: 'Informe a quantidade.' }
  }
  if (!/^\d+$/.test(text)) {
    return { ok: false, error: 'Use apenas números inteiros.' }
  }
  const value = Number(text)
  if (!Number.isSafeInteger(value) || value > 2147483647) {
    return { ok: false, error: 'Quantidade muito grande.' }
  }
  if (value < min) {
    return { ok: false, error: min === 0 ? 'A quantidade não pode ser negativa.' : `A quantidade mínima é ${min}.` }
  }
  return { ok: true, value }
}

/** Identificador de operação para o cabeçalho `Idempotency-Key` (UUID). */
export function newIdempotencyKey(): string {
  return globalThis.crypto.randomUUID()
}
