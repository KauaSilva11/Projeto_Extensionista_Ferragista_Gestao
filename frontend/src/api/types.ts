/** Tipos dos contratos usados pelo frontend (seções 6, 12, 15, 16, 17 e 18 de `docs/arquitetura-servicos`). */

import type { Role } from '../lib/permissions.ts'

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

// Auth (seção 12)
export interface LoginResponse {
  accessToken: string
  tokenType: string
}

export interface RegisterRequest {
  name: string
  email: string
  password: string
}

export interface RegisteredUser {
  id: string
  name: string
  email: string
  role: Role
  active: boolean
  createdAt: string
}

export interface UpdateUserInput {
  name: string
  email: string
}

// Product/Stock (README do serviço)
export interface Product {
  id: string
  name: string
  price: number
  quantity: number
  createdAt: string
  updatedAt: string
}

export interface ProductInput {
  name: string
  price: number
}

export interface ProductCreateInput extends ProductInput {
  quantity: number
}

export interface StockItem {
  productId: string
  name: string
  quantity: number
  updatedAt: string
}

// Sales (seções 6 e 16)
export type SaleStatus = 'PENDENTE' | 'CONCLUIDA' | 'CANCELADA' | 'REJEITADA' | 'PENDENTE_RECONCILIACAO'

export interface SaleItemInput {
  produtoId: string
  quantidade: number
}

export interface SaleCreated {
  saleId: string
  estado: SaleStatus
  itens: { produtoId: string; quantidade: number; precoUnitario: number }[]
  valorTotal: number
}

export interface Sale {
  saleId: string
  estado: SaleStatus
  createdAt: string
  /** `precoUnitario` e `valorTotal` são `null` enquanto a baixa do estoque não foi confirmada. */
  itens: { produtoId: string; quantidade: number; precoUnitario: number | null }[]
  valorTotal: number | null
}

export interface StockShortage {
  produtoId: string
  quantidadeSolicitada: number
  quantidadeDisponivel: number
}

// Financial (seção 18)
export interface LedgerEntryInput {
  descricao: string
  valor: number
  /** `AAAA-MM-DD` */
  data: string
}

export type RevenueOrigin = 'MANUAL' | 'VENDA'

export interface Revenue {
  revenueId: string
  origem: RevenueOrigin
  saleId: string | null
  descricao: string | null
  valor: number
  data: string
  createdAt: string
}

export type ExpenseStatus = 'PENDENTE' | 'PAGA'

export interface Expense {
  expenseId: string
  descricao: string
  valor: number
  data: string
  estado: ExpenseStatus
  dataPagamento: string | null
  createdAt: string
}

export interface CashFlow {
  startDate: string
  endDate: string
  entradas: number
  despesasPagas: number
  saldo: number
}

export type ReportGroupBy = 'DAY' | 'MONTH'

export interface Report {
  startDate: string
  endDate: string
  groupBy: ReportGroupBy
  periodos: { periodo: string; entradas: number; despesasPagas: number; saldo: number }[]
  totais: { entradas: number; despesasPagas: number; saldo: number }
}
