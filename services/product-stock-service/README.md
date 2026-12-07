# Serviço de produtos e estoque

Responsabilidade: cadastro e consulta de produtos, controle de estoque, baixa de estoque de vendas e compensação da baixa.

Status: implementado (Java 21, Spring Boot 4.2.0 e Maven). Os endpoints de produtos e estoque (seção "Endpoints") são uma proposta deste serviço para revisão do grupo; as rotas internas seguem a seção 6 de `docs/arquitetura-servicos`.

- Pacote base: `br.com.ferragista.productstock`
- Banco lógico: `ferragista_estoque`

## Pré-requisitos

- JDK 21.
- PostgreSQL em execução com o banco `ferragista_estoque`. Para subir o PostgreSQL local, siga `infrastructure/postgres/README.md`.

## Configuração

O serviço lê as variáveis de ambiente abaixo, sem valores padrão (exceto a porta):

| Variável | Descrição |
|---|---|
| `DB_URL` | URL JDBC, por exemplo `jdbc:postgresql://localhost:5432/ferragista_estoque` |
| `DB_USERNAME` | Usuário do PostgreSQL |
| `DB_PASSWORD` | Senha do PostgreSQL |
| `JWT_SECRET` | Mesma chave do Auth Service (mínimo de 32 bytes). O serviço não inicia sem ela. |
| `PRODUCT_STOCK_SERVER_PORT` | Porta HTTP do serviço (opcional; padrão `8082`) |

O arquivo `.env.example` lista as variáveis sem valores reais. O Spring Boot não carrega arquivos `.env` por conta própria; defina as variáveis no terminal antes de iniciar. Não versione credenciais.

PowerShell:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/ferragista_estoque"
$env:DB_USERNAME = "<usuario>"
$env:DB_PASSWORD = "<senha>"
$env:JWT_SECRET = "<a mesma chave do auth-service>"
```

## Banco de dados

O serviço não cria o schema (`ddl-auto: none`). Aplique os scripts de `db/` em ordem, no banco `ferragista_estoque` (ver seção 13 de `docs/arquitetura-servicos`). Os scripts podem ser reexecutados.

1. `001_create_products.sql`: tabela `products`.
2. `002_create_sale_stock_operations.sql`: tabelas `sale_stock_operations` e `sale_stock_items` (registro da baixa por `saleId`). Depende do `001`.

## Autenticação

Todas as rotas (`/api/**` e `/internal/**`) exigem `Authorization: Bearer <token>` com JWT HS256 emitido pelo Auth Service. Sem token, token inválido ou expirado: `401`. Proprietário e funcionário podem operar produtos e estoque, então não há resposta `403` neste serviço.

## Endpoints

Rotas públicas (via Gateway), JSON:

| Rota | Descrição |
|---|---|
| `POST /api/v1/products` | Corpo: `name`, `price` (> 0, 2 casas), `quantity` (>= 0). Retorna `201`. |
| `GET /api/v1/products` | Lista os produtos não removidos, por nome. |
| `GET /api/v1/products/{id}` | Consulta um produto. `404` se não existir ou foi removido. |
| `PUT /api/v1/products/{id}` | Corpo: `name`, `price`. Não altera a quantidade. |
| `DELETE /api/v1/products/{id}` | Remoção lógica. Retorna `204`. |
| `GET /api/v1/stock` | Lista a quantidade de cada produto. |
| `GET /api/v1/stock/{productId}` | Consulta a quantidade de um produto. |
| `PUT /api/v1/stock/{productId}` | Corpo: `quantity` (>= 0). Define a quantidade disponível. |

Rotas internas (Sales → Product/Stock; o Gateway não as expõe):

| Rota | Descrição |
|---|---|
| `POST /internal/stock/sales` | Corpo: `saleId` e `itens` (`produtoId`, `quantidade` >= 1). Confere todos os itens e só baixa se todos tiverem estoque. Retorna `200` com `saleId` e `itens` (`produtoId`, `quantidade`, `precoUnitario`). |
| `POST /internal/stock/sales/{saleId}/compensation` | Restaura as quantidades da baixa uma única vez. Retorna `200` com `saleId` e `estado` (`COMPENSADO`). |

Comportamento por `saleId`:

- Reenvio da mesma baixa com os mesmos itens: devolve o resultado original, sem baixar de novo.
- Mesmo `saleId` com itens diferentes: `409 SALE_ID_CONFLICT`.
- Reenvio da baixa depois da compensação: `409 SALE_ALREADY_COMPENSATED`.
- Compensação repetida: `200`, sem repor de novo. Compensação de `saleId` sem baixa: `404 SALE_STOCK_NOT_FOUND`.
- `produtoId` repetido em `itens`: `400 VALIDATION_ERROR`.

Erros usam o formato comum (`timestamp`, `status`, `code`, `message`, `path`) e, quando se aplicam, `saleId` e `detalhes`:

| Situação | Status | `code` |
|---|---|---|
| Dados inválidos, UUID malformado ou corpo ilegível | 400 | `VALIDATION_ERROR` |
| Sem token, token inválido ou expirado | 401 | `UNAUTHORIZED` |
| Produto inexistente ou removido | 404 | `PRODUCT_NOT_FOUND` |
| Estoque insuficiente (com `detalhes` por produto) | 409 | `INSUFFICIENT_STOCK` |
| Conflitos de `saleId` (ver acima) | 409 | `SALE_ID_CONFLICT`, `SALE_ALREADY_COMPENSATED` |
| Compensação com produto da baixa ausente (nada é reposto; exige verificação manual) | 409 | `COMPENSATION_PRODUCT_MISSING` |
| Operação concorrente; o reenvio é seguro | 409 | `CONCURRENT_OPERATION` |
| Erro inesperado | 500 | `INTERNAL_ERROR` |

## Concorrência

Baixa, compensação, edição de produto e atualização de estoque bloqueiam as linhas dos produtos (`SELECT ... FOR UPDATE`, em ordem de id) dentro de uma transação. Isso evita vender acima do estoque e que uma edição sobrescreva uma baixa concorrente.

## Compilar e testar

A partir de `services/product-stock-service`:

```powershell
.\mvnw.cmd clean verify
```

Os testes não precisam de banco em execução.

`PostgresSaleStockIntegrationTests` é opcional. Ele exercita JPA e SQL (baixa, reenvio, compensação e concorrência) contra um PostgreSQL com os scripts de `db/` já aplicados.

- Só roda se `PRODUCT_STOCK_IT_DB_URL`, `PRODUCT_STOCK_IT_DB_USERNAME` e `PRODUCT_STOCK_IT_DB_PASSWORD` estiverem todas definidas e não vazias. Com qualquer uma ausente, é ignorado.
- Grava dados, então só aceita banco descartável cujo nome termine em `_it` ou `_test` (por exemplo `ferragista_estoque_it`). Com outro nome, falha antes de qualquer escrita. Não aponte para `ferragista_estoque`.
- Ao fim de cada teste, apaga os produtos e as baixas que criou.
- Crie o banco descartável e aplique os scripts de `db/` nele antes de rodar; o teste não cria schema.

Depois de definir as três variáveis, rode `.\mvnw.cmd clean verify`.

## Iniciar

```powershell
.\mvnw.cmd spring-boot:run
```

O serviço escuta na porta `8082`, definida na arquitetura (variável `PRODUCT_STOCK_SERVER_PORT`). A inicialização falha se o PostgreSQL não estiver acessível ou se as variáveis não estiverem definidas.
