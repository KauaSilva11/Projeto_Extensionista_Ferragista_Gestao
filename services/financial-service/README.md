# Serviço financeiro

Responsabilidade prevista: registro de receitas e despesas, fluxo de caixa e relatórios financeiros. Despesas entram no fluxo de caixa somente quando pagas.

Status: estrutura inicial executável (Java 21, Spring Boot 4.2.0 e Maven). Receitas, despesas, fluxo de caixa e relatórios ainda não foram implementados.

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
| `FINANCIAL_SERVER_PORT` | Porta HTTP do serviço | `8084` |

Use o usuário e a senha definidos no `.env` local de `infrastructure/postgres/`. Não versione credenciais.

## Compilar e testar

Na pasta `services/financial-service`:

```powershell
.\mvnw.cmd clean verify
```

Os testes não precisam do PostgreSQL em execução.

## Iniciar

```powershell
$env:FINANCIAL_DB_USERNAME = "<usuario>"
$env:FINANCIAL_DB_PASSWORD = "<senha>"
.\mvnw.cmd spring-boot:run
```

O serviço escuta na porta `8084`, a mesma usada pelo API Gateway como destino padrão das rotas `/api/v1/financial/**`.
