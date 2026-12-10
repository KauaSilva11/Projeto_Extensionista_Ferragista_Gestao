# Frontend — Ferragista Mundial

Interface web do MVP (React 19, TypeScript e Vite). Todas as chamadas do navegador usam uma base de API configurável e passam pelo **API Gateway**; o frontend nunca chama os microserviços nem as rotas `/internal/**`.

Contratos usados: `docs/arquitetura-servicos`, seções 6, 11, 12, 15, 16, 17 e 18 (seção 17 é só do Sales ao Financial e não é chamada pelo navegador).

## Fluxos implementados

| Tela | Perfis | O que faz | API (via Gateway) |
|---|---|---|---|
| Entrar / Primeiro acesso | todos | Login com e-mail e senha. “Primeiro acesso” cadastra o proprietário e entra (só funciona enquanto não existe nenhum usuário). | `POST /api/v1/auth/login`, `POST /api/v1/auth/register` |
| Usuários | proprietário | Cadastra funcionários, lista contas ativas, edita nome/e-mail e remove acesso (inativa a conta). | `POST /api/v1/auth/register`, `GET /api/v1/auth/users`, `PUT /api/v1/auth/users/{id}`, `DELETE /api/v1/auth/users/{id}` |
| Produtos | ambos | Lista com busca, cadastra, edita (nome e preço) e remove. | `GET/POST /api/v1/products`, `PUT/DELETE /api/v1/products/{id}` |
| Estoque | ambos | Lista e define a quantidade disponível. | `GET /api/v1/stock`, `PUT /api/v1/stock/{productId}` |
| Nova venda | ambos | Escolhe produtos e quantidades (sem preço); mostra total, itens e erros (estoque insuficiente com os itens, produto inexistente, resultado não confirmado com `saleId` e estado). | `POST /api/v1/sales` |
| Vendas | ambos | Lista paginada (mais recentes primeiro) e detalhe. Preço e total em branco enquanto a baixa não foi confirmada. | `GET /api/v1/sales`, `GET /api/v1/sales/{saleId}` |
| Receitas | ambos | Lista unificada (manuais e de venda), cria, edita e remove receitas manuais. Uma receita de venda abre o detalhe da venda e seus itens; permanece somente leitura. | `GET/POST /api/v1/financial/revenues`, `PUT/DELETE /api/v1/financial/revenues/{id}`, `GET /api/v1/sales/{saleId}` |
| Despesas | ambos | Lista, cria (nasce pendente), edita, remove e registra pagamento. | `GET/POST /api/v1/financial/expenses`, `PUT/DELETE /api/v1/financial/expenses/{id}`, `POST /api/v1/financial/expenses/{id}/payment` |
| Fluxo de caixa | proprietário | Entradas, despesas pagas e saldo de um período inclusivo. | `GET /api/v1/financial/cash-flow` |
| Relatórios | proprietário | Totais por dia ou mês, mais totais gerais. | `GET /api/v1/financial/reports` |

Perfis: a interface **só esconde** o que o perfil não usa (funcionário não vê Fluxo de caixa, Relatórios nem Usuários). A autorização real é dos serviços, que validam o JWT e respondem `403`; o frontend mostra a mensagem de permissão se isso ocorrer.

### Comportamentos importantes

- **Sessão:** o token JWT fica no `sessionStorage` (some ao fechar a aba). O frontend lê `sub`, `email`, `role` e `exp` do token só para mostrar o usuário e esconder opções; não verifica a assinatura. A sessão termina no vencimento do token ou quando uma rota autenticada responde `401`; não há renovação de token.
- **`Idempotency-Key`:** receita manual e despesa enviam um UUID por formulário. A mesma chave é reutilizada enquanto o resultado da criação for desconhecido (falha de rede ou erro 5xx), para repetir o envio sem duplicar; muda depois de sucesso ou de resposta 4xx.
- **Venda:** o `POST /api/v1/sales` não tem chave de idempotência e a tela não repete a venda sozinha. Se a conexão cair ou o resultado não for confirmado (`PENDENTE_RECONCILIACAO`), a tela orienta a conferir a lista de vendas e informar o código da venda à equipe, pois a reconciliação é manual.
- **Valores:** o usuário digita `45,90` ou `45.90` (positivo, até 2 casas, máximo `9.999.999.999,99`); datas seguem `AAAA-MM-DD`. Valores não confirmados aparecem como “—”, nunca estimados.

## Aparência e navegação

