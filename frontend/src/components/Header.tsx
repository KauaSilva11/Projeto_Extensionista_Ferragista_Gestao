import { useAuth } from '../auth/useAuth.ts'
import { canAccess, roleLabel } from '../lib/permissions.ts'
import { hrefs, type Route } from '../lib/router.ts'
import { NAV_ITEMS } from './navItems.ts'

const icons: Record<string, string> = {
  [hrefs.home]: 'dashboard.svg',
  [hrefs.products]: 'package.svg',
  [hrefs.stock]: 'package.svg',
  [hrefs.sales]: 'cart.svg',
  [hrefs.revenues]: 'finance.svg',
  [hrefs.expenses]: 'finance.svg',
  [hrefs.cashFlow]: 'finance.svg',
  [hrefs.reports]: 'finance.svg',
  [hrefs.users]: 'avatar.svg',
  [hrefs.settings]: 'settings.svg',
}

function isCurrent(route: Route, href: string): boolean {
  if (href === hrefs.home) return route.name === 'home'
  if (href === hrefs.products) return route.name === 'products'
  if (href === hrefs.stock) return route.name === 'stock'
  if (href === hrefs.sales) return ['sales', 'newSale', 'saleDetail'].includes(route.name)
  if (href === hrefs.revenues) return route.name === 'revenues'
  if (href === hrefs.expenses) return route.name === 'expenses'
  if (href === hrefs.cashFlow) return route.name === 'cashFlow'
  if (href === hrefs.reports) return route.name === 'reports'
  if (href === hrefs.users) return route.name === 'users'
  return route.name === 'settings'
}

/** Navegação lateral seguindo o protótipo; as opções continuam filtradas pelo perfil. */
export function Header({ route }: { route: Route }) {
  const { session } = useAuth()
  const navItems = NAV_ITEMS.filter((item) => canAccess(session?.role, item.feature))
  return (
    <aside className="sidebar">
      <a className="sidebar-brand" href={hrefs.home}>
        <span className="brand-mark"><img src="/assets/figma/wrench.svg" alt="" /></span>
        <span><strong>Ferragista Mundial</strong><small>Gestão da loja</small></span>
      </a>
      <p className="sidebar-caption">MENU PRINCIPAL</p>
      <nav className="side-navigation" aria-label="Principal">
        <a className="side-link" href={hrefs.home} aria-current={isCurrent(route, hrefs.home) ? 'page' : undefined}>
          <img src={`/assets/figma/${icons[hrefs.home]}`} alt="" /><span>Painel</span>
        </a>
        {navItems.map((item) => (
          <a key={item.href} className="side-link" href={item.href} aria-current={isCurrent(route, item.href) ? 'page' : undefined}>
            <img src={`/assets/figma/${icons[item.href] ?? 'package.svg'}`} alt="" /><span>{item.label}</span>
          </a>
        ))}
      </nav>
      <div className="sidebar-bottom">
        <a className="side-link" href={hrefs.settings} aria-current={isCurrent(route, hrefs.settings) ? 'page' : undefined}>
          <img src={`/assets/figma/${icons[hrefs.settings]}`} alt="" /><span>Configurações</span>
        </a>
        <div className="sidebar-profile">
          <span className="profile-avatar">{session?.email.slice(0, 1).toUpperCase() ?? 'U'}</span>
          <span className="profile-copy"><strong>{session?.email ?? 'Usuário'}</strong><small>{session ? roleLabel(session.role) : ''}</small></span>
        </div>
      </div>
    </aside>
  )
}
