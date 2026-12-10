import type { Feature } from '../lib/permissions.ts'
import { hrefs, type Route } from '../lib/router.ts'

export interface NavItem {
  label: string
  href: string
  feature: Feature
  routes: Route['name'][]
}

export const NAV_ITEMS: NavItem[] = [
  { label: 'Produtos', href: hrefs.products, feature: 'products', routes: ['products'] },
  { label: 'Estoque', href: hrefs.stock, feature: 'stock', routes: ['stock'] },
  { label: 'Vendas', href: hrefs.sales, feature: 'sales', routes: ['sales', 'newSale', 'saleDetail'] },
  { label: 'Receitas', href: hrefs.revenues, feature: 'revenues', routes: ['revenues'] },
  { label: 'Despesas', href: hrefs.expenses, feature: 'expenses', routes: ['expenses'] },
  { label: 'Fluxo de caixa', href: hrefs.cashFlow, feature: 'cashFlow', routes: ['cashFlow'] },
  { label: 'Relatórios', href: hrefs.reports, feature: 'reports', routes: ['reports'] },
  { label: 'Usuários', href: hrefs.users, feature: 'users', routes: ['users'] },
]
