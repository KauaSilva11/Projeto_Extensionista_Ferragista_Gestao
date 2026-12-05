# Serviço de autenticação

Responsabilidade prevista: autenticação e cadastro de usuários.

Status: estrutura inicial executável (Java 21, Spring Boot 4.2.0 e Maven). Cadastro, login e autorização ainda não foram implementados.

## Pré-requisitos

- JDK 21.
- PostgreSQL local em execução, com o banco `ferragista_auth`. Veja `infrastructure/postgres/README.md`.

## Configuração

A configuração fica em `src/main/resources/application.yml` e usa variáveis de ambiente. O arquivo `.env.example` lista os nomes. O Spring Boot não lê arquivos `.env`; defina as variáveis no terminal.

| Variável | Descrição | Padrão |
|---|---|---|
| `AUTH_DB_HOST` | Host do PostgreSQL | `localhost` |
| `AUTH_DB_PORT` | Porta do PostgreSQL | `5432` |
| `AUTH_DB_NAME` | Banco lógico | `ferragista_auth` |
| `AUTH_DB_USERNAME` | Usuário do banco | obrigatória |
| `AUTH_DB_PASSWORD` | Senha do banco | obrigatória |
| `AUTH_SERVER_PORT` | Porta HTTP do serviço | `8081` |

Use o usuário e a senha definidos no `.env` local de `infrastructure/postgres/`. Não versione credenciais.

## Banco de dados

O serviço não cria o schema (`ddl-auto: none`). Antes de usar a tabela `users`, execute uma vez o script no banco `ferragista_auth`, a partir de `services/auth-service`:

```powershell
psql -h localhost -U <usuario> -d ferragista_auth -f db/001_create_users.sql
```

O script usa `CREATE TABLE IF NOT EXISTS` e pode ser reexecutado.

## Compilar e testar

Na pasta `services/auth-service`:

```powershell
.\mvnw.cmd clean verify
```

Os testes não precisam do PostgreSQL em execução.

## Iniciar

```powershell
$env:AUTH_DB_USERNAME = "<usuario>"
$env:AUTH_DB_PASSWORD = "<senha>"
.\mvnw.cmd spring-boot:run
```

O serviço escuta na porta `8081`.
