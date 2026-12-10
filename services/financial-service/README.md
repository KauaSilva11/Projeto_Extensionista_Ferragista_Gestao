# Serviço financeiro

Responsabilidade: registro de receitas e despesas, fluxo de caixa e relatórios financeiros. Despesas entram no fluxo de caixa somente quando pagas.

Status: implementados o registro interno de receitas originadas por vendas (`POST /internal/financial/revenues`, seção 17 de `docs/arquitetura-servicos`) e o contrato REST público da seção 18: receitas manuais e consulta unificada de receitas, despesas e pagamento, fluxo de caixa e relatórios (Java 21, Spring Boot 4.2.0 e Maven). As seções 17 e 18 estão aprovadas pelo grupo.

Verificação: a seção 18 está **implementada no código**, coberta por 147 testes automatizados aprovados (`clean verify`, sem PostgreSQL) e **validada contra PostgreSQL 16 real** em uma base isolada e descartável (migrações `001` a `003`, consultas, `Idempotency-Key` com concorrência, autorização, fuso e limites de período). Resultados observados em "Validação com PostgreSQL real".

Houve uma validação manual local do registro interno de receitas, restrita ao fluxo bem-sucedido entre Sales, Product/Stock e Financial, com PostgreSQL real e JWT temporário: venda concluída, estoque e receita conferidos e dados de teste removidos. Ela não cobriu Auth, Gateway, cenários de falha nem concorrência, e não incluiu as rotas da seção 18.

- Pacote base: `br.com.ferragista.financial`
- Banco lógico: `ferragista_financeiro`

## Pré-requisitos

- JDK 21.
- PostgreSQL local em execução, com o banco `ferragista_financeiro`. Veja `infrastructure/postgres/README.md`.

## Configuração

A configuração fica em `src/main/resources/application.yml` e usa variáveis de ambiente. O arquivo `.env.example` lista os nomes. O Spring Boot não lê arquivos `.env`; defina as variáveis no terminal.

| Variável | Descrição | Padrão |
|---|---|---|
| `FINANCIAL_DB_HOST` | Host do PostgreSQL | `localhost` |
| `FINANCIAL_DB_PORT` | Porta do PostgreSQL | `5432` |
| `FINANCIAL_DB_NAME` | Banco lógico | `ferragista_financeiro` |
| `FINANCIAL_DB_USERNAME` | Usuário do banco | obrigatória |
| `FINANCIAL_DB_PASSWORD` | Senha do banco | obrigatória |
| `JWT_SECRET` | Mesma chave do Auth Service (mínimo de 32 bytes). O serviço não inicia sem ela. | obrigatória |
| `FINANCIAL_SERVER_PORT` | Porta HTTP do serviço | `8084` |

Use o usuário e a senha definidos no `.env` local de `infrastructure/postgres/`. Não versione credenciais nem a `JWT_SECRET`.

## Banco de dados

O serviço não cria o schema (`ddl-auto: none`) e não usa Flyway nem Liquibase. Aplique os scripts de `db/` em ordem crescente, no banco `ferragista_financeiro` (ver seção 13 de `docs/arquitetura-servicos`). Os scripts podem ser reexecutados. **As rotas da seção 18 dependem das tabelas criadas pelos scripts `002` e `003`.**

1. `001_create_revenues.sql`: tabela `revenues` (receitas originadas por venda; `sale_id` como chave primária, `total_amount` positivo com 2 casas e `created_at` em `timestamptz`).
2. `002_create_manual_revenues.sql`: tabela `manual_revenues` (receitas manuais), com `idempotency_key` única e os dados originais da criação (`original_*`).
3. `003_create_expenses.sql`: tabela `expenses` (despesas, estado `PENDENTE`/`PAGA`, `payment_date`), com `idempotency_key` única e os dados originais da criação (`original_*`).

Exemplo (PowerShell, na raiz do repositório; repita para cada script):

```powershell
Get-Content -Raw services\financial-service\db\001_create_revenues.sql |
  docker compose -f infrastructure/postgres/docker-compose.yml exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d ferragista_financeiro -v ON_ERROR_STOP=1'
```

## Autenticação

- `/internal/**` e `/api/**` exigem `Authorization: Bearer <token>` com JWT HS256 emitido pelo Auth Service (mesma `JWT_SECRET`; claims `sub` e `role`). Sem token, token inválido, adulterado ou expirado: `401 UNAUTHORIZED`.
- Receitas, despesas e o registro interno aceitam `PROPRIETARIO` e `FUNCIONARIO`.
- Fluxo de caixa e relatórios aceitam somente `PROPRIETARIO`; `FUNCIONARIO` recebe `403 FORBIDDEN`. A ordem é autenticação (`401`), perfil (`403`), validação (`400`) e, por fim, regras do recurso (`404`, `409`).
- `/internal/**` não é exposto pelo Gateway; o Sales encaminha o JWT original do usuário. `/api/v1/financial/**` é roteado pelo Gateway.

