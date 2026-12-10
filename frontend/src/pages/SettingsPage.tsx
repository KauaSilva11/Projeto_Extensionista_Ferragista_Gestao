import { PageHeader } from '../components/ui.tsx'
import { useTheme } from '../theme/context.ts'

export function SettingsPage() {
  const { theme, setTheme } = useTheme()

  return (
    <>
      <PageHeader title="Configurações" />
      <p className="muted page-intro">Escolha como prefere visualizar o sistema neste computador.</p>
      <section className="settings-panel" aria-labelledby="appearance-title">
        <div>
          <p className="section-kicker">PREFERÊNCIA DA CONTA</p>
          <h2 id="appearance-title">Aparência</h2>
          <p className="muted">O tema escolhido é salvo neste navegador e aplicado em todas as telas.</p>
        </div>
        <div className="theme-options" role="radiogroup" aria-label="Tema do sistema">
          <button
            type="button"
            className={`theme-option ${theme === 'light' ? 'selected' : ''}`}
            role="radio"
            aria-checked={theme === 'light'}
            onClick={() => setTheme('light')}
          >
            <span className="theme-preview light-preview" aria-hidden="true"><i /><i /><i /></span>
            <span className="theme-option-label"><img src="/assets/figma/sun.svg" alt="" />Claro</span>
          </button>
          <button
            type="button"
            className={`theme-option ${theme === 'dark' ? 'selected' : ''}`}
            role="radio"
            aria-checked={theme === 'dark'}
            onClick={() => setTheme('dark')}
          >
            <span className="theme-preview dark-preview" aria-hidden="true"><i /><i /><i /></span>
            <span className="theme-option-label"><img src="/assets/figma/moon.svg" alt="" />Escuro</span>
          </button>
        </div>
      </section>
      <p className="muted theme-status" role="status">Tema {theme === 'light' ? 'claro' : 'escuro'} selecionado.</p>
    </>
  )
}
