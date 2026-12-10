import { useAuth } from '../auth/useAuth.ts'
import { NAV_ITEMS } from '../components/navItems.ts'
import { PageHeader } from '../components/ui.tsx'
import { canAccess } from '../lib/permissions.ts'

const moduleDetails: Record<string, { description: string; icon: string; action: string }> = {
  '#/produtos': { description: 'Cadastre produtos e mantenha nomes e preços atualizados.', icon: 'package.svg', action: 'Abrir produtos' },
  '#/estoque': { description: 'Consulte as quantidades disponíveis e atualize o estoque.', icon: 'warehouse.svg', action: 'Ver estoque' },
  '#/vendas': { description: 'Registre vendas e confira os detalhes e os resultados.', icon: 'cart.svg', action: 'Acessar vendas' },
  '#/receitas': { description: 'Consulte receitas de venda e registre receitas manuais.', icon: 'coins.svg', action: 'Ver receitas' },
  '#/despesas': { description: 'Registre despesas e acompanhe os pagamentos.', icon: 'receipt.svg', action: 'Acessar despesas' },
  '#/fluxo-de-caixa': { description: 'Acompanhe entradas, despesas pagas e saldo por período.', icon: 'finance.svg', action: 'Abrir fluxo de caixa' },
  '#/relatorios': { description: 'Consulte os totais financeiros agrupados por período.', icon: 'report.svg', action: 'Ver relatórios' },
  '#/usuarios': { description: 'Cadastre funcionários e gerencie quem acessa o sistema.', icon: 'users.svg', action: 'Gerenciar acessos' },
}

/** Início: atalhos para as áreas que o perfil do usuário pode usar. */
export function HomePage() {
  const { session } = useAuth()
  const items = NAV_ITEMS.filter((item) => canAccess(session?.role, item.feature))
  return (
    <>
      <PageHeader title="Painel" />
      <section className="dashboard-welcome">
        <div>
          <p className="section-kicker">FERRAGISTA MUNDIAL</p>
          <h2>Bem-vindo à gestão da sua loja</h2>
          <p className="muted">Acesse os módulos disponíveis para o seu perfil e continue de onde precisa.</p>
        </div>
        <img src="/assets/figma/wrench.svg" alt="" />
      </section>
      <div className="dashboard-grid">
        {items.map((item) => (
          <a key={item.href} className="dashboard-card" href={item.href}>
            <span className="dashboard-card-icon"><img src={`/assets/figma/${moduleDetails[item.href]?.icon ?? 'package.svg'}`} alt="" /></span>
            <span className="dashboard-card-copy">
              <strong>{item.label}</strong>
              <small>{moduleDetails[item.href]?.description}</small>
            </span>
            <span className="dashboard-card-action">{moduleDetails[item.href]?.action}<span aria-hidden="true">→</span></span>
          </a>
        ))}
      </div>
    </>
  )
}