## Endpoints públicos (seção 18)

Corpos JSON, erros no formato comum (`timestamp`, `status`, `code`, `message`, `path`), sem stack trace nem detalhes internos.

| Rota | Perfis | Resposta |
|---|---|---|
| `POST /api/v1/financial/revenues` | proprietário, funcionário | Receita manual; exige `Idempotency-Key`. `201` na primeira solicitação; `200` no reenvio idêntico. |
| `GET /api/v1/financial/revenues` | proprietário, funcionário | Página com receitas manuais e originadas por venda. |
| `GET /api/v1/financial/revenues/{revenueId}` | proprietário, funcionário | `200` com receita de qualquer origem; `404 REVENUE_NOT_FOUND`. |
| `PUT /api/v1/financial/revenues/{revenueId}` | proprietário, funcionário | `200`; somente receita manual. |
| `DELETE /api/v1/financial/revenues/{revenueId}` | proprietário, funcionário | `204`; somente receita manual. Remoção física. |
| `POST /api/v1/financial/expenses` | proprietário, funcionário | Despesa `PENDENTE`; exige `Idempotency-Key`. `201`/`200`. |
| `GET /api/v1/financial/expenses` | proprietário, funcionário | Página de despesas. |
| `GET /api/v1/financial/expenses/{expenseId}` | proprietário, funcionário | `200` ou `404 EXPENSE_NOT_FOUND`. |
| `PUT /api/v1/financial/expenses/{expenseId}` | proprietário, funcionário | `200`; também para despesa paga; não altera estado nem pagamento. |
| `DELETE /api/v1/financial/expenses/{expenseId}` | proprietário, funcionário | `204`; também para despesa paga. Remoção física. |
| `POST /api/v1/financial/expenses/{expenseId}/payment` | proprietário, funcionário | `200` com a despesa `PAGA`. |
| `GET /api/v1/financial/cash-flow?startDate=AAAA-MM-DD&endDate=AAAA-MM-DD` | somente proprietário | `200` com `entradas`, `despesasPagas` e `saldo`. |
| `GET /api/v1/financial/reports?startDate=AAAA-MM-DD&endDate=AAAA-MM-DD&groupBy=DAY\|MONTH` | somente proprietário | `200` com `periodos` e `totais`. |

### Corpos e representações

Receita manual e despesa (criação e `PUT`): `{ "descricao": "Conta de energia", "valor": 320.50, "data": "2026-12-05" }`.

Receita (resposta): `revenueId`, `origem` (`MANUAL` ou `VENDA`), `saleId` (somente `VENDA`), `descricao` (`null` em `VENDA`), `valor`, `data` e `createdAt` (UTC). Em receita de venda, `revenueId` é igual ao `saleId`.

Despesa (resposta): `expenseId`, `descricao`, `valor`, `data`, `estado` (`PENDENTE` ou `PAGA`), `dataPagamento` (`null` enquanto pendente) e `createdAt` (UTC).

Pagamento: `{ "dataPagamento": "2026-12-07" }`. Repetir com a mesma data retorna `200` sem alterar a despesa; com data diferente, `409 EXPENSE_ALREADY_PAID`. A data de pagamento pode ser anterior à data da despesa. Não há rota para desfazer o pagamento.

Listas (`GET /revenues` e `GET /expenses`): `page` (inteiro >= 0, padrão `0`, base zero) e `size` (1 a 100, padrão `20`); resposta `{ "content", "page", "size", "totalElements", "totalPages" }`, ordenada por `data` decrescente (desempate por `createdAt` e identificador decrescentes). Valores fora da regra ou não numéricos: `400 VALIDATION_ERROR`. Não há filtros.

### Validações

- `valor`: obrigatório, positivo, no máximo 2 casas decimais e 10 dígitos inteiros (máximo `9.999.999.999,99`). `60` e `60.00` são o mesmo valor.
- `descricao`: obrigatória, não pode ficar em branco depois de remover espaços das pontas, até 255 caracteres (a descrição é gravada sem os espaços das pontas).
- Datas (`data`, `dataPagamento`, `startDate`, `endDate`): `AAAA-MM-DD`, existentes no calendário (`2026-02-30` é inválida); qualquer data válida, passada ou futura. `startDate` não pode ser posterior a `endDate`; `groupBy` deve ser `DAY` ou `MONTH` (maiúsculas).
- Campos não documentados no corpo são ignorados; o cliente não define `estado`, `dataPagamento` (fora do pagamento), `origem`, `saleId` nem `createdAt`.
- Violações: `400 VALIDATION_ERROR`.

