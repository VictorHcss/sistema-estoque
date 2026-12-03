# Sistema de estoque

Aplicacao de estoque por lotes para demonstrar regras de separacao, operacoes transacionais e uma interface simples de operacao.

## Tecnologias e camadas

- **Front-end:** React + TypeScript + Vite.
- **API:** Java 17 + Spring Boot, organizada em controller, service e modelos de API.
- **Persistencia:** PostgreSQL com migracoes Flyway.
- **Testes:** JUnit para as regras puras de separacao de lotes.

## Executar (um clique)

Pré-requisito: **Docker Desktop** instalado.

Dê dois cliques em **`iniciar.cmd`** (ou rode `.\iniciar.cmd` no terminal). O script abre o Docker Desktop se ele estiver fechado, sobe banco, API e front-end, espera tudo ficar pronto e abre o navegador. Para parar, dê dois cliques em **`parar.cmd`**.

### Pelo terminal

Com o Docker Desktop aberto, na raiz do projeto (como num projeto Node comum):

```powershell
npm run dev
```

Isso sobe banco, API e front-end juntos e mostra os logs no terminal. `Ctrl+C` para tudo. Outros atalhos:

| Comando | O que faz |
|---|---|
| `npm run dev` | Sobe tudo e mostra os logs (`Ctrl+C` para) |
| `npm start` | Sobe tudo em segundo plano |
| `npm run stop` | Para tudo (os dados do banco ficam) |
| `npm run logs` | Acompanha os logs |
| `npm run restart:api` | Reinicia só a API (depois de mudar código Java) |
| `npm test` | Roda os testes do backend |
| `npm run reset` | Para tudo e apaga o banco |

Os atalhos só chamam o `docker compose` (`npm run dev` = `docker compose up`), então não é preciso `npm install` na raiz.

Abra http://localhost:5173. O Compose sobe três contêineres:

| Serviço | O que é | Porta no seu PC |
|---|---|---|
| `db` | PostgreSQL | 5433 |
| `api` | API Java (Maven + Spring Boot) | 8080 |
| `web` | Front-end React (Vite) | 5173 |

A primeira vez demora alguns minutos, porque o Docker baixa as imagens e as dependências. Depois fica rápido.

- **Parar:** `Ctrl+C` no terminal, ou `docker compose down` se você subiu com `docker compose up -d` (em segundo plano).
- **Dados:** ficam no volume `estoque_data` e sobrevivem ao `down`. Para apagar tudo e começar do zero: `docker compose down -v`.
- **Mudou código Java?** Reinicie só a API: `docker compose restart api`. Mudanças no front aparecem sozinhas no navegador.

O PostgreSQL usa a porta 5433 no computador (e 5432 dentro do Docker) para não brigar com outro PostgreSQL instalado.

## Maven e o Maven Wrapper

**Maven** é a ferramenta de build do Java: baixa as bibliotecas listadas no `pom.xml`, compila, roda os testes e inicia a aplicação. (É o equivalente ao `npm` do JavaScript ou ao `composer` do PHP.)

Você **não precisa instalar o Maven**: o projeto tem o **Maven Wrapper** (`mvnw.cmd`), que baixa a versão certa sozinho na primeira vez. Só precisa do Java 17. Exemplos, na raiz do projeto:

```powershell
.\mvnw.cmd -pl backend test
```

```powershell
.\mvnw.cmd -pl backend spring-boot:run
```

O primeiro roda os testes. O segundo roda a API direto no Windows (com o banco no Docker: `docker compose up -d db`). Isso é útil para depurar a API pela IDE.

## O que cada requisito demonstra

- **Idempotencia:** `Idempotency-Key` identifica cada entrada/saida. O registro da chave, o hash do pedido e a resposta ficam no mesmo commit da movimentacao. Repetir chave e corpo devolve a resposta gravada; reutilizar a chave com outro corpo e rejeitado.
- **Lotes:** a saida consome os lotes do mais antigo para o mais novo. Lotes vencidos nao podem ser consumidos.
- **Concorrencia:** a transacao bloqueia a chave de idempotencia e a linha do produto; os lotes elegiveis tambem sao bloqueados em ordem deterministica. Duas saidas concorrentes do mesmo produto nao consomem o mesmo saldo.
- **Transacoes:** baixar lotes, criar o historico e armazenar a resposta idempotente ocorre numa transacao. Uma falha desfaz o conjunto.
- **Historico:** cada parcela de lote consumida gera uma movimentacao com tipo, quantidade, motivo, data, produto e lote.
- **Regras e erros:** validacao dos campos na API, quantidade positiva, produto ativo, estoque suficiente, chave obrigatoria e erros HTTP com codigos consistentes.
- **Arquitetura em camadas:** `api` cuida de HTTP/validacao, `service` implementa os casos de uso, e Flyway/SQL representam a persistencia.
- **Testes:** `LotAllocatorTest` (rode com `.\mvnw.cmd -pl backend test`) verifica consumo de varios lotes e rejeicao de saldo insuficiente.

## Endpoints

- `POST /api/products`: cria produto. Exemplo: `{"sku":"CAF-001","name":"Cafe"}`
- `GET /api/products`: lista produtos e saldo consolidado.
- `POST /api/movements/in`: entrada de lote.
- `POST /api/movements/out`: saida, consumindo os lotes mais antigos primeiro.
- `GET /api/movements`: historico recente.
- `GET /api/health`: verificacao simples da API.

Para entradas, envie `Idempotency-Key` e um corpo como `{"productId":1,"lotCode":"LOTE-A","quantity":10,"receivedAt":"2026-11-27T12:00:00Z","expiresOn":"2027-05-01","reason":"Compra"}`. Para saidas, use `{"productId":1,"quantity":4,"reason":"Pedido 42"}`.

Os testes atuais cobrem a alocacao por lotes. A validacao concorrente e transacional da integracao completa pode ser ampliada com testes de integracao usando PostgreSQL.

Victor H.
