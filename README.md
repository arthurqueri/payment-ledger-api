# Payment Ledger API

**PT** — Ledger financeiro com contas, transferências idempotentes e extrato. MVP funcional, coberto por testes de integração.
**EN** — Financial ledger with accounts, idempotent transfers and statements. Working MVP, covered by integration tests.

Java 21 · Spring Boot 3 · PostgreSQL · Flyway · JUnit/MockMvc · Docker Compose · OpenAPI

## Como rodar · How to run

```bash
docker compose up -d     # PostgreSQL :5432
mvn spring-boot:run      # API :8080 — Swagger: /swagger-ui.html
mvn test                 # testes / tests (H2, sem Docker)
```

## Endpoints

| Método | Rota | PT | EN |
|---|---|---|---|
| `POST` | `/api/accounts` | Cria conta (saldo inicial opcional) | Create account (optional opening balance) |
| `GET` | `/api/accounts/{id}` | Conta + saldo derivado | Account + derived balance |
| `GET` | `/api/accounts/{id}/entries` | Extrato paginado | Paginated statement |
| `POST` | `/api/transfers` | Transferência idempotente (`Idempotency-Key`) | Idempotent transfer (`Idempotency-Key`) |
| `GET` | `/api/transfers/{id}` | Consulta transferência | Get transfer |

Valores em centavos / Amounts in cents: `amountCents`, `balanceCents`.

```bash
curl -s -X POST localhost:8080/api/transfers \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: exemplo-1' \
  -d '{"sourceAccountId":"<id>","destinationAccountId":"<id>","amountCents":2500}'
# Repetir com a mesma chave devolve o mesmo resultado, sem duplicar.
# Replaying the same key returns the original result, with no duplicate entries.
```

## Arquitetura · Architecture

- **Append-only:** lançamentos imutáveis; saldo é a soma assinada dos lançamentos / Immutable entries; balance is their signed sum
- **Idempotência / Idempotency:** hash do payload + resultado armazenados; replay → `200 replayed: true`; payload diferente → `409` / Stored payload hash + result; replay → `200`, different payload → `409`
- **Consistência / Consistency:** débito + crédito em transação única, lock nas contas em ordem de id (anti-deadlock e anti-gasto-duplo) / Debit + credit in one transaction, accounts locked in id order
- **Erros / Errors:** Problem Details (RFC 9457) — `404` inexistente, `409` idempotência, `422` saldo insuficiente, `400` validação
- Dinheiro em centavos (`long`), nunca ponto flutuante / Money in cents (`long`), never floating point

## Roadmap

- [x] Contas, transferência idempotente, extrato / Accounts, idempotent transfers, statements
- [ ] Autenticação JWT / JWT authentication
- [ ] Testcontainers (PostgreSQL real) e CI / Testcontainers and CI
- [ ] Observabilidade e estorno / Observability and reversals

Arthur Henrique — [LinkedIn](https://www.linkedin.com/in/arthur-henrique-lopes/) · [arthurhenrique.tech](https://arthurhenrique.tech/)