### Receitas originadas por venda

São somente leitura na API pública: `PUT` e `DELETE` retornam `409 REVENUE_READ_ONLY` e não alteram nada. Continuam sendo registradas apenas pela rota interna idempotente (seção 17). Ficam em tabela própria, separada das receitas manuais. `createdAt` é o instante da primeira gravação em UTC; a `data` usada na lista, no fluxo de caixa e nos relatórios é a data desse instante convertida para `America/Sao_Paulo`.

### `Idempotency-Key`

Cabeçalho obrigatório (UUID) nos dois `POST` de criação (receita manual e despesa); ausente ou inválido: `400 VALIDATION_ERROR`.

- Primeira solicitação com a chave: cria o lançamento e retorna `201`.
- Reenvio com a mesma chave e os mesmos dados originais da criação (descrição sem espaços nas pontas, valor comparado como número e data): `200` com a representação **atual** do lançamento, mesmo que ele tenha sido editado ou, no caso de despesa, paga depois. Nada é criado.
- Mesma chave com dados diferentes dos originais: `409 IDEMPOTENCY_KEY_CONFLICT`; nada é criado nem alterado.
- A chave fica gravada no próprio lançamento, junto com os dados originais da criação (colunas `idempotency_key` e `original_*`), e é única dentro do tipo de operação (receita manual ou despesa), por restrição única do banco. A criação do lançamento e a gravação da chave são o mesmo `INSERT` (atômico). A aplicação não faz checagem prévia: tenta inserir e, se o banco recusar por violação de unicidade, busca o lançamento pela chave e compara com os dados originais. Com solicitações concorrentes e a mesma chave, resulta um único lançamento; uma cria (`201`) e as demais recebem `200` (mesmos dados) ou `409 IDEMPOTENCY_KEY_CONFLICT` (dados diferentes).
- Ao remover fisicamente o lançamento (`DELETE`), a chave é liberada e pode ser reutilizada. Não há retenção separada de chaves nem tabela de auditoria no MVP.
- Chaves de receita e de despesa são independentes: o mesmo UUID pode ser usado uma vez em cada operação.

### Fluxo de caixa e relatórios

- Entradas: receitas manuais pela `data` e receitas de venda pela data em `America/Sao_Paulo`. Saídas: somente despesas `PAGA`, pela `dataPagamento`; despesas `PENDENTE` nunca entram. Período inclusivo nas duas pontas. `saldo` é `entradas - despesasPagas` e pode ser negativo; período sem movimento retorna zeros.
- Relatórios: `periodos` agrupa por dia (`AAAA-MM-DD`) ou mês (`AAAA-MM`), só períodos com movimentação, em ordem crescente; em `MONTH`, meses parciais nas pontas somam apenas os dias dentro do período pedido. `totais` é igual ao fluxo de caixa do mesmo intervalo.
- Os valores refletem o estado atual dos registros, inclusive alterações retroativas (editar ou remover uma despesa paga muda períodos passados). O MVP não mantém trilha de auditoria.
- Os totais são calculados em memória a partir de consultas por período (valor e data dos lançamentos); não há limite de tamanho de período.

## Registro interno de receita de venda (seção 17)

### `POST /internal/financial/revenues`

Corpo:

```json
{ "saleId": "uuid-da-venda", "valorTotal": 60.00 }
```

- `saleId`: UUID obrigatório.
- `valorTotal`: obrigatório, maior que zero, com no máximo 2 casas decimais e 10 dígitos inteiros.
- O cliente não envia data. `createdAt` é gravado em UTC pelo banco na primeira gravação.

| Situação | Status | Corpo |
|---|---|---|
| Primeira gravação | `201` | `saleId`, `valorTotal` (2 casas) e `createdAt` (ISO 8601, UTC) |
| Mesmo `saleId` e mesmo valor | `200` | a receita já existente (mesmo `createdAt`), sem duplicar |
| Mesmo `saleId` com valor diferente | `409` | erro `SALE_ID_CONFLICT`; a receita existente não é alterada |
| Corpo ilegível, `saleId` inválido ou `valorTotal` ausente, não positivo ou com mais de 2 casas | `400` | erro `VALIDATION_ERROR` |
| Token ausente, inválido ou expirado | `401` | erro `UNAUTHORIZED` |
| Erro inesperado | `500` | erro `INTERNAL_ERROR` |

