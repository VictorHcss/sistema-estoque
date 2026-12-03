# Exercícios: evolua o sistema você mesmo

Trilha de desafios para aprender **Java + Spring Boot** (e um pouco de SQL e React) evoluindo este projeto. Os níveis vão do mais simples ao mais difícil. Cada exercício diz **onde mexer**, **o que você vai aprender** e **quando está pronto**. As dicas ficam escondidas: tente sem elas primeiro.

Não há gabarito de propósito. Se travar, leia a dica, pesquise o conceito indicado e só então peça ajuda mostrando o que tentou.

## Como trabalhar

- Rode os testes sempre: `.\mvnw.cmd -pl backend test` (na raiz do projeto).
- Antes de começar, rode `git init` e faça um commit por exercício. Assim você consegue comparar e desfazer.
- Mudou o banco? **Crie uma migração nova** (`V3__...sql`, `V4__...sql`). Nunca edite uma migração que já rodou. Veja `V2__remove_policy.sql` como exemplo.
- Leia o código existente antes de escrever: quase todo exercício tem um "irmão" pronto no projeto para você copiar o padrão.

---

## Nível 1: aquecimento (Java puro e testes)

### 1. Complete os testes do `LotAllocator`

**Onde:** `backend/src/test/java/.../LotAllocatorTest.java`
**Aprende:** JUnit 5, `record`, `List.of`, `assertThrows`, padrão *arrange / act / assert*.

Hoje só existem dois testes. Escreva pelo menos mais quatro:
- pedir quantidade `0` ou negativa lança erro;
- um lote com quantidade `0` no meio da lista é pulado;
- pedir exatamente o total disponível consome todos os lotes;
- lista vazia de lotes lança "Estoque insuficiente".

**Pronto quando:** `.\mvnw.cmd -pl backend test` passa com 6+ testes.

<details><summary>Dica</summary>

Olhe o teste `rejectsInsufficientStockWithoutPartialAllocation`: ele já mostra como testar uma exceção e a mensagem dela. Use nomes de método que digam o comportamento, ex.: `skipsEmptyLots`.
</details>

### 2. Erros de validação que dizem o que está errado

**Onde:** `api/ApiExceptionHandler.java` e `api/ApiModels.java`
**Aprende:** streams (`map`, `toList`), records aninhados, como o Spring entrega erros de validação.

Hoje, se você mandar `{"sku":"","name":""}`, a API responde só "Confira os campos enviados.". Faça a resposta listar os campos:

```json
{ "code": "VALIDATION_ERROR", "message": "Confira os campos enviados.",
  "fields": [{ "field": "sku", "message": "não deve estar em branco" }] }
```

**Pronto quando:** o front mostra qual campo falhou (bônus: mostre a mensagem embaixo do input certo).

<details><summary>Dica</summary>

Receba a exceção como parâmetro do método: `validation(MethodArgumentNotValidException e)`. Ela tem `e.getBindingResult().getFieldErrors()`. Cada `FieldError` tem `getField()` e `getDefaultMessage()`.
</details>

---

## Nível 2: novos endpoints (Spring MVC)

### 3. Ver os lotes de um produto

**Onde:** `StockController`, `StockService`, `ApiModels`, `App.tsx`
**Aprende:** `@PathVariable`, mapear linhas do banco para records, `LocalDate` e valores nulos.

Crie `GET /api/products/{id}/lots`, que devolve os lotes com saldo > 0: código, quantidade, data de recebimento e validade. No front, ao clicar numa linha da tabela de produtos, mostre os lotes daquele produto.

**Pronto quando:** produto inexistente responde **404** (não 500) e a lista vem ordenada do lote mais antigo para o mais novo.

<details><summary>Dica</summary>

O método `movements()` do service mostra como usar `db.query(sql, params, (r, n) -> new Record(...))`. Para uma validade que pode ser nula: `r.getObject("expires_on", LocalDate.class)`.
</details>

### 4. Desativar produto

**Onde:** controller, service, `App.tsx`
**Aprende:** `@PatchMapping`, `@Transactional`, regra de negócio que atravessa camadas.

A coluna `products.active` já existe e `lockProduct` já recusa produto inativo, mas não há como desativar. Crie `PATCH /api/products/{id}/deactivate`.

Regras: **só pode desativar produto com saldo zero** (senão, erro 422 com mensagem clara). A lista de produtos não deve mostrar inativos.

<details><summary>Dica</summary>

Depois do `UPDATE`, `db.update(...)` retorna quantas linhas mudou. Se retornou 0, o produto não existe: o que lançar para virar 404?
</details>

### 5. Status real da API

**Onde:** `App.tsx` (só front-end)
**Aprende:** `useEffect` com `setInterval` e a função de limpeza (*cleanup*).

O "Sistema operacional" na barra lateral é **falso**: está sempre verde. Faça o front chamar `GET /api/health` a cada 15 segundos e deixar a bolinha verde ou vermelha ("API offline").

**Pronto quando:** derrubar a API (`Ctrl+C` no Compose) deixa a bolinha vermelha em até 15s, e ela volta a ficar verde sozinha.

---

## Nível 3: SQL e regras de negócio

### 6. Filtros no histórico

**Onde:** `GET /api/movements`
**Aprende:** `@RequestParam(required = false)`, SQL montado com segurança, `MapSqlParameterSource`.

Aceite `?productId=1&type=OUT&limit=50`. Todos opcionais; `limit` máximo 200. No front, adicione um filtro de tipo (Todos / Entradas / Saídas) acima da tabela.

