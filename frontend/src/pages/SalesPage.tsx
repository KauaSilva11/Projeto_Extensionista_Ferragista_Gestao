import { useState } from 'react'
import { useApi } from '../api/useApi.ts'
import { Badge, ErrorNotice, Loading, PageHeader, Pagination } from '../components/ui.tsx'
import { useAsync } from '../hooks/useAsync.ts'
import { formatInstant } from '../lib/dates.ts'
import { formatMoney } from '../lib/money.ts'
import { hrefs } from '../lib/router.ts'
import { saleStatusLabel, saleStatusTone } from '../lib/sale.ts'

const PAGE_SIZE = 20

/** Lista paginada de vendas (mais recentes primeiro). Preço e total ficam em branco enquanto a baixa não foi confirmada. */
export function SalesPage() {
  const api = useApi()
  const [page, setPage] = useState(0)
  const sales = useAsync(() => api.sales.list(page, PAGE_SIZE), [api, page])

  return (
    <>
      <PageHeader title="Vendas">
        <a className="button" href={hrefs.newSale}>
          Nova venda
        </a>
        <button type="button" className="secondary" onClick={sales.reload}>
          Atualizar
        </button>
      </PageHeader>
      <ErrorNotice error={sales.error} />
      {sales.loading && !sales.data ? <Loading /> : null}
      {sales.data ? (
        <>
          <table>
            <thead>
              <tr>
                <th>Data</th>
                <th>Estado</th>
                <th className="num">Itens</th>
                <th className="num">Total</th>
                <th>Código</th>
              </tr>
            </thead>
            <tbody>
              {sales.data.content.length === 0 ? (
                <tr>
                  <td colSpan={5} className="muted">
                    Nenhuma venda registrada.
                  </td>
                </tr>
              ) : null}
              {sales.data.content.map((sale) => (
                <tr key={sale.saleId}>
                  <td>{formatInstant(sale.createdAt)}</td>
                  <td>
                    <Badge tone={saleStatusTone(sale.estado)}>{saleStatusLabel(sale.estado)}</Badge>
                  </td>
                  <td className="num">{sale.itens.length}</td>
                  <td className="num">{formatMoney(sale.valorTotal)}</td>
                  <td>
                    <a href={hrefs.saleDetail(sale.saleId)}>
                      <code>{sale.saleId.slice(0, 8)}</code>
                    </a>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pagination
            page={sales.data.page}
            totalPages={sales.data.totalPages}
            totalElements={sales.data.totalElements}
            onPage={setPage}
          />
        </>
      ) : null}
    </>
  )
}