A unicidade por `saleId` é garantida pela chave primária. A gravação usa `INSERT ... ON CONFLICT (sale_id) DO NOTHING` e, em seguida, relê a receita: não há checagem prévia no Java. Em chamadas concorrentes com o mesmo `saleId`, apenas uma insere; as demais recebem a receita gravada (`200`) ou `409` se o valor divergir.

Enquanto o Financial não documentar códigos de erro adicionais nem garantias de cada resposta de erro, o Sales trata qualquer resposta não-`2xx`, inclusive `409 SALE_ID_CONFLICT`, como não confirmada e mantém a venda em `PENDENTE_RECONCILIACAO`, sem compensar o estoque. Isso é uma decisão local do Sales (seção 16.2), distinta do contrato desta rota (seção 17).

## Validação com PostgreSQL real

Executada em 2026-12-08, sem alterar código nem SQL do serviço. Ambiente: PostgreSQL 16.15 (imagem `postgres:16`) em um contêiner Docker descartável, criado só para esta validação, com credenciais aleatórias, ligado apenas a `127.0.0.1` em porta própria e com o banco `ferragista_financeiro_validacao_test`. O PostgreSQL do projeto (`ferragista-postgres`, porta `5432`) e seus bancos não foram usados nem alterados. O Financial rodou a partir do JAR gerado por `clean verify`, em porta própria, e foi exercitado por HTTP real, com JWT HS256 gerados localmente com uma chave aleatória. Depois da validação, o contêiner, o volume, o processo e os arquivos temporários foram removidos.

Resultados observados:

- **Migrações:** os scripts `001`, `002` e `003` aplicaram sem erro em banco vazio e foram reaplicados sem erro (idempotentes). Tabelas, índices e restrições foram criados como definidos. No banco, `INSERT`s diretos foram rejeitados para valor zero, descrição em branco, `PAGA` sem `payment_date`, `PENDENTE` com `payment_date`, status inválido, valor acima de `NUMERIC(12,2)` e `idempotency_key` duplicada (`uq_expenses_idempotency_key`).
- **Aplicação:** o serviço iniciou com `ddl-auto: none` e o schema criado pelos scripts. Nenhuma resposta `500` e nenhuma mensagem `Erro inesperado` nos logs durante toda a validação.
- **Autorização:** sem token, token inválido, expirado ou com assinatura errada: `401`. Funcionário: `200` em receitas e despesas e `403 FORBIDDEN` em fluxo de caixa e relatórios (inclusive sem parâmetros, o perfil é checado antes da validação). Proprietário: `200` em tudo. A rota interna sem token: `401`.
- **Receita manual e despesas:** criação, consulta, edição, remoção física, pagamento (inclusive com data anterior à data da despesa), edição e remoção de despesa paga, e as validações de valor, descrição, datas, paginação e cabeçalho, com `400` e sem gravar nada. Valor máximo `9999999999.99` gravado e devolvido com 2 casas.
- **`Idempotency-Key`:** reenvio com os mesmos dados originais: `200` com o mesmo registro (formatação diferente de descrição e valor não conta como diferença); reenvio depois de edição (e de pagamento, na despesa): `200` com a representação atual; dados diferentes (descrição, valor ou data) ou os dados já editados: `409 IDEMPOTENCY_KEY_CONFLICT` sem alterar o registro; a mesma chave em outro tipo de operação: `201`; depois do `DELETE`, a chave foi liberada e reutilizada com dados diferentes (`201`, novo id).
- **Concorrência (24 solicitações simultâneas por cenário):** mesma chave e mesmos dados: exatamente um `201` e 23 `200`, mesmo identificador, uma linha no banco. Mesma chave e dados diferentes: um `201` e 23 `409 IDEMPOTENCY_KEY_CONFLICT`, uma linha, com `original_amount` igual ao do vencedor. Chaves distintas: 24 `201` e 24 linhas. Resultado igual para receita manual e para despesa. Os perdedores da corrida geram avisos `WARN` do Hibernate com `SQLState 23505` (violação de unicidade), esperados e tratados como `200` ou `409`.
- **Pagamento, edição e remoção concorrentes:** 16 pagamentos simultâneos com a mesma data: todos `200`; com datas diferentes: um `200` e 15 `409 EXPENSE_ALREADY_PAID`, e a `payment_date` no banco é a do vencedor; 10 `PUT` e 10 `DELETE` simultâneos: exatamente um `204` e nenhum `5xx`; 10 `PUT` e 10 pagamentos simultâneos: todos `200` e a despesa terminou `PAGA` com a data de pagamento (a edição não desfez o pagamento).
- **Fuso e limites:** receitas de venda com `created_at` em `2026-12-01T02:59:59Z` e `2026-12-01T03:00:00Z`, `2027-01-01T02:59:59Z` e `2027-01-01T03:00:00Z` tiveram `data` `2026-11-30`, `2026-12-01`, `2026-12-31` e `2027-01-01` (`America/Sao_Paulo`), com `createdAt` preservado em UTC. Fluxo de caixa e relatórios respeitaram o período inclusivo nas duas pontas, contaram despesas somente `PAGA` pela data de pagamento, excluíram despesa pendente e despesa paga fora do período e deram os valores esperados (entradas, despesas pagas e saldo, inclusive saldo negativo e período sem movimento). Relatórios `DAY` e `MONTH` (inclusive meses parciais nas pontas) trouxeram só períodos com movimento, em ordem crescente, com totais iguais ao fluxo de caixa. Editar o valor ou remover uma despesa paga alterou o caixa do período passado. Todos esses resultados se repetiram com a JVM em `America/Sao_Paulo` e em `Asia/Tokyo`.
- **Lista unificada de receitas:** 5 receitas manuais e 5 de venda: a ordem (data decrescente, depois `createdAt` decrescente) entre as duas tabelas coincidiu com a esperada, a paginação de 3 em 3 (`3,3,3,1,0` itens) reproduziu a lista completa sem duplicados, `totalElements` e `totalPages` corretos. `PUT` e `DELETE` em receita de venda: `409 REVENUE_READ_ONLY`, registro inalterado. Rota interna da seção 17: `201`, `200` no reenvio idêntico e `409 SALE_ID_CONFLICT`.

