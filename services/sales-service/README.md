# Serviço de vendas

Responsabilidade: registro de vendas e coordenação do fluxo de venda com os serviços de estoque e financeiro.

Status: implementados `POST /api/v1/sales`, `GET /api/v1/sales` e `GET /api/v1/sales/{saleId}` (Java 21, Spring Boot 4.2.0 e Maven). O contrato do registro de receita no Financial (seção 17 de `docs/arquitetura-servicos`) está aprovado pelo grupo. Os contratos de consulta (seção 16.1), o tratamento conservador do Sales diante de respostas financeiras não confirmadas (seção 16.2) e o contrato com o Product/Stock (seção 15) são decisões locais ainda não aprovadas pelo grupo.

Houve uma validação manual local, restrita ao fluxo bem-sucedido entre Sales, Product/Stock e Financial, com PostgreSQL real e JWT temporário: venda concluída, estoque e receita conferidos e dados de teste removidos. Ela não cobriu Auth, Gateway, cenários de falha nem concorrência.

- Pacote base: `br.com.ferragista.sales`
- Banco lógico: `ferragista_vendas`

## Pré-requisitos

- JDK 21.
- PostgreSQL local em execução, com o banco `ferragista_vendas`. Veja `infrastructure/postgres/README.md`.
- Product/Stock e Financial acessíveis nas URLs configuradas (para executar o fluxo completo).

## Configuração

A configuração fica em `src/main/resources/application.yml` e usa variáveis de ambiente. O arquivo `.env.example` lista os nomes. O Spring Boot não lê arquivos `.env`; defina as variáveis no terminal.

| Variável | Descrição | Padrão |
|---|---|---|
| `SALES_DB_HOST` | Host do PostgreSQL | `localhost` |
| `SALES_DB_PORT` | Porta do PostgreSQL | `5432` |
| `SALES_DB_NAME` | Banco lógico | `ferragista_vendas` |
| `SALES_DB_USERNAME` | Usuário do banco | obrigatória |
| `SALES_DB_PASSWORD` | Senha do banco | obrigatória |
| `JWT_SECRET` | Mesma chave do Auth Service (mínimo de 32 bytes). O serviço não inicia sem ela. | obrigatória |
| `PRODUCT_STOCK_SERVICE_URL` | URL base do Product/Stock | `http://localhost:8082` |
| `FINANCIAL_SERVICE_URL` | URL base do Financial | `http://localhost:8084` |
| `INTERNAL_CALL_CONNECT_TIMEOUT_MS` | Timeout de conexão das chamadas internas | `2000` |
| `INTERNAL_CALL_READ_TIMEOUT_MS` | Timeout de leitura das chamadas internas | `5000` |
| `SALES_SERVER_PORT` | Porta HTTP do serviço | `8083` |

Use o usuário e a senha definidos no `.env` local de `infrastructure/postgres/`. Não versione credenciais.

## Banco de dados

O serviço não cria o schema (`ddl-auto: none`) e não usa Flyway nem Liquibase. Aplique os scripts de `db/` em ordem, no banco `ferragista_vendas` (ver seção 13 de `docs/arquitetura-servicos`). Os scripts podem ser reexecutados.

1. `001_create_sales.sql`: tabelas `sales` (estado, total, motivo do estado) e `sale_items` (produto, quantidade e preço histórico).

Exemplo (PowerShell, na raiz do repositório):

```powershell
Get-Content -Raw services\sales-service\db\001_create_sales.sql |
  docker compose -f infrastructure/postgres/docker-compose.yml exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d ferragista_vendas -v ON_ERROR_STOP=1'
```

Estados: `PENDENTE`, `CONCLUIDA`, `CANCELADA`, `REJEITADA` e `PENDENTE_RECONCILIACAO`. A coluna `status_reason` guarda o motivo do último estado (`INSUFFICIENT_STOCK`, `PRODUCT_NOT_FOUND`, `STOCK_UNCONFIRMED`, `REVENUE_FAILED`, `REVENUE_UNCONFIRMED`, `COMPENSATION_FAILED`, `INTERNAL_FAILURE`) e ajuda a reconciliação manual. `sale_items.unit_price` e `sales.total_amount` ficam nulos até o estoque confirmar a baixa.

Para localizar vendas que exigem verificação manual:

```sql
SELECT id, status_reason, total_amount, created_at FROM sales WHERE status = 'PENDENTE_RECONCILIACAO';
```

## Autenticação

`/api/**` exige `Authorization: Bearer <token>` com JWT HS256 emitido pelo Auth Service (mesma `JWT_SECRET`; claims `sub` e `role`). Sem token, token inválido ou expirado: `401`. Proprietário e funcionário podem vender e consultar vendas, então não há `403` neste serviço. O cabeçalho `Authorization` original é encaminhado às chamadas internas; não existe token de serviço.

## Endpoints

### `POST /api/v1/sales`

Corpo (o cliente não informa preço):

