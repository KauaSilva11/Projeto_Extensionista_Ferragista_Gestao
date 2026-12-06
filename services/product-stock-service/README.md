# Serviço de produtos e estoque

Responsabilidade prevista: cadastro e consulta de produtos e controle de estoque.

Status: estrutura inicial executável (Java 21, Spring Boot 4.2.0 e Maven). Ainda não há endpoints nem regras de negócio.

- Pacote base: `br.com.ferragista.productstock`
- Banco lógico: `ferragista_estoque`

## Pré-requisitos

- JDK 21.
- PostgreSQL em execução com o banco `ferragista_estoque`. Para subir o PostgreSQL local, siga `infrastructure/postgres/README.md`.

## Configuração

O serviço lê a conexão com o banco das variáveis de ambiente abaixo, sem valores padrão:

| Variável | Descrição |
|---|---|
| `DB_URL` | URL JDBC, por exemplo `jdbc:postgresql://localhost:5432/ferragista_estoque` |
| `DB_USERNAME` | Usuário do PostgreSQL |
| `DB_PASSWORD` | Senha do PostgreSQL |
| `PRODUCT_STOCK_SERVER_PORT` | Porta HTTP do serviço (opcional; padrão `8082`) |

O arquivo `.env.example` lista as variáveis sem valores reais. O Spring Boot não carrega arquivos `.env` por conta própria; defina as variáveis no terminal antes de iniciar. Não versione credenciais.

PowerShell:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/ferragista_estoque"
$env:DB_USERNAME = "<usuario>"
$env:DB_PASSWORD = "<senha>"
```

## Compilar e testar

A partir de `services/product-stock-service`:

```powershell
.\mvnw.cmd clean verify
```

Os testes não precisam de banco em execução.

## Iniciar

```powershell
.\mvnw.cmd spring-boot:run
```

O serviço escuta na porta `8082`, definida na arquitetura (variável `PRODUCT_STOCK_SERVER_PORT`). A inicialização falha se o PostgreSQL não estiver acessível ou se as variáveis não estiverem definidas.
