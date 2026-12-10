# Plano do projeto — Ferragista Mundial

## Objetivo
Entregar o MVP descrito em `docs/requisitos.md` e `docs/regras-de-negocio.md`, respeitando a arquitetura aprovada em `docs/arquitetura-servicos`.

## Estado confirmado
- Arquitetura: as seções 1 a 18 estão aprovadas pelo grupo. A aprovação das seções 15 (contrato Sales ↔ Product/Stock) e 16 (consulta de vendas e tratamento do resultado do Financial no Sales) foi concluída, conforme confirmado pelo responsável do projeto. As seções 17 (registro interno de receita originada por venda) e 18 (contrato REST restante do Financial) estão implementadas e validadas nos limites descritos abaixo.
- O Pull Request #21, “docs: adicionar instruções e plano do projeto”, foi integrado no histórico local (commit de merge `dbdf813`). O estado atual do cartão correspondente no GitHub Projects não foi verificado; consulte o GitHub para esse dado.
- PostgreSQL Compose e script de criação dos quatro bancos lógicos estão no repositório. `infrastructure/demo/compose.yaml` prepara a pilha de demonstração isolada em uma máquina; em 2026-12-09 ela foi compilada e iniciada localmente, com as migrações aplicadas.
- **Auth:** implementa cadastro/login com JWT e, por decisão registrada do responsável, listagem de funcionários ativos, edição de nome/e-mail e remoção de acesso por inativação. Esta extensão ainda precisa de validação funcional; tokens já emitidos permanecem válidos até expirar (padrão de 60 minutos). Mudança de senha, troca de perfil e revogação imediata não fazem parte desta tela.
- **Product/Stock:** implementa produtos, estoque, baixa de venda e compensação.
- **Sales:** implementa criação, listagem e consulta de vendas.
- **Financial:** a seção 18 está implementada no código, junto com o registro interno da receita originada por venda (seção 17): receitas manuais e consulta unificada de receitas, despesas e pagamento, fluxo de caixa e relatórios, com `Idempotency-Key` nas criações. Os 147 testes automatizados do serviço passam (sem PostgreSQL). Em 2026-12-08, as migrações `001` a `003`, as consultas, a concorrência da `Idempotency-Key`, a autorização, o fuso `America/Sao_Paulo` e os limites de período foram validados manualmente contra PostgreSQL 16 real, em uma base isolada e descartável, sem defeitos encontrados e sem alterar código (detalhes e escopo no README do Financial). Ficaram fora dessa validação: Auth e Gateway reais, o Sales chamando as novas rotas, várias instâncias, volume grande e desempenho.
- **API Gateway:** tem roteamento configurado (`services/api-gateway/`, issue #15). A configuração de demonstração mantém as portas dos serviços e do banco sem publicação no host e usa o Gateway na rede interna. A interface respondeu em HTTP 200; login sem corpo respondeu 400 e produtos sem JWT responderam 401 via Gateway.
- **Frontend:** implementa os fluxos do MVP em `frontend/` (login e primeiro acesso, cadastro e gestão de funcionários pelo proprietário, produtos, estoque, vendas, receitas, despesas e pagamento, fluxo de caixa e relatórios), sempre pelo API Gateway com base de API configurável. O visual foi adaptado ao protótipo do Figma, com temas claro/escuro, controle para mostrar senha, ícones distintos por módulo e painel de atalhos por perfil. A gestão de usuários e os ajustes visuais desta branch ainda precisam de validação funcional/visual. As verificações anteriores de lint, testes de lógica/contratos, build e API manual estão registradas; o percurso completo de todos os fluxos pelo Auth e Gateway continua pendente. Não há testes automatizados de componentes ou E2E (ver `frontend/README.md`).
- **Integração:** houve uma validação manual local, restrita ao fluxo bem-sucedido entre Sales, Product/Stock e Financial, com PostgreSQL real e JWT temporário. A venda de teste foi concluída, o estoque e a receita foram conferidos e os dados de teste foram removidos. Essa validação não cobriu Auth, Gateway, cenários de falha nem concorrência.

## Stack
Java 21, Spring Boot, Maven, Spring Cloud Gateway, React, TypeScript, Vite, PostgreSQL, JWT e APIs REST com JSON.

## Próximos passos
1. **Contratos entre serviços: concluído.** As seções 15 e 16 foram aprovadas pelo grupo. A seção 17 define as respostas e os códigos do registro de receita no Financial, e a seção 16 aprovada registra a política do Sales para interpretá-las (qualquer resposta não `2xx` fica `PENDENTE_RECONCILIACAO`, sem compensação automática). Não há lacuna concreta aberta neste passo.
2. **Frontend e integração com as APIs: concluído quanto à implementação dos fluxos e ao visual inicial.** Telas e chamadas pelo Gateway implementadas (detalhes no `frontend/README.md`); o responsável revisou visualmente a interface no navegador. A validação funcional ponta a ponta das telas pelo Auth e Gateway segue pendente.
3. **Preparar a execução dos serviços em rede interna: concluído para a demonstração em uma máquina.** `infrastructure/demo/compose.yaml` conecta Gateway e serviços numa rede privada, publica apenas a interface em `127.0.0.1:8090` e deixa sem publicação as portas dos serviços e do PostgreSQL. A pilha foi construída e iniciada; as migrações e respostas básicas da interface/Gateway foram conferidas.
4. **Validar o sistema integrado passando por Auth e Gateway:** percorrer os fluxos do MVP de ponta a ponta, incluindo cenários de falha (estoque insuficiente, falha ou indisponibilidade do Financial e do estoque, compensação, reconciliação), usando também as rotas da seção 18 do Financial, e atualizar a documentação de operação.

## Pendências de implementação
- Teste de integração automatizado com PostgreSQL nos serviços (exige aprovação de uma dependência como Testcontainers); hoje a validação do Financial contra PostgreSQL real foi manual.
- Não coberto pela validação do Financial com PostgreSQL: Auth e Gateway reais, integração do Sales com as novas rotas, mais de uma instância do serviço em paralelo, volume grande de dados e desempenho.
- Frontend: testes de componentes e de ponta a ponta no navegador (exigem dependências novas, como jsdom/Testing Library ou Playwright, ainda não aprovadas); CORS ou origem comum entre frontend e Gateway na implantação; o Auth não tem renovação de token nem revogação imediata dos tokens existentes após inativação.

## Próxima ação
Validar o sistema integrado passando por Auth e Gateway, percorrendo os fluxos do MVP e os cenários de falha previstos no passo 4. Antes da apresentação, cadastrar o proprietário inicial e os dados de demonstração no computador que será usado.

## Atualização
Ao concluir uma tarefa, marque-a no GitHub Projects e atualize aqui somente o estado e a próxima ação. Mantenha decisões permanentes em `AGENTS.md` e regras detalhadas nos documentos de `docs/`.
