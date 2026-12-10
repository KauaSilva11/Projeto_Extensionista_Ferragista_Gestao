import { useState } from 'react'
import { useApi } from '../api/useApi.ts'
import type { CashFlow } from '../api/types.ts'
import { PeriodForm } from '../components/PeriodForm.tsx'
import { ErrorNotice, PageHeader } from '../components/ui.tsx'
import { formatIsoDate } from '../lib/dates.ts'
import { formatMoney } from '../lib/money.ts'

/** Fluxo de caixa de um período (RF08, somente proprietário): entradas, despesas pagas e saldo (RN03 e RN04). */
export function CashFlowPage() {
  const api = useApi()
  const [result, setResult] = useState<CashFlow | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [pending, setPending] = useState(false)

  async function query(startDate: string, endDate: string) {
    setPending(true)
    setError(null)
    try {
      setResult(await api.financial.cashFlow(startDate, endDate))
    } catch (failure) {
      setResult(null)
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  return (
    <>
      <PageHeader title="Fluxo de caixa" />
      <p className="muted">
        Receitas contam pela data da receita; despesas contam somente quando pagas, pela data do pagamento. O período
        inclui a data inicial e a final.
      </p>
      <PeriodForm onSubmit={query} pending={pending} />
      <ErrorNotice error={error} />
      {result ? (
        <>
          <h2>
            {formatIsoDate(result.startDate)} a {formatIsoDate(result.endDate)}
          </h2>
          <div className="cards">
            <div className="card">
              <span>Entradas</span>
              <strong>{formatMoney(result.entradas)}</strong>
            </div>
            <div className="card">
              <span>Despesas pagas</span>
              <strong>{formatMoney(result.despesasPagas)}</strong>
            </div>
            <div className={`card ${result.saldo < 0 ? 'negative' : 'positive'}`}>
              <span>Saldo</span>
              <strong>{formatMoney(result.saldo)}</strong>
            </div>
          </div>
        </>
      ) : null}
    </>
  )
}
