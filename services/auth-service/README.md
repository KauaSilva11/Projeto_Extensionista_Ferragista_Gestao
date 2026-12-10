# Serviço de autenticação

Responsabilidade prevista: autenticação e cadastro de usuários.

Status: cadastro e login com JWT implementados (Java 21, Spring Boot 4.2.0 e Maven). Gerenciamento de usuários além do cadastro (listar, editar, ativar/desativar) ainda não existe.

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
| `JWT_SECRET` | Chave de assinatura do JWT (mínimo de 32 caracteres) | obrigatória |
| `JWT_EXPIRATION_MINUTES` | Validade do token, em minutos | `60` |

Use o usuário e a senha definidos no `.env` local de `infrastructure/postgres/`. Não versione credenciais.

## Banco de dados

O serviço não cria o schema (`ddl-auto: none`). Antes de usar a tabela `users`, execute uma vez o script no banco `ferragista_auth`, a partir de `services/auth-service`:

```powershell
psql -h localhost -U <usuario> -d ferragista_auth -f db/001_create_users.sql
```

Execute também `db/002_unique_owner.sql` do mesmo modo. Ele garante no banco que existe no máximo um proprietário. Os scripts podem ser reexecutados.

## Endpoints

| Rota | Descrição |
|---|---|
| `POST /api/v1/auth/register` | Corpo: `name`, `email`, `password` (8 a 72 caracteres). Sem usuários cadastrados, cria o único `PROPRIETARIO`. Depois, exige `Authorization: Bearer <token>` de um proprietário e cria `FUNCIONARIO`. Retorna `201`. |
| `POST /api/v1/auth/login` | Corpo: `email`, `password`. Retorna `accessToken` e `tokenType` (`Bearer`). |

Erros: `400` dados inválidos, `401` credenciais inválidas, usuário inativo ou falta de autenticação, `403` sem permissão, `409` e-mail já cadastrado. O JWT usa HS256 e leva `sub` (UUID do usuário) e as claims `email` e `role`.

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
$env:JWT_SECRET = "<chave com pelo menos 32 caracteres>"
.\mvnw.cmd spring-boot:run
```

O serviço escuta na porta `8081`.
