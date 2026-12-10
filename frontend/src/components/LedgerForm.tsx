import { useState, type FormEvent } from 'react'
import type { LedgerEntryInput } from '../api/types.ts'
import { emptyLedgerValues, validateLedger, type LedgerFormValues } from '../lib/ledger.ts'
import { Alert, ErrorNotice, Field } from './ui.tsx'

/**
 * Formulário comum de receita manual e despesa (descrição, valor e data). `onSubmit` recebe os dados validados;
 * se rejeitar, o erro da API aparece abaixo do formulário e os campos são mantidos.
 */
export function LedgerForm({
  initial,
  submitLabel,
  onSubmit,
  onCancel,
}: {
  initial: LedgerFormValues
  submitLabel: string
  onSubmit: (input: LedgerEntryInput) => Promise<void>
  onCancel?: () => void
}) {
  const [values, setValues] = useState(initial)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<unknown>(null)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    const result = validateLedger(values)
    if ('errors' in result) {
      setErrors(result.errors)
      return
    }
    setErrors({})
    setPending(true)
    setError(null)
    try {
      await onSubmit(result.input)
      setValues(emptyLedgerValues())
    } catch (failure) {
      setError(failure)
    } finally {
      setPending(false)
    }
  }

  return (
    <form className="form-row" onSubmit={handleSubmit} noValidate>
      <Field label="Descrição" error={errors.descricao}>
        <input
          value={values.descricao}
          maxLength={300}
          onChange={(event) => setValues({ ...values, descricao: event.target.value })}
        />
      </Field>
      <Field label="Valor (R$)" error={errors.valor}>
        <input
          inputMode="decimal"
          value={values.valor}
          placeholder="0,00"
          onChange={(event) => setValues({ ...values, valor: event.target.value })}
        />
      </Field>
      <Field label="Data" error={errors.data}>
        <input
          type="date"
          value={values.data}
          onChange={(event) => setValues({ ...values, data: event.target.value })}
        />
      </Field>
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
        {Object.keys(errors).length > 0 ? <Alert kind="warning">Corrija os campos destacados.</Alert> : null}
      </div>
    </form>
  )
}
