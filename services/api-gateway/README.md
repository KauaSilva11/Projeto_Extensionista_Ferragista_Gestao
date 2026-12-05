# API Gateway

Ponto de entrada das APIs do sistema. Recebe as chamadas do frontend e as encaminha ao serviço correspondente, sem alterar o caminho. Nesta etapa o Gateway apenas faz o roteamento: não autentica nem autoriza, e repassa o cabeçalho `Authorization` aos serviços, que validam o JWT.

Stack: Java 21, Maven, Spring Boot 4.2.0 e Spring Cloud Gateway (Spring Cloud 2026.0.0, variante reativa/WebFlux). Pacote: `br.com.ferragista.gateway`.

Decisões de portas e rotas: `docs/arquitetura-servicos`, seção 11.

## Rotas

| Caminho público | Serviço | Variável com a URL | Padrão local |
|---|---|---|---|
| `/api/v1/auth/**` | Auth/Users | `AUTH_SERVICE_URL` | `http://localhost:8081` |
| `/api/v1/products/**` e `/api/v1/stock/**` | Product/Stock | `PRODUCT_STOCK_SERVICE_URL` | `http://localhost:8082` |
| `/api/v1/sales/**` | Sales | `SALES_SERVICE_URL` | `http://localhost:8083` |
| `/api/v1/financial/**` | Financial | `FINANCIAL_SERVICE_URL` | `http://localhost:8084` |

As rotas `/internal/**` não são expostas. Qualquer outro caminho retorna 404 no Gateway.

O Gateway escuta na porta `8080` (variável `SERVER_PORT`). As variáveis estão em `.env.example`.

## Requisitos

- JDK 21.
- Não é necessário instalar Maven: use o wrapper (`mvnw.cmd`).

## Compilar e testar

Na pasta `services/api-gateway`:

```powershell
.\mvnw.cmd clean verify
```

## Iniciar

```powershell
.\mvnw.cmd spring-boot:run
```

O Gateway fica disponível em `http://localhost:8080`. Para conferir se subiu:

```powershell
curl http://localhost:8080/actuator/health
```

Para apontar para outros endereços, defina as variáveis no terminal antes de iniciar (o Spring Boot não lê arquivos `.env` sozinho):

```powershell
$env:SALES_SERVICE_URL = "http://localhost:9003"
.\mvnw.cmd spring-boot:run
```

Se o Gateway não conseguir conectar ao serviço de destino (serviço fora do ar), responde `503 Service Unavailable` com corpo JSON (`timestamp`, `status`, `code`, `message`, `path`); os demais serviços continuam acessíveis. Respostas de erro devolvidas por um serviço ativo, inclusive `500`, são repassadas sem alteração.

## Fora do escopo desta etapa

Autenticação e autorização, regras de negócio e testes de carga (Gatling).
