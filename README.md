# Projeto Extensionista — Sistema de Gestão da Ferragista

Sistema web para apoiar a gestão de produtos, estoque, vendas e finanças da Ferragista Mundial.

**Status:** arquitetura aprovada pelo grupo. O MVP inclui os serviços Auth, Product/Stock, Sales e Financial, API Gateway e frontend. A pilha de demonstração em um computador iniciou localmente pelo Docker Compose; a interface, as migrações e as rotas do Gateway tiveram verificações básicas.

## Escopo do MVP

- Usuários autenticados com perfis de proprietário e funcionário.
- Cadastro de produtos e controle de estoque.
- Registro de vendas com verificação e baixa de estoque.
- Registro de receitas e despesas; somente despesas pagas reduzem o fluxo de caixa.
- Fluxo de caixa e relatórios financeiros acessíveis somente ao proprietário.

Consulte `docs/requisitos.md`, `docs/regras-de-negocio.md` e `docs/arquitetura-servicos` para os requisitos e contratos aprovados.

## Tecnologias

- Backend: Java 21, Spring Boot e Maven.
- Gateway: Spring Cloud Gateway.
- Frontend: React, TypeScript e Vite.
- Banco: PostgreSQL, em uma instância com quatro bancos lógicos.
- Integração: APIs REST com JSON; autenticação JWT.

## Executar a demonstração

Consulte [`infrastructure/demo/README.md`](infrastructure/demo/README.md) para preparar o `.env`, iniciar a aplicação com Docker Compose e abrir o sistema em `http://localhost:8090`. A demonstração usa uma base PostgreSQL própria e não compartilha o volume de `infrastructure/postgres/`. Na primeira utilização, crie o proprietário pela opção **Primeiro acesso**.

## Estado do repositório

- `infrastructure/postgres/`: configuração Compose de desenvolvimento do PostgreSQL.
- `infrastructure/demo/`: configuração Compose para a apresentação em um computador, com frontend servido na mesma origem, Gateway e serviços em redes separadas e migrações aplicadas na base exclusiva da demonstração.
- `frontend/`: interface React/TypeScript com os fluxos do MVP; consulte o README da pasta para os detalhes e as limitações conhecidas.
- `services/`: Auth com cadastro/login JWT; Product/Stock com catálogo, estoque e operações de venda; Sales com coordenação de vendas; Financial com receitas, despesas, pagamentos, fluxo de caixa e relatórios. Cada serviço mantém seu banco lógico; os scripts SQL ficam em `services/<serviço>/db/`.
- `services/api-gateway/`: API Gateway Spring Cloud Gateway que encaminha as rotas públicas para os quatro serviços. A interface não chama os serviços diretamente.

## Colaboração

O grupo acompanha o trabalho no GitHub Projects. Desenvolva cada tarefa em uma branch própria, abra um Pull Request para `main` e peça revisão de outro integrante. Integre após aprovação. Não versione credenciais ou arquivos `.env`; use `.env.example` sem segredos.
