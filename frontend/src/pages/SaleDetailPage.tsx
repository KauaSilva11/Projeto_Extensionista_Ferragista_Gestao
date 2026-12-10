import { useApi } from '../api/useApi.ts'
import { Alert, Badge, ErrorNotice, Loading, PageHeader } from '../components/ui.tsx'
import { useAsync } from '../hooks/useAsync.ts'
import { formatInstant } from '../lib/dates.ts'
import { formatMoney } from '../lib/money.ts'
import { hrefs } from '../lib/router.ts'
import { saleStatusLabel, saleStatusTone } from '../lib/sale.ts'

/** Detalhe de uma venda. Os nomes vêm do cadastro atual de produtos; produto removido aparece pelo identificador. */
export function SaleDetailPage({ saleId }: { saleId: string }) {
  const api = useApi()
  const sale = useAsync(() => api.sales.get(saleId), [api, saleId])
  const products = useAsync(() => api.products.list(), [api])
  const names = new Map((products.data ?? []).map((product) => [product.id, product.name]))

  return (
    <>
      <PageHeader title="Detalhe da venda">
        <a className="button secondary" href={hrefs.sales}>
          Voltar para vendas
        </a>
      </PageHeader>
      <ErrorNotice error={sale.error} />
      {sale.loading && !sale.data ? <Loading /> : null}
      {sale.data ? (
        <>
          <dl className="details">
            <dt>Código</dt>
            <dd>
              <code>{sale.data.saleId}</code>
            </dd>
            <dt>Estado</dt>
            <dd>
              <Badge tone={saleStatusTone(sale.data.estado)}>{saleStatusLabel(sale.data.estado)}</Badge>
            </dd>
            <dt>Registrada em</dt>
            <dd>{formatInstant(sale.data.createdAt)}</dd>
            <dt>Total</dt>
            <dd>{formatMoney(sale.data.valorTotal)}</dd>
          </dl>
          {sale.data.estado === 'PENDENTE_RECONCILIACAO' ? (
            <Alert kind="warning">
              O resultado desta venda não foi confirmado e aguarda verificação manual da equipe. Informe o código acima.
            </Alert>
          ) : null}
          {sale.data.valorTotal === null ? (
            <p className="muted">Preços e total aparecem somente depois que o estoque confirma a baixa.</p>
          ) : null}
          <table>
            <thead>
              <tr>
                <th>Produto</th>
                <th className="num">Quantidade</th>
                <th className="num">Preço unitário</th>
              </tr>
            </thead>
            <tbody>
              {sale.data.itens.map((item) => (
                <tr key={item.produtoId}>
                  <td>{names.get(item.produtoId) ?? <code>{item.produtoId}</code>}</td>
                  <td className="num">{item.quantidade}</td>
                  <td className="num">{formatMoney(item.precoUnitario)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      ) : null}
    </>
  )
}
