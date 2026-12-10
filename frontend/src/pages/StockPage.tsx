import { useState } from 'react'
import { useApi } from '../api/useApi.ts'
import type { StockItem } from '../api/types.ts'
import { ErrorNotice, Loading, PageHeader } from '../components/ui.tsx'
import { useAsync } from '../hooks/useAsync.ts'
import { formatInstant } from '../lib/dates.ts'
import { parseQuantity } from '../lib/numbers.ts'

function StockRow({ item, onSaved }: { item: StockItem; onSaved: () => void }) {
  const api = useApi()
  const [value, setValue] = useState(String(item.quantity))
  const [pending, setPending] = useState(false)
  const [message, setMessage] = useState<string | null>(null)
  const [error, setError] = useState<unknown>(null)

  async function save() {
    const quantity = parseQuantity(value, 0)
    if (!quantity.ok) {
      setMessage(quantity.error)
      return
    }
    setMessage(null)
    setPending(true)
    setError(null)
    try {
      await api.stock.update(item.productId, quantity.value)
      onSaved()
    } catch (failure) {
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  return (
    <tr>
      <td>{item.name}</td>
      <td className="num">{item.quantity}</td>
      <td>
        <div className="stock-control">
        <input
          className="inline-input"
          aria-label={`Nova quantidade de ${item.name}`}
          inputMode="numeric"
          value={value}
          onChange={(event) => setValue(event.target.value)}
        />{' '}
        <button type="button" onClick={save} disabled={pending || value === String(item.quantity)}>
          {pending ? 'Salvando…' : 'Atualizar'}
        </button>
        </div>
        {message ? <small className="field-error"> {message}</small> : null}
        <ErrorNotice error={error} />
      </td>
      <td>{formatInstant(item.updatedAt)}</td>
    </tr>
  )
}

/** Consulta e atualização da quantidade disponível de cada produto (RF04). */
export function StockPage() {
  const api = useApi()
  const stock = useAsync(() => api.stock.list(), [api])

  return (
    <>
      <PageHeader title="Estoque" />
      <p className="muted">A quantidade informada substitui a quantidade disponível do produto.</p>
      <ErrorNotice error={stock.error} />
      {stock.loading && !stock.data ? <Loading /> : null}
      {stock.data ? (
        <table>
          <thead>
            <tr>
              <th>Produto</th>
              <th className="num">Disponível</th>
              <th>Definir nova quantidade</th>
              <th>Atualizado em</th>
            </tr>
          </thead>
          <tbody>
            {stock.data.length === 0 ? (
              <tr>
                <td colSpan={4} className="muted">
                  Nenhum produto cadastrado.
                </td>
              </tr>
            ) : null}
            {stock.data.map((item) => (
              <StockRow key={`${item.productId}-${item.updatedAt}`} item={item} onSaved={stock.reload} />
            ))}
          </tbody>
        </table>
      ) : null}
    </>
  )
}