```json
{ "itens": [ { "produtoId": "uuid-do-produto", "quantidade": 2 } ] }
```

Validações (`400 VALIDATION_ERROR`): corpo JSON válido, `itens` não vazia, `produtoId` UUID válido, `quantidade` inteira de 1 a 999999999 (valores fracionários, como `1.5` ou `2.0`, são rejeitados) e nenhum `produtoId` repetido. O total calculado também é validado depois da baixa: acima de `9.999.999.999,99` a venda é cancelada com compensação (`400 VALIDATION_ERROR` com `saleId` e `estado` `CANCELADA`) ou, se a compensação não for confirmada, fica `PENDENTE_RECONCILIACAO` (`503`); ver "Fluxo da venda".

| Situação | Status | Corpo |
|---|---|---|
| Venda concluída | `201` | `saleId`, `estado` (`CONCLUIDA`), `itens` (`produtoId`, `quantidade`, `precoUnitario`), `valorTotal` |
| Dados inválidos | `400` | erro comum, `code` `VALIDATION_ERROR` |
| Sem autenticação | `401` | erro comum, `code` `UNAUTHORIZED` |
| Estoque insuficiente | `409` | `code` `INSUFFICIENT_STOCK`, `saleId`, `detalhes`; venda `REJEITADA` |
| Produto inexistente | `404` | `code` `PRODUCT_NOT_FOUND`, `saleId`; venda `REJEITADA` |
| Estoque sem confirmação | `503` | `code` `STOCK_RESULT_UNCONFIRMED`, `saleId`, `estado` `PENDENTE_RECONCILIACAO` |
| Financial inacessível (conexão recusada antes de qualquer comunicação HTTP), estoque restaurado | `503` | `code` `REVENUE_REGISTRATION_FAILED`, `saleId`, `estado` `CANCELADA` |
| Conexão recusada e compensação não confirmada | `503` | `code` `COMPENSATION_FAILED`, `saleId`, `estado` `PENDENTE_RECONCILIACAO` |
| Receita não confirmada (qualquer resposta 4xx ou 5xx, timeout ou entrega incerta) | `503` | `code` `REVENUE_UNCONFIRMED`, `saleId`, `estado` `PENDENTE_RECONCILIACAO` |
| Total acima de `9.999.999.999,99`, estoque restaurado | `400` | `code` `VALIDATION_ERROR`, `saleId`, `estado` `CANCELADA` |
| Total acima do limite, compensação não confirmada | `503` | `code` `COMPENSATION_FAILED`, `saleId`, `estado` `PENDENTE_RECONCILIACAO` |
| Falha interna após a venda ser gravada | `503` | `code` `SALE_STATE_UNCONFIRMED`, `saleId`, `estado` `PENDENTE_RECONCILIACAO` |

Os erros usam o formato comum (`timestamp`, `status`, `code`, `message`, `path`) e, quando se aplicam, `saleId`, `estado` e `detalhes`. Os `code` `503` acima são definidos por este serviço e ainda não constam nos documentos compartilhados.

### `GET /api/v1/sales`

Lista vendas com paginação baseada em zero, ordenadas por `createdAt` decrescente (desempate por `id` decrescente).

| Parâmetro | Padrão | Regra |
|---|---|---|
| `page` | `0` | inteiro maior ou igual a 0 |
| `size` | `20` | inteiro de 1 a 100 |

Valor fora da regra ou não numérico: `400 VALIDATION_ERROR`. Resposta `200`: `content` (vendas), `page`, `size`, `totalElements` e `totalPages`. Não há filtros por período, produto ou estado.

### `GET /api/v1/sales/{saleId}`

Retorna uma venda ou `404` com `code` `SALE_NOT_FOUND`. `saleId` que não é UUID: `400 VALIDATION_ERROR`.

Cada venda traz `saleId`, `estado`, `createdAt` (ISO 8601, UTC), `itens` (`produtoId`, `quantidade`, `precoUnitario`, ordenados por `produtoId`) e `valorTotal`. Preços e total são os valores históricos gravados depois da confirmação da baixa; enquanto ela não foi confirmada (por exemplo `REJEITADA` ou `PENDENTE_RECONCILIACAO` por falta de confirmação do estoque), `precoUnitario` e `valorTotal` vêm `null` e nunca são estimados. As duas consultas aceitam proprietário e funcionário.

## Fluxo da venda

1. Valida o pedido, gera o `saleId` e grava a venda como `PENDENTE` com os itens (sem preços).
2. `POST /internal/stock/sales` com `saleId` e a lista completa, sem preço. Os itens da resposta são associados ao pedido por `produtoId`, sem depender da ordem. Uma resposta que não bate com o pedido (item faltando, quantidade ou `saleId` diferente, preço ausente, não positivo ou com mais de 2 casas) é tratada como resultado sem confirmação.
3. Com a baixa confirmada, grava os preços históricos e o total (`BigDecimal`).
4. `POST /internal/financial/revenues` com `saleId` e `valorTotal`. Só ocorre depois da baixa confirmada.
5. Receita confirmada: `CONCLUIDA` e `201`.

