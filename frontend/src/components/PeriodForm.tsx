import { useState, type FormEvent, type ReactNode } from 'react'
import { Alert, Field } from './ui.tsx'
import { firstDayOfMonthIso, todayIso } from '../lib/dates.ts'
import { validatePeriod } from '../lib/period.ts'

/** Seleção de período (inclusivo) para fluxo de caixa e relatórios. */
export function PeriodForm({
  onSubmit,
  pending,
  children,
}: {
  onSubmit: (startDate: string, endDate: string) => void
  pending: boolean
  children?: ReactNode
}) {
  const [startDate, setStartDate] = useState(firstDayOfMonthIso())
  const [endDate, setEndDate] = useState(todayIso())
  const [problem, setProblem] = useState<string | null>(null)

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    const error = validatePeriod(startDate, endDate)
    setProblem(error)
    if (!error) {
      onSubmit(startDate, endDate)
    }
  }

  return (
    <form className="form-row" onSubmit={handleSubmit} noValidate>
      <Field label="Data inicial">
        <input type="date" value={startDate} onChange={(event) => setStartDate(event.target.value)} />
      </Field>
      <Field label="Data final">
        <input type="date" value={endDate} onChange={(event) => setEndDate(event.target.value)} />
      </Field>
      {children}
      <div className="form-actions">
        <button type="submit" disabled={pending}>
          {pending ? 'Consultando…' : 'Consultar'}
        </button>
      </div>
      <div className="form-feedback">{problem ? <Alert kind="warning">{problem}</Alert> : null}</div>
    </form>
  )
}
