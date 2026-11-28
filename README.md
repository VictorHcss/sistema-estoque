# Sistema de estoque

Aplicacao de estoque por lotes para demonstrar regras de separacao, operacoes transacionais e uma interface simples de operacao.

## Tecnologias e camadas

- **Front-end:** React + TypeScript + Vite.
- **API:** Java 17 + Spring Boot, organizada em controller, service e modelos de API.
- **Persistencia:** PostgreSQL com migracoes Flyway.
- **Testes:** JUnit para as regras puras de separacao de lotes.

## Executar no Windows com Docker

Pre-requisitos: Docker Desktop e Node.js 20+. O Compose inicia PostgreSQL e a API Java/Maven dentro de contêineres, então não é preciso instalar Maven no Windows.

1. No terminal da raiz do projeto, rode `docker compose up api`. Na primeira vez, o Docker baixa as imagens e o Maven baixa as dependências.
2. Em outro terminal, rode `cd frontend`, `npm install` e `npm run dev`.
3. Abra http://localhost:5173. O Vite encaminha chamadas `/api` para a API em http://localhost:8080.

O PostgreSQL usa a porta **5433** no computador e a porta 5432 dentro do Docker. Isso evita conflito quando outro PostgreSQL já estiver usando 5432. A API no contêiner acessa o banco pelo endereço interno `db:5432`.

Para parar os serviços, pressione `Ctrl+C` no terminal do Compose. Os dados do banco ficam preservados no volume `estoque_data`.

Se Maven já estiver instalado, também é possível iniciar o banco com `docker compose up -d db` e rodar a API no Windows com `mvn -pl backend spring-boot:run`.

Rode os testes automatizados com `mvn -pl backend test`.

## O que cada requisito demonstra

- **Idempotencia:** `Idempotency-Key` identifica cada entrada/saida. O registro da chave, o hash do pedido e a resposta ficam no mesmo commit da movimentacao. Repetir chave e corpo devolve a resposta gravada; reutilizar a chave com outro corpo e rejeitado.
- **FIFO / FEFO:** cada produto define a politica. FIFO ordena por recebimento; FEFO ordena por validade, deixando lotes sem validade por ultimo. Lotes vencidos nao podem ser consumidos.
- **Concorrencia:** a transacao bloqueia a chave de idempotencia e a linha do produto; os lotes elegiveis tambem sao bloqueados em ordem deterministica. Duas saidas concorrentes do mesmo produto nao consomem o mesmo saldo.
- **Transacoes:** baixar lotes, criar o historico e armazenar a resposta idempotente ocorre numa transacao. Uma falha desfaz o conjunto.
- **Historico:** cada parcela de lote consumida gera uma movimentacao com tipo, quantidade, motivo, data, produto e lote.
- **Regras e erros:** validacao dos campos na API, quantidade positiva, produto ativo, estoque suficiente, chave obrigatoria e erros HTTP com codigos consistentes.
- **Arquitetura em camadas:** `api` cuida de HTTP/validacao, `service` implementa os casos de uso, e Flyway/SQL representam a persistencia.
- **Testes:** `LotAllocatorTest` verifica consumo de varios lotes e rejeicao de saldo insuficiente.

## Endpoints

- `POST /api/products`: cria produto. Exemplo: `{"sku":"CAF-001","name":"Cafe","policy":"FEFO"}`
- `GET /api/products`: lista produtos e saldo consolidado.
- `POST /api/movements/in`: entrada de lote.
- `POST /api/movements/out`: saida FIFO/FEFO.
- `GET /api/movements`: historico recente.
- `GET /api/health`: verificacao simples da API.

Para entradas, envie `Idempotency-Key` e um corpo como `{"productId":1,"lotCode":"LOTE-A","quantity":10,"receivedAt":"2026-11-27T12:00:00Z","expiresOn":"2027-05-01","reason":"Compra"}`. Para saidas, use `{"productId":1,"quantity":4,"reason":"Pedido 42"}`.

Os testes atuais cobrem a alocacao por lotes. A validacao concorrente e transacional da integracao completa pode ser ampliada com testes de integracao usando PostgreSQL.