> **Atenção:** nunca concatene o *valor* recebido na SQL (`"... WHERE type='" + type + "'"`). Isso é SQL injection. Concatene só o trecho fixo (`" AND m.type = :type"`) e passe o valor como parâmetro.

### 7. Nome do produto vindo do banco

**Onde:** `StockService.movements()`, `ApiModels.Movement`, `App.tsx`
**Aprende:** `JOIN`, alterar um record e seguir os erros de compilação.

Hoje o front descobre o nome do produto procurando na lista de produtos (`products.find(...)`). Se o produto não estiver na lista (ex.: inativo), aparece "Produto". Traga `productName` direto na consulta com `JOIN products`.

<details><summary>Dica</summary>

Adicione o campo no record `Movement` e compile: o Java vai apontar cada lugar que precisa mudar. Isso é uma das vantagens de linguagem tipada.
</details>

### 8. Lotes vencendo

**Onde:** novo endpoint + card no dashboard
**Aprende:** datas em SQL e em Java (`LocalDate.now().plusDays(30)`).

Crie `GET /api/lots/expiring?days=30` com os lotes com saldo que vencem nos próximos N dias (incluindo os já vencidos, marcados como tal). Troque ou adicione um card "Vencendo em 30 dias".

### 9. Lote repetido com validade diferente

**Onde:** `StockService.inbound`
**Aprende:** pensar em regra de negócio, ler código com atenção.

Existe uma falha silenciosa: se você der entrada no lote `LOTE-A` com validade 01/05 e depois de novo no `LOTE-A` com validade 01/09, a segunda validade é **ignorada** sem aviso. Decida a regra (recusar? atualizar?), implemente e escreva um teste que prove o comportamento.

### 10. Estoque mínimo

**Onde:** migração `V3__min_quantity.sql`, models, service, front
**Aprende:** migração com Flyway, `ALTER TABLE ... ADD COLUMN ... DEFAULT`.

Cada produto passa a ter `minQuantity` (padrão 0), informado no cadastro. Mostre na tabela um aviso quando `saldo < mínimo` e um card com quantos produtos estão abaixo do mínimo.

---

## Nível 4: arquitetura e qualidade

### 11. Exceções próprias

**Onde:** novo pacote `br.com.estoque.service.exception` (ou similar)
**Aprende:** herança, exceções com significado, `@ExceptionHandler` por tipo.

Hoje regras de negócio usam `IllegalArgumentException` e "não encontrado" usa `NoSuchElementException`. Crie `ProductNotFoundException`, `InsufficientStockException` (com o campo `available`) e `IdempotencyConflictException`, e faça o handler devolver códigos diferentes (`NOT_FOUND`, `INSUFFICIENT_STOCK`, `IDEMPOTENCY_CONFLICT`).

**Pronto quando:** os testes do exercício 1 continuam passando (ajuste o tipo esperado).

### 12. Separar o `StockService`

**Aprende:** responsabilidade única, injeção de dependência pelo construtor.

`StockService` faz tudo: produtos, movimentações, idempotência e SQL. Divida em:
- `ProductService` (produtos),
- `MovementService` (entrada/saída),
- `IdempotencyService` (lock, replay, save),
- e, se quiser, classes `...Repository` só com o SQL.

**Pronto quando:** nenhum comportamento mudou (mesmos endpoints e respostas), e cada classe tem menos de ~120 linhas.

### 13. Bug de idempotência no front

**Onde:** `App.tsx`, função `submitMovement`
**Aprende:** entender *por que* idempotência existe.

O back-end protege contra pedidos repetidos com a mesma `Idempotency-Key`. Mas o front gera **uma chave nova a cada envio** (`key()`), então, se a rede falhar e o usuário clicar de novo, a saída é registrada duas vezes. Corrija: a chave deve nascer junto com o formulário e só ser renovada depois de um envio **bem-sucedido** (ou quando o usuário mudar os dados).

<details><summary>Dica</summary>

Guarde a chave em um `useState` ou `useRef`. Pense: se o usuário trocar a quantidade depois de um erro, deve ser a mesma chave? O que o back-end faria nesse caso?
</details>

### 14. Teste de concorrência (desafio)

**Aprende:** Testcontainers, `@SpringBootTest`, `ExecutorService`, `CountDownLatch`.

Prove o que o README afirma: com saldo 10, dispare **20 saídas de 1 unidade ao mesmo tempo**. Exatamente 10 devem dar certo, 10 devem falhar, e o saldo final deve ser 0. Faça também um teste de que repetir a mesma chave devolve `replayed: true` sem baixar o estoque de novo.

<details><summary>Dica</summary>

Adicione `org.testcontainers:postgresql` e `org.testcontainers:junit-jupiter` (escopo `test`) no `backend/pom.xml`. Use `@ServiceConnection` no container para o Spring configurar o datasource sozinho.
</details>

### 15. Componentizar o front

**Onde:** `frontend/src/`
**Aprende:** componentes React, props, hooks customizados.

`App.tsx` tem quase 500 linhas. Separe em `ProductTable`, `MovementForm`, `MovementHistory`, `ProductForm` e `MetricCards`, e crie um hook `useStock()` que carrega produtos e movimentações.

---

## Perguntas para pensar (sem código)

- Por que `outbound` trava os lotes com `FOR UPDATE` sempre na **mesma ordem**? O que aconteceria se cada transação travasse em uma ordem diferente?
- O `receivedAt` de uma entrada vem do navegador. Quem deveria decidir essa data: o cliente ou o servidor?
- O hash de idempotência usa `"IN|" + in`, ou seja, o `toString()` do record. Isso é estável? O que quebraria se você adicionasse um campo ao record?
- Por que a migração `V1` não pode ser editada, mesmo para corrigir um erro de digitação?
