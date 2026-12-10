import { useRef, useState } from 'react'
import { useApi } from '../api/useApi.ts'
import type { Expense, LedgerEntryInput } from '../api/types.ts'
import { LedgerForm } from '../components/LedgerForm.tsx'
import { Badge, ErrorNotice, Field, Loading, PageHeader, Pagination } from '../components/ui.tsx'
import { useAsync } from '../hooks/useAsync.ts'
import { formatIsoDate, isIsoDate, todayIso } from '../lib/dates.ts'
import { IdempotencyKeyHolder } from '../lib/idempotency.ts'
import { emptyLedgerValues, ledgerValuesFrom } from '../lib/ledger.ts'
import { formatMoney } from '../lib/money.ts'

const PAGE_SIZE = 20

function PaymentForm({ expense, onPaid, onCancel }: { expense: Expense; onPaid: () => void; onCancel: () => void }) {
  const api = useApi()
  const [date, setDate] = useState(todayIso())
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [invalid, setInvalid] = useState(false)

  async function pay() {
    if (!isIsoDate(date)) {
      setInvalid(true)
      return
    }
    setInvalid(false)
    setPending(true)
    setError(null)
    try {
      await api.financial.expenses.pay(expense.expenseId, date)
      onPaid()
    } catch (failure) {
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  return (
    <div className="form-row">
      <Field label={`Data do pagamento de "${expense.descricao}"`} error={invalid ? 'Informe uma data válida.' : null}>
        <input type="date" value={date} onChange={(event) => setDate(event.target.value)} />
      </Field>
      <div className="form-actions">
        <button type="button" onClick={pay} disabled={pending}>
          {pending ? 'Registrando…' : 'Confirmar pagamento'}
        </button>
        <button type="button" className="secondary" onClick={onCancel} disabled={pending}>
          Cancelar
        </button>
      </div>
      <div className="form-feedback">
        <ErrorNotice error={error} />
      </div>
    </div>
  )
}

/**
 * Despesas (RF07): nascem pendentes e só entram no fluxo de caixa depois de pagas (RN03). Despesas pagas podem ser
 * editadas e removidas; o caixa passa a refletir a alteração.
 */
export function ExpensesPage() {
  const api = useApi()
  const [page, setPage] = useState(0)
  const expenses = useAsync(() => api.financial.expenses.list(page, PAGE_SIZE), [api, page])
  const [editing, setEditing] = useState<string | null>(null)
  const [paying, setPaying] = useState<string | null>(null)
  const [actionError, setActionError] = useState<unknown>(null)
  const keyHolder = useRef<IdempotencyKeyHolder | null>(null)
  if (keyHolder.current === null) {
    keyHolder.current = new IdempotencyKeyHolder()
  }

  async function create(input: LedgerEntryInput) {
    const holder = keyHolder.current!
    try {
      await api.financial.expenses.create(input, holder.key)
      holder.onSuccess()
      setPage(0)
      expenses.reload()
    } catch (error) {
      holder.onFailure(error)
      throw error
    }
  }

  async function remove(expense: Expense) {
    const warning =
      expense.estado === 'PAGA'
        ? `Remover a despesa paga "${expense.descricao}"? O fluxo de caixa do período do pagamento será recalculado.`
        : `Remover a despesa "${expense.descricao}"?`
    if (!window.confirm(warning)) {
      return
    }
    setActionError(null)
    try {
      await api.financial.expenses.remove(expense.expenseId)
      expenses.reload()
    } catch (error) {
      setActionError(error)
    }
  }

  return (
    <>
      <PageHeader title="Despesas" />
      <h2>Nova despesa</h2>
      <LedgerForm initial={emptyLedgerValues()} submitLabel="Registrar despesa" onSubmit={create} />

      <h2>Despesas registradas</h2>
      <ErrorNotice error={expenses.error ?? actionError} />
      {expenses.loading && !expenses.data ? <Loading /> : null}
      {expenses.data ? (
        <>
          <table>
            <thead>
              <tr>
                <th>Data</th>
                <th>Descrição</th>
                <th className="num">Valor</th>
                <th>Estado</th>
                <th>Pagamento</th>
                <th>Ações</th>
              </tr>
            </thead>
            <tbody>
              {expenses.data.content.length === 0 ? (
                <tr>
                  <td colSpan={6} className="muted">
                    Nenhuma despesa registrada.
                  </td>
                </tr>
              ) : null}
              {expenses.data.content.map((expense) => {
                if (editing === expense.expenseId) {
                  return (
                    <tr key={expense.expenseId}>
                      <td colSpan={6}>
                        <LedgerForm
                          initial={ledgerValuesFrom({
                            descricao: expense.descricao,
                            valor: expense.valor,
                            data: expense.data,
                          })}
                          submitLabel="Salvar"
                          onCancel={() => setEditing(null)}
                          onSubmit={async (input) => {
                            await api.financial.expenses.update(expense.expenseId, input)
                            setEditing(null)
                            expenses.reload()
                          }}
                        />
                      </td>
                    </tr>
                  )
                }
                if (paying === expense.expenseId) {
                  return (
                    <tr key={expense.expenseId}>
                      <td colSpan={6}>
                        <PaymentForm
                          expense={expense}
                          onCancel={() => setPaying(null)}
                          onPaid={() => {
                            setPaying(null)
                            expenses.reload()
                          }}
                        />
                      </td>
                    </tr>
                  )
                }
                return (
                  <tr key={expense.expenseId}>
                    <td>{formatIsoDate(expense.data)}</td>
                    <td>{expense.descricao}</td>
                    <td className="num">{formatMoney(expense.valor)}</td>
                    <td>
                      <Badge tone={expense.estado === 'PAGA' ? 'green' : 'amber'}>
                        {expense.estado === 'PAGA' ? 'Paga' : 'Pendente'}
                      </Badge>
                    </td>
                    <td>{expense.dataPagamento ? formatIsoDate(expense.dataPagamento) : '—'}</td>
                    <td className="actions">
                      {expense.estado === 'PENDENTE' ? (
                        <button type="button" onClick={() => setPaying(expense.expenseId)}>
                          Pagar
                        </button>
                      ) : null}
                      <button type="button" className="secondary" onClick={() => setEditing(expense.expenseId)}>
                        Editar
                      </button>
                      <button type="button" className="danger" onClick={() => remove(expense)}>
                        Remover
                      </button>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
          <Pagination
            page={expenses.data.page}
            totalPages={expenses.data.totalPages}
            totalElements={expenses.data.totalElements}
            onPage={setPage}
          />
        </>
      ) : null}
    </>
  )
}
