import { useState, type FormEvent } from 'react'
import { useApi } from '../api/useApi.ts'
import type { Product, SaleCreated } from '../api/types.ts'
import { Alert, ErrorNotice, Field, Loading, PageHeader } from '../components/ui.tsx'
import { useAsync } from '../hooks/useAsync.ts'
import { NetworkError } from '../api/http.ts'
import { errorMessage, saleOutcomeOf, shortagesOf } from '../lib/errors.ts'
import { formatMoney } from '../lib/money.ts'
import { buildSaleItems, saleStatusLabel, type SaleRow } from '../lib/sale.ts'
import { hrefs } from '../lib/router.ts'

function newRow(): SaleRow {
  return { key: crypto.randomUUID(), produtoId: '', quantidade: '1' }
}

/**
 * Registro de venda (RF05): o usuário escolhe produtos e quantidades; os preços vêm do estoque e são gravados pelo
 * Sales. A tela não repete a venda sozinha: se o resultado não for confirmado, orienta a conferir a lista de vendas.
 */
export function NewSalePage() {
  const api = useApi()
  const products = useAsync(() => api.products.list(), [api])
  const [rows, setRows] = useState<SaleRow[]>(() => [newRow()])
  const [formError, setFormError] = useState<string | null>(null)
  const [pending, setPending] = useState(false)
  const [failure, setFailure] = useState<unknown>(null)
  const [result, setResult] = useState<SaleCreated | null>(null)

  const catalog = products.data ?? []
  const byId = new Map(catalog.map((product) => [product.id, product]))

  function update(key: string, patch: Partial<SaleRow>) {
    setRows((current) => current.map((row) => (row.key === key ? { ...row, ...patch } : row)))
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    const built = buildSaleItems(rows)
    if ('error' in built) {
      setFormError(built.error)
      return
    }
    setFormError(null)
    setFailure(null)
    setResult(null)
    setPending(true)
    try {
      const created = await api.sales.create(built.items)
      setResult(created)
      setRows([newRow()])
      products.reload()
    } catch (error) {
      setFailure(error)
    } finally {
      setPending(false)
    }
  }

  return (
    <>
      <PageHeader title="Nova venda">
        <a className="button secondary" href={hrefs.sales}>
          Ver vendas
        </a>
      </PageHeader>
      <p className="muted">
        Escolha os produtos e as quantidades. O preço é o do cadastro no momento da venda e é registrado pelo sistema.
      </p>
      <ErrorNotice error={products.error} />
      {products.loading && !products.data ? <Loading /> : null}

      <form className="form-column" onSubmit={handleSubmit} noValidate>
        {rows.map((row, index) => {
          const chosen = new Set(rows.filter((other) => other.key !== row.key).map((other) => other.produtoId))
          const product: Product | undefined = byId.get(row.produtoId)
          return (
            <div className="sale-row" key={row.key}>
              <Field label={`Produto (item ${index + 1})`}>
                <select value={row.produtoId} onChange={(e) => update(row.key, { produtoId: e.target.value })}>
                  <option value="">Selecione…</option>
                  {catalog.map((option) => (
                    <option key={option.id} value={option.id} disabled={chosen.has(option.id)}>
                      {option.name} — {formatMoney(option.price)} ({option.quantity} em estoque)
                    </option>
                  ))}
                </select>
              </Field>
              <Field label="Quantidade">
                <input
                  inputMode="numeric"
                  value={row.quantidade}
                  onChange={(e) => update(row.key, { quantidade: e.target.value })}
                />
              </Field>
              <div className="sale-row-info muted">{product ? `Preço atual: ${formatMoney(product.price)}` : ''}</div>
              <button
                type="button"
                className="secondary"
                onClick={() => setRows((current) => current.filter((other) => other.key !== row.key))}
                disabled={rows.length === 1 || pending}
              >
                Remover item
              </button>
            </div>
          )
        })}
        <div className="form-actions">
          <button type="button" className="secondary" onClick={() => setRows((c) => [...c, newRow()])} disabled={pending}>
            Adicionar item
          </button>
          <button type="submit" disabled={pending || catalog.length === 0}>
            {pending ? 'Registrando…' : 'Registrar venda'}
          </button>
        </div>
        {formError ? <Alert kind="warning">{formError}</Alert> : null}
      </form>

      {result ? (
        <Alert kind="success">
          Venda {saleStatusLabel(result.estado).toLowerCase()}. Total: <strong>{formatMoney(result.valorTotal)}</strong>.{' '}
          <a href={hrefs.saleDetail(result.saleId)}>Ver detalhes</a>
          <ul>
            {result.itens.map((item) => (
              <li key={item.produtoId}>
                {byId.get(item.produtoId)?.name ?? item.produtoId}: {item.quantidade} × {formatMoney(item.precoUnitario)}
              </li>
            ))}
          </ul>
        </Alert>
      ) : null}

      <SaleFailure error={failure} byId={byId} />
    </>
  )
}

function SaleFailure({ error, byId }: { error: unknown; byId: Map<string, Product> }) {
  if (!error) {
    return null
  }
  const shortages = shortagesOf(error)
  const outcome = saleOutcomeOf(error)
  return (
    <Alert kind="error">
      <p>{errorMessage(error)}</p>
      {shortages.length > 0 ? (
        <ul>
          {shortages.map((item) => (
            <li key={item.produtoId}>
              {byId.get(item.produtoId)?.name ?? item.produtoId}: pedido {item.quantidadeSolicitada}, disponível{' '}
              {item.quantidadeDisponivel}
            </li>
          ))}
        </ul>
      ) : null}
      {outcome ? (
        <p>
          Venda <code>{outcome.saleId}</code> — estado: <strong>{saleStatusLabel(outcome.estado)}</strong>.{' '}
          {outcome.estado === 'PENDENTE_RECONCILIACAO'
            ? 'O resultado não foi confirmado. Não repita a venda: informe o código da venda à equipe, que fará a verificação manual.'
            : null}{' '}
          <a href={hrefs.saleDetail(outcome.saleId)}>Ver a venda</a>
        </p>
      ) : null}
      {error instanceof NetworkError ? (
        <p>
          Se a conexão caiu depois do envio, a venda pode ter sido registrada. Confira a lista de vendas antes de tentar
          de novo.
        </p>
      ) : null}
    </Alert>
  )
}
