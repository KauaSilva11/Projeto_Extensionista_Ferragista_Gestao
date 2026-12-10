# Demonstração local com Docker Compose

Esta configuração prepara o MVP para demonstração em um único computador. Ela cria um PostgreSQL próprio para a demonstração e não usa o container nem o volume da configuração em `infrastructure/postgres/`.

## Requisitos

- Docker Desktop instalado e em execução.
- A pasta do projeto completa, incluindo os arquivos `services/*/db/` e `frontend/`.
- Acesso à internet na primeira compilação para baixar as imagens e dependências.

## Preparação

1. Copie `infrastructure/demo/.env.example` para `infrastructure/demo/.env`.
2. Troque `POSTGRES_PASSWORD` e `JWT_SECRET` por valores locais aleatórios. Use o mesmo `JWT_SECRET` para todos os serviços (o Compose já faz isso). Não envie o `.env` ao Git.
3. No terminal, na pasta raiz do projeto, execute:

   ```powershell
   docker compose --env-file infrastructure/demo/.env -f infrastructure/demo/compose.yaml up --build -d
   ```

4. Aguarde os serviços iniciarem e abra <http://localhost:8090>. Se alterar `DEMO_PORT`, use a porta configurada.
5. Na primeira utilização, escolha **Primeiro acesso** para criar o proprietário. Depois, cadastre alguns produtos e quantidades de estoque para demonstrar venda e financeiro.

## Verificação e acompanhamento

```powershell
docker compose --env-file infrastructure/demo/.env -f infrastructure/demo/compose.yaml ps
docker compose --env-file infrastructure/demo/.env -f infrastructure/demo/compose.yaml logs -f
```

Para parar sem apagar os dados:

```powershell
docker compose --env-file infrastructure/demo/.env -f infrastructure/demo/compose.yaml down
```

Para iniciar novamente, repita o comando `up` da preparação. Os dados permanecem no volume exclusivo `ferragista-demo_demo_postgres_data`. Não use `down -v` se quiser conservar usuários, produtos, vendas e movimentações registrados na demonstração.

## Rede e acesso

- A interface web é a única porta publicada e, por padrão, fica acessível somente no próprio computador em `127.0.0.1:8090`.
- O frontend é servido pelo Nginx; chamadas `/api/` são encaminhadas ao Gateway na mesma origem, sem depender de CORS.
- Gateway e serviços compartilham uma rede Docker interna; o Gateway também participa da rede de entrada para receber chamadas do frontend.
- As portas `8080`–`8084` e `5432` não são publicadas no host. O Gateway não encaminha `/internal/**`; Sales acessa as rotas internas de Product/Stock e Financial dentro da rede privada.
- O JWT continua obrigatório. A rede limita o alcance das rotas, mas não substitui autenticação nem autorização.
- Esta configuração é para demonstração em um computador, não para implantação em produção ou múltiplas máquinas.

## Levar para outro computador

Copie o projeto completo e o arquivo `infrastructure/demo/.env` por um meio seguro (o `.env` contém credenciais e não deve ser versionado). No outro computador, instale e inicie o Docker Desktop, depois execute os mesmos comandos de preparação. A primeira compilação pode levar alguns minutos e exige internet. Se quiser levar os dados já cadastrados, pare o Compose e faça backup/restauração do volume PostgreSQL antes de mudar de computador; para uma demonstração limpa, use uma nova base.
