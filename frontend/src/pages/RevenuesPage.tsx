import { useRef, useState } from 'react'
import { useApi } from '../api/useApi.ts'
import type { LedgerEntryInput, Revenue } from '../api/types.ts'
import { LedgerForm } from '../components/LedgerForm.tsx'
import { Badge, ErrorNotice, Loading, PageHeader, Pagination } from '../components/ui.tsx'
import { useAsync } from '../hooks/useAsync.ts'
import { formatInstant, formatIsoDate } from '../lib/dates.ts'
import { IdempotencyKeyHolder } from '../lib/idempotency.ts'
import { emptyLedgerValues, ledgerValuesFrom } from '../lib/ledger.ts'
import { formatMoney } from '../lib/money.ts'
import { hrefs } from '../lib/router.ts'

const PAGE_SIZE = 20

/**
 * Receitas (RF06): lista unificada de receitas manuais e de venda. Receita de venda é somente leitura aqui e só
 * nasce de uma venda concluída. Cada criação manual envia um `Idempotency-Key`.
 */
export function RevenuesPage() {
  const api = useApi()
  const [page, setPage] = useState(0)
  const revenues = useAsync(() => api.financial.revenues.list(page, PAGE_SIZE), [api, page])
  const [editing, setEditing] = useState<string | null>(null)
  const [actionError, setActionError] = useState<unknown>(null)
  const keyHolder = useRef<IdempotencyKeyHolder | null>(null)
  if (keyHolder.current === null) {
    keyHolder.current = new IdempotencyKeyHolder()
  }

  async function create(input: LedgerEntryInput) {
    const holder = keyHolder.current!
    try {
      await api.financial.revenues.create(input, holder.key)
      holder.onSuccess()
      setPage(0)
      revenues.reload()
    } catch (error) {
      holder.onFailure(error)
      throw error
    }
  }

  async function remove(revenue: Revenue) {
    if (!window.confirm(`Remover a receita "${revenue.descricao}"?`)) {
      return
    }
    setActionError(null)
    try {
      await api.financial.revenues.remove(revenue.revenueId)
      revenues.reload()
    } catch (error) {
      setActionError(error)
    }
  }

  return (
    <>
      <PageHeader title="Receitas" />
      <h2>Nova receita manual</h2>
      <LedgerForm initial={emptyLedgerValues()} submitLabel="Registrar receita" onSubmit={create} />

      <h2>Receitas registradas</h2>
      <p className="muted">
        Receitas de venda são geradas pelas vendas concluídas e não podem ser alteradas aqui.
      </p>
      <ErrorNotice error={revenues.error ?? actionError} />
      {revenues.loading && !revenues.data ? <Loading /> : null}
      {revenues.data ? (
        <>
          <table>
            <thead>
              <tr>
                <th>Data</th>
                <th>Origem</th>
                <th>Descrição</th>
                <th className="num">Valor</th>
                <th>Registrada em</th>
                <th>Ações</th>
              </tr>
            </thead>
            <tbody>
              {revenues.data.content.length === 0 ? (
                <tr>
                  <td colSpan={6} className="muted">
                    Nenhuma receita registrada.
                  </td>
                </tr>
              ) : null}
              {revenues.data.content.map((revenue) =>
                editing === revenue.revenueId ? (
                  <tr key={revenue.revenueId}>
                    <td colSpan={6}>
                      <LedgerForm
                        initial={ledgerValuesFrom({
                          descricao: revenue.descricao,
                          valor: revenue.valor,
                          data: revenue.data,
                        })}
                        submitLabel="Salvar"
                        onCancel={() => setEditing(null)}
                        onSubmit={async (input) => {
                          await api.financial.revenues.update(revenue.revenueId, input)
                          setEditing(null)
                          revenues.reload()
                        }}
                      />
                    </td>
                  </tr>
                ) : (
                  <tr key={revenue.revenueId}>
                    <td>{formatIsoDate(revenue.data)}</td>
                    <td>
                      <Badge tone={revenue.origem === 'VENDA' ? 'gray' : 'green'}>
                        {revenue.origem === 'VENDA' ? 'Venda' : 'Manual'}
                      </Badge>
                    </td>
                    <td>
                      {revenue.origem === 'VENDA' && revenue.saleId ? (
                        <a href={hrefs.saleDetail(revenue.saleId)}>
                          {revenue.descricao ?? `Venda ${revenue.saleId.slice(0, 8)}`}
                        </a>
                      ) : revenue.descricao}
                    </td>
                    <td className="num">{formatMoney(revenue.valor)}</td>
                    <td>{formatInstant(revenue.createdAt)}</td>
                    <td className="actions">
                      {revenue.origem === 'MANUAL' ? (
                        <>
                          <button type="button" className="secondary" onClick={() => setEditing(revenue.revenueId)}>
                            Editar
                          </button>
                          <button type="button" className="danger" onClick={() => remove(revenue)}>
                            Remover
                          </button>
                        </>
                      ) : revenue.saleId ? (
                        <a className="button secondary" href={hrefs.saleDetail(revenue.saleId)}>Ver itens da venda</a>
                      ) : (
                        <span className="muted">Somente leitura</span>
                      )}
                    </td>
                  </tr>
                ),
              )}
            </tbody>
          </table>
          <Pagination
            page={revenues.data.page}
            totalPages={revenues.data.totalPages}
            totalElements={revenues.data.totalElements}
            onPage={setPage}
          />
        </>
      ) : null}
    </>
  )
}
