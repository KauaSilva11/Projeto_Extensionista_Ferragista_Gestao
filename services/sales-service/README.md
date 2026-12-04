# Serviço de vendas

Responsabilidade prevista: registro de vendas e coordenação do fluxo de venda com os serviços de estoque e financeiro.

Status: estrutura inicial executável (Java 21, Spring Boot 4.2.0 e Maven). Registro de vendas e integrações com outros serviços ainda não foram implementados.

## Pré-requisitos

- JDK 21.
- PostgreSQL local em execução, com o banco `ferragista_vendas`. Veja `infrastructure/postgres/README.md`.

## Configuração

A configuração fica em `src/main/resources/application.yml` e usa variáveis de ambiente. O arquivo `.env.example` lista os nomes. O Spring Boot não lê arquivos `.env`; defina as variáveis no terminal.

| Variável | Descrição | Padrão |
|---|---|---|
| `SALES_DB_HOST` | Host do PostgreSQL | `localhost` |
| `SALES_DB_PORT` | Porta do PostgreSQL | `5432` |
| `SALES_DB_NAME` | Banco lógico | `ferragista_vendas` |
| `SALES_DB_USERNAME` | Usuário do banco | obrigatória |
| `SALES_DB_PASSWORD` | Senha do banco | obrigatória |
| `SALES_SERVER_PORT` | Porta HTTP do serviço | `8083` |

Use o usuário e a senha definidos no `.env` local de `infrastructure/postgres/`. Não versione credenciais.

## Compilar e testar

Na pasta `services/sales-service`:

```powershell
.\mvnw.cmd clean verify
```

Os testes não precisam do PostgreSQL em execução.

## Iniciar

```powershell
$env:SALES_DB_USERNAME = "<usuario>"
$env:SALES_DB_PASSWORD = "<senha>"
.\mvnw.cmd spring-boot:run
```

O serviço escuta na porta `8083`, a mesma usada pelo API Gateway como destino padrão das rotas `/api/v1/sales/**`.
