# Payment Ledger API

> **Status: MVP funcional** — contas, transferências idempotentes e extrato implementados e cobertos por testes de integração. Autenticação e observabilidade ainda estão no roadmap.

API de ledger financeiro para registrar movimentações com consistência transacional, idempotência e trilha de auditoria — o tipo de problema central em sistemas de pagamento e contas digitais.

## Problema

Em sistemas financeiros, uma requisição repetida (retry de rede, clique duplo, timeout) não pode gerar lançamento duplicado, e o saldo precisa ser sempre explicável a partir do histórico de lançamentos. Este projeto modela esse núcleo: contas, lançamentos imutáveis e saldo derivado.

## Como rodar

Pré-requisitos: JDK 21, Maven 3.9+ e Docker (para o PostgreSQL).

```bash
docker compose up -d          # PostgreSQL em localhost:5432
mvn spring-boot:run           # API em http://localhost:8080
```

Documentação interativa (OpenAPI/Swagger): http://localhost:8080/swagger-ui.html

Testes (não precisam de Docker; usam H2 em modo de compatibilidade com PostgreSQL):

```bash
mvn test
```

## Endpoints

| Método | Rota | Descrição |
|---|---|---|
| `POST` | `/api/accounts` | Cria conta, opcionalmente com saldo inicial |
| `GET` | `/api/accounts/{id}` | Consulta conta e saldo derivado |
| `GET` | `/api/accounts/{id}/entries?page=0&size=20` | Extrato paginado |
| `POST` | `/api/transfers` | Transferência idempotente (exige header `Idempotency-Key`) |
| `GET` | `/api/transfers/{id}` | Consulta uma transferência |

Valores monetários são sempre em **centavos** (`amountCents`, `balanceCents`).

### Exemplo

```bash
# Cria duas contas (a primeira com R$ 100,00 de saldo inicial)
curl -s -X POST localhost:8080/api/accounts -H 'Content-Type: application/json' \
  -d '{"ownerName":"Arthur","initialBalanceCents":10000}'
curl -s -X POST localhost:8080/api/accounts -H 'Content-Type: application/json' \
  -d '{"ownerName":"Maria"}'

# Transfere R$ 25,00 — repetir com a mesma chave devolve o mesmo resultado
curl -s -X POST localhost:8080/api/transfers \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 7f3a-exemplo-1' \
  -d '{"sourceAccountId":"<id-origem>","destinationAccountId":"<id-destino>","amountCents":2500,"description":"Pagamento"}'
```

## Arquitetura

- **API REST** com Spring Boot: contas, transferências entre contas e extrato
- **Ledger append-only**: lançamentos nunca são editados ou apagados; correções são novos lançamentos
- **Saldo derivado**: não há coluna de saldo; ele é a soma assinada dos lançamentos
- **Idempotência** por chave enviada pelo cliente (`Idempotency-Key`), com hash do payload e resultado armazenados para replays
- **Consistência**: débito + crédito em transação única; as duas contas são travadas (`SELECT ... FOR UPDATE`) em ordem de id para evitar deadlock e gasto duplo do mesmo saldo; constraints no banco são a última linha de defesa
- **Erros** em Problem Details (RFC 9457): `404` conta inexistente, `409` conflito de idempotência, `422` saldo insuficiente/regra de negócio, `400` validação

## Stack

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 3, Spring Data JPA, Bean Validation |
| Banco | PostgreSQL 16 (Docker Compose), Flyway (migrações) |
| Testes | JUnit 5, MockMvc, H2 (modo PostgreSQL) |
| CI | GitHub Actions (`mvn verify`) |
| Documentação | OpenAPI / Swagger (springdoc) |

## Decisões técnicas

- Valores monetários em centavos (`long`), nunca ponto flutuante
- Replay idempotente devolve `200` com `replayed: true` e os saldos originais; mesma chave com payload diferente devolve `409`
- Saldo insuficiente é `422`, não `400`: a requisição é válida, o estado é que impede a operação
- Migrações versionadas com Flyway e `ddl-auto: validate` — o Hibernate nunca altera o schema sozinho

## Roadmap

- [x] Modelo de domínio e migrações iniciais
- [x] Criação de contas e transferência com idempotência
- [x] Extrato paginado e saldo derivado dos lançamentos
- [x] CI com testes de integração
- [ ] Autenticação JWT e autorização por dono da conta
- [ ] Testes contra PostgreSQL real via Testcontainers
- [ ] Métricas e logs estruturados (observabilidade)
- [ ] Estorno de transferência como lançamento compensatório

## Autor

Arthur Henrique — Desenvolvedor Java Pleno · [LinkedIn](https://www.linkedin.com/in/arthur-henrique-lopes/) · [arthurhenrique.tech](https://arthurhenrique.tech/)
