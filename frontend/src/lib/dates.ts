/** Datas de calendário no formato `AAAA-MM-DD`, como no contrato da seção 18. */

const ISO_DATE = /^(\d{4})-(\d{2})-(\d{2})$/

/** Verdadeiro se o texto é `AAAA-MM-DD` e a data existe no calendário (por exemplo, 2026-02-30 é inválida). */
export function isIsoDate(text: string): boolean {
  const match = ISO_DATE.exec(text)
  if (!match) {
    return false
  }
  const [year, month, day] = [Number(match[1]), Number(match[2]), Number(match[3])]
  const date = new Date(Date.UTC(year, month - 1, day))
  return date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day
}

function pad(value: number): string {
  return String(value).padStart(2, '0')
}

/** Data de hoje no fuso do navegador, em `AAAA-MM-DD`. */
export function todayIso(now: Date = new Date()): string {
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

/** Primeiro dia do mês corrente, em `AAAA-MM-DD`. */
export function firstDayOfMonthIso(now: Date = new Date()): string {
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-01`
}

/** `2026-12-07` vira `07/12/2026`, sem passar por `Date` (evita deslocamento de fuso). */
export function formatIsoDate(iso: string | null | undefined): string {
  if (!iso || !isIsoDate(iso)) {
    return '—'
  }
  const [year, month, day] = iso.split('-')
  return `${day}/${month}/${year}`
}

/** Instante ISO 8601 (UTC) exibido no horário local do navegador. */
export function formatInstant(iso: string | null | undefined): string {
  if (!iso) {
    return '—'
  }
  const date = new Date(iso)
  return Number.isNaN(date.getTime()) ? '—' : date.toLocaleString('pt-BR')
}

/** Rótulo do período do relatório: `2026-12` vira `12/2026`; `2026-12-07` vira `07/12/2026`. */
export function formatPeriod(period: string): string {
  if (/^\d{4}-\d{2}$/.test(period)) {
    return `${period.slice(5)}/${period.slice(0, 4)}`
  }
  return formatIsoDate(period)
}
