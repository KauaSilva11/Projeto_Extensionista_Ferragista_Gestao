import type { LedgerEntryInput } from '../api/types.ts'
import { isIsoDate, todayIso } from './dates.ts'
import { parseMoney } from './money.ts'

export interface LedgerFormValues {
  descricao: string
  valor: string
  data: string
}

export function emptyLedgerValues(now: Date = new Date()): LedgerFormValues {
  return { descricao: '', valor: '', data: todayIso(now) }
}

/** Valores de um lançamento existente para edição (valor com vírgula decimal). */
export function ledgerValuesFrom(entry: { descricao: string | null; valor: number; data: string }): LedgerFormValues {
  return {
    descricao: entry.descricao ?? '',
    valor: entry.valor.toFixed(2).replace('.', ','),
    data: entry.data,
  }
}

/** Valida como o contrato da seção 18: descrição até 255 (sem espaços nas pontas), valor positivo com 2 casas, data real. */
export function validateLedger(
  values: LedgerFormValues,
): { input: LedgerEntryInput } | { errors: Record<string, string> } {
  const errors: Record<string, string> = {}
  const descricao = values.descricao.trim()
  if (!descricao) {
    errors.descricao = 'Informe a descrição.'
  } else if (descricao.length > 255) {
    errors.descricao = 'A descrição pode ter no máximo 255 caracteres.'
  }
  const money = parseMoney(values.valor)
  if (!money.ok) {
    errors.valor = money.error
  }
  if (!isIsoDate(values.data)) {
    errors.data = 'Informe uma data válida.'
  }
  if (!money.ok || Object.keys(errors).length > 0) {
    return { errors }
  }
  return { input: { descricao, valor: money.value, data: values.data } }
}
