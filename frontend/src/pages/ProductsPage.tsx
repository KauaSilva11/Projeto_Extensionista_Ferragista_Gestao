import { useState, type FormEvent } from 'react'
import { useApi } from '../api/useApi.ts'
import type { Product } from '../api/types.ts'
import { ErrorNotice, Field, Loading, PageHeader } from '../components/ui.tsx'
import { useAsync } from '../hooks/useAsync.ts'
import { formatMoney, parseMoney } from '../lib/money.ts'
import { parseQuantity } from '../lib/numbers.ts'

function ProductForm({
  initial,
  withQuantity,
  submitLabel,
  onSubmit,
  onCancel,
}: {
  initial: { name: string; price: string; quantity: string }
  withQuantity: boolean
  submitLabel: string
  onSubmit: (values: { name: string; price: number; quantity: number }) => Promise<void>
  onCancel?: () => void
}) {
  const [values, setValues] = useState(initial)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<unknown>(null)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    const next: Record<string, string> = {}
    const name = values.name.trim()
    if (!name) {
      next.name = 'Informe o nome.'
    } else if (name.length > 255) {
      next.name = 'O nome pode ter no máximo 255 caracteres.'
    }
    const price = parseMoney(values.price)
    if (!price.ok) {
      next.price = price.error
    }
    const quantity = withQuantity ? parseQuantity(values.quantity, 0) : ({ ok: true, value: 0 } as const)
    if (!quantity.ok) {
      next.quantity = quantity.error
    }
    setErrors(next)
    if (!price.ok || !quantity.ok || Object.keys(next).length > 0) {
      return
    }
    setPending(true)
    setError(null)
    try {
      await onSubmit({ name, price: price.value, quantity: quantity.value })
      if (withQuantity) {
        setValues({ name: '', price: '', quantity: '' })
      }
    } catch (failure) {
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  return (
    <form className="form-row" onSubmit={handleSubmit} noValidate>
      <Field label="Nome" error={errors.name}>
        <input value={values.name} maxLength={300} onChange={(e) => setValues({ ...values, name: e.target.value })} />
      </Field>
      <Field label="Preço (R$)" error={errors.price}>
        <input
          inputMode="decimal"
          value={values.price}
          placeholder="0,00"
          onChange={(e) => setValues({ ...values, price: e.target.value })}
        />
      </Field>
      {withQuantity ? (
        <Field label="Quantidade em estoque" error={errors.quantity}>
          <input
            inputMode="numeric"
            value={values.quantity}
            placeholder="0"
            onChange={(e) => setValues({ ...values, quantity: e.target.value })}
          />
        </Field>
      ) : null}
      <div className="form-actions">
        <button type="submit" disabled={pending}>
          {pending ? 'Salvando…' : submitLabel}
        </button>
        {onCancel ? (
          <button type="button" className="secondary" onClick={onCancel} disabled={pending}>
            Cancelar
          </button>
        ) : null}
      </div>
      <div className="form-feedback">
        <ErrorNotice error={error} />
      </div>
    </form>
  )
}

/** Cadastro, consulta, edição e remoção de produtos (RF03). A quantidade em estoque é alterada na tela de Estoque. */
export function ProductsPage() {
  const api = useApi()
  const products = useAsync(() => api.products.list(), [api])
  const [editing, setEditing] = useState<string | null>(null)
  const [filter, setFilter] = useState('')
  const [actionError, setActionError] = useState<unknown>(null)

  async function remove(product: Product) {
    if (!window.confirm(`Remover o produto "${product.name}"?`)) {
      return
    }
    setActionError(null)
    try {
      await api.products.remove(product.id)
      products.reload()
    } catch (failure) {
      setActionError(failure)
    }
  }

  const visible = (products.data ?? []).filter((product) =>
    product.name.toLocaleLowerCase('pt-BR').includes(filter.trim().toLocaleLowerCase('pt-BR')),
  )

  return (
    <>
      <PageHeader title="Produtos" />
      <h2>Novo produto</h2>
      <ProductForm
        initial={{ name: '', price: '', quantity: '' }}
        withQuantity
        submitLabel="Cadastrar produto"
        onSubmit={async (values) => {
          await api.products.create(values)
          products.reload()
        }}
      />

      <h2>Produtos cadastrados</h2>
      <Field label="Buscar pelo nome">
        <input value={filter} onChange={(e) => setFilter(e.target.value)} />
      </Field>
      <ErrorNotice error={products.error ?? actionError} />
      {products.loading && !products.data ? <Loading /> : null}
      {products.data ? (
        <table>
          <thead>
            <tr>
              <th>Nome</th>
              <th className="num">Preço</th>
              <th className="num">Estoque</th>
              <th>Ações</th>
            </tr>
          </thead>
          <tbody>
            {visible.length === 0 ? (
              <tr>
                <td colSpan={4} className="muted">
                  Nenhum produto encontrado.
                </td>
              </tr>
            ) : null}
            {visible.map((product) =>
              editing === product.id ? (
                <tr key={product.id}>
                  <td colSpan={4}>
                    <ProductForm
                      initial={{ name: product.name, price: product.price.toFixed(2).replace('.', ','), quantity: '' }}
                      withQuantity={false}
                      submitLabel="Salvar"
                      onCancel={() => setEditing(null)}
                      onSubmit={async (values) => {
                        await api.products.update(product.id, { name: values.name, price: values.price })
                        setEditing(null)
                        products.reload()
                      }}
                    />
                  </td>
                </tr>
              ) : (
                <tr key={product.id}>
                  <td>{product.name}</td>
                  <td className="num">{formatMoney(product.price)}</td>
                  <td className="num">{product.quantity}</td>
                  <td className="actions">
                    <button type="button" className="secondary" onClick={() => setEditing(product.id)}>
                      Editar
                    </button>
                    <button type="button" className="danger" onClick={() => remove(product)}>
                      Remover
                    </button>
                  </td>
                </tr>
              ),
            )}
          </tbody>
        </table>
      ) : null}
    </>
  )
}
