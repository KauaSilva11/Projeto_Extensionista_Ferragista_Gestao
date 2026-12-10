import { useState } from 'react'
import { useApi } from '../api/useApi.ts'
import type { Report, ReportGroupBy } from '../api/types.ts'
import { PeriodForm } from '../components/PeriodForm.tsx'
import { ErrorNotice, Field, PageHeader } from '../components/ui.tsx'
import { formatIsoDate, formatPeriod } from '../lib/dates.ts'
import { formatMoney } from '../lib/money.ts'

/** Relatório financeiro por dia ou mês (RF09, somente proprietário), com totais iguais ao fluxo de caixa. */
export function ReportsPage() {
  const api = useApi()
  const [groupBy, setGroupBy] = useState<ReportGroupBy>('MONTH')
  const [result, setResult] = useState<Report | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [pending, setPending] = useState(false)

  async function query(startDate: string, endDate: string) {
    setPending(true)
    setError(null)
    try {
      setResult(await api.financial.report(startDate, endDate, groupBy))
    } catch (failure) {
      setResult(null)
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  return (
    <>
      <PageHeader title="Relatórios financeiros" />
      <p className="muted">
        Considera apenas movimentações registradas: receitas pela data da receita e despesas pagas pela data do
        pagamento. Aparecem só os períodos com movimentação.
      </p>
      <PeriodForm onSubmit={query} pending={pending}>
        <Field label="Agrupar por">
          <select value={groupBy} onChange={(event) => setGroupBy(event.target.value as ReportGroupBy)}>
            <option value="MONTH">Mês</option>
            <option value="DAY">Dia</option>
          </select>
        </Field>
      </PeriodForm>
      <ErrorNotice error={error} />
      {result ? (
        <>
          <h2>
            {formatIsoDate(result.startDate)} a {formatIsoDate(result.endDate)}
          </h2>
          <table>
            <thead>
              <tr>
                <th>{result.groupBy === 'DAY' ? 'Dia' : 'Mês'}</th>
                <th className="num">Entradas</th>
                <th className="num">Despesas pagas</th>
                <th className="num">Saldo</th>
              </tr>
            </thead>
            <tbody>
              {result.periodos.length === 0 ? (
                <tr>
                  <td colSpan={4} className="muted">
                    Nenhuma movimentação no período.
                  </td>
                </tr>
              ) : null}
              {result.periodos.map((period) => (
                <tr key={period.periodo}>
                  <td>{formatPeriod(period.periodo)}</td>
                  <td className="num">{formatMoney(period.entradas)}</td>
                  <td className="num">{formatMoney(period.despesasPagas)}</td>
                  <td className="num">{formatMoney(period.saldo)}</td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr>
                <th>Total</th>
                <th className="num">{formatMoney(result.totais.entradas)}</th>
                <th className="num">{formatMoney(result.totais.despesasPagas)}</th>
                <th className="num">{formatMoney(result.totais.saldo)}</th>
              </tr>
            </tfoot>
          </table>
        </>
      ) : null}
    </>
  )
}
