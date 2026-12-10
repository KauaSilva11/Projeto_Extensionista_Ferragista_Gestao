export type Role = 'PROPRIETARIO' | 'FUNCIONARIO'

export type Feature =
  | 'products'
  | 'stock'
  | 'sales'
  | 'revenues'
  | 'expenses'
  | 'cashFlow'
  | 'reports'
  | 'users'

const OWNER_ONLY: ReadonlySet<Feature> = new Set<Feature>(['cashFlow', 'reports', 'users'])

/**
 * Usada somente para mostrar ou ocultar opções. A autorização real continua nos serviços: o proprietário acessa
 * tudo; o funcionário opera produtos, estoque, vendas, receitas e despesas, mas não vê fluxo de caixa, relatórios
 * financeiros nem o cadastro de usuários (RN07; seção 12.2).
 */
export function canAccess(role: Role | null | undefined, feature: Feature): boolean {
  if (!role) {
    return false
  }
  return role === 'PROPRIETARIO' || !OWNER_ONLY.has(feature)
}

export function roleLabel(role: Role): string {
  return role === 'PROPRIETARIO' ? 'Proprietário' : 'Funcionário'
}
