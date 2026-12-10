import type { HttpClient } from './http.ts'
import type {
  CashFlow,
  Expense,
  LedgerEntryInput,
  LoginResponse,
  Page,
  Product,
  ProductCreateInput,
  ProductInput,
  RegisterRequest,
  RegisteredUser,
  Report,
  ReportGroupBy,
  Revenue,
  Sale,
  SaleCreated,
  SaleItemInput,
  StockItem,
  UpdateUserInput,
} from './types.ts'

/**
 * Funções de acesso às APIs. Os caminhos são os públicos do API Gateway (`/api/v1/...`); nunca os `/internal/**`
 * nem as portas dos serviços.
 */
export function createApi(http: HttpClient) {
  return {
    auth: {
      login: (email: string, password: string) =>
        http.request<LoginResponse>('POST', '/api/v1/auth/login', { body: { email, password }, auth: false }),
      /** Primeiro cadastro (sem token, cria o proprietário) ou cadastro de funcionário (token de proprietário). */
      register: (request: RegisterRequest, options: { authenticated: boolean }) =>
        http.request<RegisteredUser>('POST', '/api/v1/auth/register', {
          body: request,
          auth: options.authenticated,
        }),
      listUsers: () => http.request<RegisteredUser[]>('GET', '/api/v1/auth/users'),
      updateUser: (id: string, input: UpdateUserInput) =>
        http.request<RegisteredUser>('PUT', `/api/v1/auth/users/${id}`, { body: input }),
      removeUser: (id: string) => http.request<void>('DELETE', `/api/v1/auth/users/${id}`),
    },

    products: {
      list: () => http.request<Product[]>('GET', '/api/v1/products'),
      create: (input: ProductCreateInput) => http.request<Product>('POST', '/api/v1/products', { body: input }),
      update: (id: string, input: ProductInput) =>
        http.request<Product>('PUT', `/api/v1/products/${id}`, { body: input }),
      remove: (id: string) => http.request<void>('DELETE', `/api/v1/products/${id}`),
    },

    stock: {
      list: () => http.request<StockItem[]>('GET', '/api/v1/stock'),
      update: (productId: string, quantity: number) =>
        http.request<StockItem>('PUT', `/api/v1/stock/${productId}`, { body: { quantity } }),
    },

    sales: {
      create: (itens: SaleItemInput[]) => http.request<SaleCreated>('POST', '/api/v1/sales', { body: { itens } }),
      list: (page: number, size: number) =>
        http.request<Page<Sale>>('GET', '/api/v1/sales', { query: { page, size } }),
      get: (saleId: string) => http.request<Sale>('GET', `/api/v1/sales/${saleId}`),
    },

    financial: {
      revenues: {
        list: (page: number, size: number) =>
          http.request<Page<Revenue>>('GET', '/api/v1/financial/revenues', { query: { page, size } }),
        create: (input: LedgerEntryInput, idempotencyKey: string) =>
          http.request<Revenue>('POST', '/api/v1/financial/revenues', { body: input, idempotencyKey }),
        update: (revenueId: string, input: LedgerEntryInput) =>
          http.request<Revenue>('PUT', `/api/v1/financial/revenues/${revenueId}`, { body: input }),
        remove: (revenueId: string) => http.request<void>('DELETE', `/api/v1/financial/revenues/${revenueId}`),
      },
      expenses: {
        list: (page: number, size: number) =>
          http.request<Page<Expense>>('GET', '/api/v1/financial/expenses', { query: { page, size } }),
        create: (input: LedgerEntryInput, idempotencyKey: string) =>
          http.request<Expense>('POST', '/api/v1/financial/expenses', { body: input, idempotencyKey }),
        update: (expenseId: string, input: LedgerEntryInput) =>
          http.request<Expense>('PUT', `/api/v1/financial/expenses/${expenseId}`, { body: input }),
        remove: (expenseId: string) => http.request<void>('DELETE', `/api/v1/financial/expenses/${expenseId}`),
        pay: (expenseId: string, dataPagamento: string) =>
          http.request<Expense>('POST', `/api/v1/financial/expenses/${expenseId}/payment`, {
            body: { dataPagamento },
          }),
      },
      cashFlow: (startDate: string, endDate: string) =>
        http.request<CashFlow>('GET', '/api/v1/financial/cash-flow', { query: { startDate, endDate } }),
      report: (startDate: string, endDate: string, groupBy: ReportGroupBy) =>
        http.request<Report>('GET', '/api/v1/financial/reports', { query: { startDate, endDate, groupBy } }),
    },
  }
}

export type Api = ReturnType<typeof createApi>