Defeitos encontrados no Financial: nenhum; não houve correção de código. Os poucos `FAIL` das primeiras execuções vieram de erros nos próprios scripts de teste (variável com nome repetido e `$REV?page` interpretado como nome de variável no PowerShell) e foram corrigidos e repetidos.

Não coberto por esta validação: Auth e Gateway reais, a integração do Sales com as novas rotas, mais de uma instância do Financial em paralelo, volume grande de dados e medição de desempenho.

## Limitações e pendências

- **Cobertura da validação com PostgreSQL:** não há teste de integração automatizado com PostgreSQL (exigiria aprovação de uma dependência como Testcontainers). Os 147 testes automatizados usam repositórios em memória. A validação com PostgreSQL real acima foi manual, em uma instância do serviço, e não cobre os itens listados como "Não coberto".
- **Consistência da lista unificada de receitas:** `GET /api/v1/financial/revenues` consulta e pagina as duas fontes (receitas manuais e receitas de venda) separadamente, cada uma em sua própria consulta, e só depois mescla os resultados em memória. As contagens e as páginas são lidas em momentos distintos; se houver criações ou remoções concorrentes entre essas consultas, o conteúdo da página e o `totalElements` podem ficar momentaneamente inconsistentes entre si. É uma limitação de consistência da listagem, não uma divergência dos valores persistidos: os registros e seus valores no banco não são afetados, e uma nova consulta devolve o estado atual.
- **Desempenho da agregação em memória:** a lista unificada lê as primeiras `page*size + size` linhas de cada tabela, então páginas muito profundas custam mais. O fluxo de caixa e os relatórios agregam em memória. Adequado ao volume do MVP; consultas agregadas no banco são uma evolução possível.
- Pontos que o contrato (seção 18.7) deixa sem definição: filtros e ordenações adicionais nas listagens, tamanho máximo do período, relatórios além de totais e estorno de pagamento.
- Definir com o Sales os códigos de erro adicionais e as garantias de cada resposta de erro do registro de receita.
- A restrição de `/internal/**` à rede interna depende da implantação, ainda não configurada. Até lá, a única proteção da rota é o JWT.

## Compilar e testar

Na pasta `services/financial-service`:

```powershell
.\mvnw.cmd clean verify
```

Os testes não precisam do PostgreSQL em execução. Se o Maven Wrapper falhar ao iniciar no PowerShell, execute-o por `cmd.exe /c "mvnw.cmd clean verify"` e confira que o `JAVA_HOME` aponta para um JDK 21.

## Iniciar

Aplique os scripts de `db/` (ver "Banco de dados") e execute:

```powershell
$env:FINANCIAL_DB_USERNAME = "<usuario>"
$env:FINANCIAL_DB_PASSWORD = "<senha>"
$env:JWT_SECRET = "<a mesma chave do auth-service>"
.\mvnw.cmd spring-boot:run
```

O serviço escuta na porta `8084`, a mesma usada pelo API Gateway como destino padrão das rotas `/api/v1/financial/**`.