Tratamento de falhas:

- **Estoque insuficiente (`409`) ou produto inexistente (`404`)**: venda `REJEITADA`, nada foi baixado, sem chamada ao financeiro e sem compensação.
- **Estoque sem confirmação** (timeout, erro de comunicação, `5xx`, `409 CONCURRENT_OPERATION`): venda `PENDENTE_RECONCILIACAO` e uma única nova tentativa com o mesmo `saleId` e os mesmos itens. Se continuar sem confirmação, as tentativas param e a venda aguarda reconciliação manual. Respostas que uma repetição não mudaria (`400`, `401`, `SALE_ID_CONFLICT` e semelhantes) não são repetidas.
- **Receita não confirmada** (qualquer resposta `4xx` ou `5xx`, timeout ou falha de comunicação com entrega incerta): o contrato da seção 17 define as respostas do registro de receita, mas o Financial ainda não documenta códigos de erro adicionais nem garantias de que uma resposta de erro significa que a receita não foi registrada (um `409 SALE_ID_CONFLICT`, por exemplo, indica receita já existente para o `saleId`). Por decisão local (seção 16.2), nenhuma resposta de erro prova a ausência de receita. A venda fica `PENDENTE_RECONCILIACAO`, a resposta é `503` com `saleId` e `estado`, e não há compensação.
- **Conexão recusada antes de qualquer comunicação HTTP**: a requisição não chegou ao Financial, então é falha definitiva. Sales solicita `POST /internal/stock/sales/{saleId}/compensation` (sem corpo). Só com a compensação confirmada (`200` com `estado` `COMPENSADO`) a venda fica `CANCELADA`. Qualquer outro resultado, inclusive `404 SALE_STOCK_NOT_FOUND`, mantém `PENDENTE_RECONCILIACAO`. A compensação não é repetida.
- A compensação só é solicitada depois da baixa de estoque confirmada.
- **Total acima do limite**: `valorTotal` calculado com os preços do estoque não pode passar de `9.999.999.999,99` (`NUMERIC(12,2)`, seção 17), o mesmo limite do Financial. O valor máximo exato é aceito. Se o total passar, depois da baixa confirmada e antes de gravar preços/total ou chamar o Financial, Sales não grava preços nem total e não chama o Financial. Solicita a compensação com o mesmo `saleId` e o JWT encaminhado. Compensação confirmada: venda `CANCELADA` e resposta `400 VALIDATION_ERROR` com `saleId` e `estado` `CANCELADA`. Compensação falha ou ambígua: venda `PENDENTE_RECONCILIACAO` e resposta `503` (`COMPENSATION_FAILED`) com `saleId` e `estado`. Uma venda cancelada por esse motivo mantém `precoUnitario` e `valorTotal` `null` nas consultas (`status_reason` `TOTAL_LIMIT_EXCEEDED`).

Não há reconciliação automática: vendas em `PENDENTE_RECONCILIACAO` são verificadas e corrigidas manualmente pelo `saleId`. A venda é gravada antes de qualquer chamada HTTP, e nenhuma transação de banco fica aberta durante as chamadas.

## Pendências e decisões em aberto

- **Consulta de vendas (RF05)**: os contratos de `GET /api/v1/sales` e `GET /api/v1/sales/{saleId}` seguem a seção 16.1 de `docs/arquitetura-servicos`, decisão local ainda não aprovada pelo grupo.
- **Contrato do Financial**: o registro de receita (seção 17, aprovada pelo grupo) recebe `{"saleId": "...", "valorTotal": 60.00}`; este serviço o usa e considera apenas resposta `2xx` como confirmação (seção 16.2, decisão local). Os códigos de erro adicionais e as garantias de cada resposta de erro ainda precisam ser alinhados com o Financial; só então a compensação poderá ser liberada para respostas HTTP de erro.
- **`code` e `message` dos erros `503` e `404`** deste serviço (tabela acima) são propostas locais.
- A seção 15 de `docs/arquitetura-servicos` (contrato com o Product/Stock) ainda não foi aprovada pelo grupo.
- As rotas `/internal/**` dos outros serviços dependem da rede interna, ainda não configurada (seção 15.6).

## Compilar e testar

Na pasta `services/sales-service`:

```powershell
.\mvnw.cmd clean verify
```

Os testes não precisam do PostgreSQL em execução nem dos outros serviços (clientes REST testados com `MockRestServiceServer`; serviço testado com mocks).

## Iniciar

```powershell
$env:SALES_DB_USERNAME = "<usuario>"
$env:SALES_DB_PASSWORD = "<senha>"
$env:JWT_SECRET = "<a mesma chave do auth-service>"
.\mvnw.cmd spring-boot:run
```

O serviço escuta na porta `8083`, a mesma usada pelo API Gateway como destino padrão das rotas `/api/v1/sales/**`.
