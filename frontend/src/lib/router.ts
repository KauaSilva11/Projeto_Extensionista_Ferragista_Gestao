import type { Feature } from './permissions.ts'

export type Route =
  | { name: 'home' }
  | { name: 'products' }
  | { name: 'stock' }
  | { name: 'sales' }
  | { name: 'newSale' }
  | { name: 'saleDetail'; saleId: string }
  | { name: 'revenues' }
  | { name: 'expenses' }
  | { name: 'cashFlow' }
  | { name: 'reports' }
  | { name: 'users' }
  | { name: 'settings' }
  | { name: 'notFound' }

const UUID = /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/

/** Rotas por hash (`#/produtos`), sem dependência de biblioteca de roteamento. */
export function parseRoute(hash: string): Route {
  const path = hash.replace(/^#/, '').split('?')[0].replace(/\/+$/, '')
  switch (path) {
    case '':
    case '/':
      return { name: 'home' }
    case '/produtos':
      return { name: 'products' }
    case '/estoque':
      return { name: 'stock' }
    case '/vendas':
      return { name: 'sales' }
    case '/vendas/nova':
      return { name: 'newSale' }
    case '/receitas':
      return { name: 'revenues' }
    case '/despesas':
      return { name: 'expenses' }
    case '/fluxo-de-caixa':
      return { name: 'cashFlow' }
    case '/relatorios':
      return { name: 'reports' }
    case '/usuarios':
      return { name: 'users' }
    case '/configuracoes':
      return { name: 'settings' }
  }
  const sale = /^\/vendas\/([^/]+)$/.exec(path)
  if (sale && UUID.test(sale[1])) {
    return { name: 'saleDetail', saleId: sale[1] }
  }
  return { name: 'notFound' }
}

/** Funcionalidade exigida para exibir a rota (usada só na interface; os serviços autorizam de verdade). */
export function routeFeature(route: Route): Feature | null {
  switch (route.name) {
    case 'products':
      return 'products'
    case 'stock':
      return 'stock'
    case 'sales':
    case 'newSale':
    case 'saleDetail':
      return 'sales'
    case 'revenues':
      return 'revenues'
    case 'expenses':
      return 'expenses'
    case 'cashFlow':
      return 'cashFlow'
    case 'reports':
      return 'reports'
    case 'users':
      return 'users'
    default:
      return null
  }
}

export const hrefs = {
  home: '#/',
  products: '#/produtos',
  stock: '#/estoque',
  sales: '#/vendas',
  newSale: '#/vendas/nova',
  saleDetail: (saleId: string) => `#/vendas/${saleId}`,
  revenues: '#/receitas',
  expenses: '#/despesas',
  cashFlow: '#/fluxo-de-caixa',
  reports: '#/relatorios',
  users: '#/usuarios',
  settings: '#/configuracoes',
} as const