- A interface segue como referência visual o protótipo do Figma, adaptado aos campos e operações já disponíveis no MVP.
- O usuário pode alternar entre tema claro e escuro pela barra superior ou em Configurações; a preferência fica salva no navegador.
- Os campos de senha oferecem controle para mostrar ou ocultar o conteúdo.
- O painel inicial apresenta atalhos descritivos para as áreas permitidas pelo perfil. Ele não exibe indicadores financeiros inventados; os dados permanecem nas telas de fluxo de caixa e relatórios.
- A navegação, os cartões e as ações têm transições discretas e respeitam a preferência do sistema por movimento reduzido.

## Configuração

| Variável (arquivo `.env`, não versionado) | Descrição | Padrão |
|---|---|---|
| `VITE_API_BASE_URL` | Base das chamadas de API. Vazia = mesma origem (as chamadas vão para `/api/...` e o servidor do Vite repassa ao Gateway). | vazia |
| `VITE_GATEWAY_URL` | Destino do proxy `/api` do servidor de desenvolvimento (`npm run dev` e `npm run preview`). | `http://localhost:8080` |

`.env.example` lista as variáveis sem valores reais. Não versione `.env`.

**CORS:** o API Gateway ainda não configura CORS (confirmado: um preflight direto ao Gateway volta sem `Access-Control-Allow-Origin`). Por isso, em desenvolvimento o navegador fala com a origem do Vite e o proxy `/api` repassa ao Gateway. Definir `VITE_API_BASE_URL` com a URL do Gateway só funciona depois que o Gateway tiver CORS, ou se frontend e Gateway ficarem na mesma origem (proxy reverso na implantação). Isso é pendência de implantação, fora deste passo.

## Executar

Pré-requisitos: Node.js (verificado com v26) e os serviços em execução: Gateway em `http://localhost:8080`, Auth, Product/Stock, Sales e Financial nas portas padrão (seção 11), todos com a mesma `JWT_SECRET`.

No PowerShell com execução de scripts desabilitada, use `cmd /c` antes dos comandos do npm.

```powershell
cd frontend
npm ci
npm run dev        # http://localhost:5173
```

Na primeira vez, abra “Primeiro acesso” para cadastrar o proprietário (enquanto não existir usuário).

## Verificar

```powershell
npm run lint       # oxlint
npm test           # testes (node --test) da lógica: API, sessão, validações, rotas e permissões
npm run build      # tsc -b && vite build
```

Os testes usam o executor nativo do Node (`node --test`) sobre arquivos `*.test.ts`, sem dependência nova (o `tsconfig` já exige sintaxe apagável). Cobrem: cliente HTTP (base configurável, token, `Idempotency-Key`, erros, `401`, falha de rede), caminhos e corpos de cada API (sempre `/api/v1/...`, nunca `/internal`), leitura e expiração da sessão, permissões por perfil, rotas, valores, datas, quantidades, validações de venda, receita, despesa e cadastro, política da chave de idempotência e mensagens de erro.

**Não há** testes automatizados de componentes, renderização nem ponta a ponta no navegador (isso exigiria dependências novas, como `jsdom`/Testing Library ou Playwright, que não foram adicionadas). O responsável abriu e revisou visualmente a interface no navegador; o percurso funcional de todos os fluxos pelo Auth e Gateway continua pendente no passo 4 do plano. O código também é verificado por tipos (`tsc`), lint e build.

## Estrutura

- `src/api/`: cliente HTTP (`http.ts`), tipos dos contratos, funções por serviço (`endpoints.ts`) e contexto.
- `src/auth/`: leitura e armazenamento do token, contexto de sessão.
- `src/lib/`: regras puras e testáveis (valores, datas, permissões, rotas, validações, erros, política de `Idempotency-Key`).
- `src/pages/` e `src/components/`: telas e componentes.
- `src/AppProviders.tsx`: cria o cliente HTTP (único ponto de saída para o Gateway) e mantém a sessão.

## Lacunas conhecidas

- Gateway sem CORS (ver acima): em produção, frontend e Gateway precisam compartilhar a origem ou o Gateway precisa liberar a origem do frontend.
- Remover acesso inativa o funcionário e impede novos logins. Tokens já emitidos continuam válidos nos serviços até expirarem (padrão de 60 minutos). A tela não altera senhas nem perfis.
- O frontend não mostra o catálogo de produtos removidos: em vendas antigas, um produto removido aparece pelo identificador.
- Não há rota para consultar ou tratar vendas em `PENDENTE_RECONCILIACAO`; a reconciliação é manual, fora da interface.
- Fluxos de negócio ainda não percorridos de ponta a ponta no navegador real; não há testes automatizados de componentes ou E2E.
