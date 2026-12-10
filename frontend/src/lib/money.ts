/** Valor monetário: entrada, validação e formatação (seções 17 e 18: positivo, até 2 casas, máximo 9.999.999.999,99). */

export const MAX_AMOUNT = 9999999999.99

export type ParseResult = { ok: true; value: number } | { ok: false; error: string }

const MONEY_FORMAT = /^\d+([.,]\d{1,2})?$/

/**
 * Converte o texto digitado (por exemplo `45,90` ou `45.9`) em número. Aceita vírgula ou ponto como separador
 * decimal, sem separador de milhar. O valor precisa ser maior que zero e não passar do máximo do contrato.
 */
export function parseMoney(input: string): ParseResult {
  const text = input.replace(/^R\$/, '').trim()
  if (text === '') {
    return { ok: false, error: 'Informe o valor.' }
  }
  if (!MONEY_FORMAT.test(text)) {
    return { ok: false, error: 'Use apenas números, com até 2 casas decimais (por exemplo, 45,90).' }
  }
  const value = Number(text.replace(',', '.'))
  if (!(value > 0)) {
    return { ok: false, error: 'O valor deve ser maior que zero.' }
  }
  if (value > MAX_AMOUNT) {
    return { ok: false, error: 'O valor máximo é R$ 9.999.999.999,99.' }
  }
  return { ok: true, value }
}

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

/** Formata em reais. `null` e `undefined` (valor não confirmado) aparecem como travessão, nunca como estimativa. */
export function formatMoney(value: number | null | undefined): string {
  return value === null || value === undefined ? '—' : currency.format(value)
}
