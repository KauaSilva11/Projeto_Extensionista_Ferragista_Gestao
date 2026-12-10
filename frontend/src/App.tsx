import { Header } from './components/Header.tsx'
import { useAuth } from './auth/useAuth.ts'
import { useHashRoute } from './hooks/useHashRoute.ts'
import { canAccess } from './lib/permissions.ts'
import { routeFeature, type Route } from './lib/router.ts'
import { CashFlowPage } from './pages/CashFlowPage.tsx'
import { ExpensesPage } from './pages/ExpensesPage.tsx'
import { HomePage } from './pages/HomePage.tsx'
import { LoginPage } from './pages/LoginPage.tsx'
import { NewSalePage } from './pages/NewSalePage.tsx'
import { ProductsPage } from './pages/ProductsPage.tsx'
import { ReportsPage } from './pages/ReportsPage.tsx'
import { RevenuesPage } from './pages/RevenuesPage.tsx'
import { SaleDetailPage } from './pages/SaleDetailPage.tsx'
import { SalesPage } from './pages/SalesPage.tsx'
import { StockPage } from './pages/StockPage.tsx'
import { UsersPage } from './pages/UsersPage.tsx'
import { SettingsPage } from './pages/SettingsPage.tsx'
import { Alert } from './components/ui.tsx'
import { useTheme } from './theme/context.ts'
import './App.css'

function Page({ route }: { route: Route }) {
  switch (route.name) {
    case 'home':
      return <HomePage />
    case 'products':
      return <ProductsPage />
    case 'stock':
      return <StockPage />
    case 'sales':
      return <SalesPage />
    case 'newSale':
      return <NewSalePage />
    case 'saleDetail':
      return <SaleDetailPage saleId={route.saleId} />
    case 'revenues':
      return <RevenuesPage />
    case 'expenses':
      return <ExpensesPage />
    case 'cashFlow':
      return <CashFlowPage />
    case 'reports':
      return <ReportsPage />
    case 'users':
      return <UsersPage />
    case 'settings':
      return <SettingsPage />
    default:
      return <Alert kind="warning">Página não encontrada.</Alert>
  }
}

export default function App() {
  const { session, logout } = useAuth()
  const route = useHashRoute()
  const { theme, setTheme } = useTheme()

  if (!session) {
    return (
      <div className="app-shell" data-theme={theme}>
        <LoginPage />
      </div>
    )
  }

  // A interface só esconde o que o perfil não pode usar; cada serviço valida o JWT e nega (403) de verdade.
  const feature = routeFeature(route)
  const allowed = feature === null || canAccess(session.role, feature)

  return (
    <div className="app-shell" data-theme={theme}>
      <Header route={route} />
      <div className="app-main">
        <div className="topbar">
          <span className="breadcrumb">Ferragista Mundial <span aria-hidden="true">/</span> Gestão da loja</span>
          <div className="topbar-actions">
            <button
              type="button"
              className="theme-quick-toggle secondary"
              onClick={() => setTheme(theme === 'light' ? 'dark' : 'light')}
              aria-label={theme === 'light' ? 'Ativar tema escuro' : 'Ativar tema claro'}
              title={theme === 'light' ? 'Ativar tema escuro' : 'Ativar tema claro'}
            >
              <img src={`/assets/figma/${theme === 'light' ? 'moon' : 'sun'}.svg`} alt="" />
              <span>{theme === 'light' ? 'Escuro' : 'Claro'}</span>
            </button>
            <span className="topbar-user">{session.email} · {session.role === 'PROPRIETARIO' ? 'Proprietário' : 'Funcionário'}</span>
            <button type="button" className="secondary logout-button" onClick={logout}>Sair</button>
          </div>
        </div>
        <main className="content">
          {allowed ? <Page route={route} /> : <Alert kind="warning">Seu perfil não tem acesso a esta área.</Alert>}
        </main>
      </div>
    </div>
  )
}
