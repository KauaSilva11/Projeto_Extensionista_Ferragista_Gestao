import type { SaleItemInput, SaleStatus } from '../api/types.ts'
import { parseQuantity } from './numbers.ts'

export interface SaleRow {
  /** Identificador interno da linha na tela. */
  key: string
  produtoId: string
  quantidade: string
}

/**
 * Monta os itens do pedido de venda (`produtoId` e `quantidade`, sem preço) com as mesmas regras do Sales:
 * lista não vazia, produto escolhido, quantidade inteira maior ou igual a 1 e nenhum produto repetido.
 */
export function buildSaleItems(rows: SaleRow[]): { items: SaleItemInput[] } | { error: string } {
  if (rows.length === 0) {
    return { error: 'Adicione ao menos um item.' }
  }
  const seen = new Set<string>()
  const items: SaleItemInput[] = []
  for (const [index, row] of rows.entries()) {
    const label = `Item ${index + 1}`
    if (!row.produtoId) {
      return { error: `${label}: escolha um produto.` }
    }
    if (seen.has(row.produtoId)) {
      return { error: `${label}: o produto já aparece em outro item. Some as quantidades em uma única linha.` }
    }
    seen.add(row.produtoId)
    const quantity = parseQuantity(row.quantidade, 1)
    if (!quantity.ok) {
      return { error: `${label}: ${quantity.error}` }
    }
    items.push({ produtoId: row.produtoId, quantidade: quantity.value })
  }
  return { items }
}

const STATUS_LABELS: Record<SaleStatus, string> = {
  PENDENTE: 'Pendente',
  CONCLUIDA: 'Concluída',
  CANCELADA: 'Cancelada',
  REJEITADA: 'Rejeitada',
  PENDENTE_RECONCILIACAO: 'Pendente de reconciliação',
}

export function saleStatusLabel(status: string): string {
  return STATUS_LABELS[status as SaleStatus] ?? status
}

export function saleStatusTone(status: string): 'green' | 'red' | 'amber' | 'gray' {
  switch (status) {
    case 'CONCLUIDA':
      return 'green'
    case 'REJEITADA':
    case 'CANCELADA':
      return 'red'
    case 'PENDENTE':
    case 'PENDENTE_RECONCILIACAO':
      return 'amber'
    default:
      return 'gray'
  }
}
