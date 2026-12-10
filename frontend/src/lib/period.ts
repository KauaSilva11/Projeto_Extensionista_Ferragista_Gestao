import { isIsoDate } from './dates.ts'

/** Período inclusivo do fluxo de caixa e dos relatórios: datas reais e `startDate` não posterior a `endDate`. */
export function validatePeriod(startDate: string, endDate: string): string | null {
  if (!isIsoDate(startDate) || !isIsoDate(endDate)) {
    return 'Informe a data inicial e a data final.'
  }
  if (startDate > endDate) {
    return 'A data inicial não pode ser posterior à data final.'
  }
  return null
}
