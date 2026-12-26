# Payment Ledger API

> **Status: em construção** — definição técnica e roadmap. O código será publicado incrementalmente; nada aqui é apresentado como sistema já entregue.

API de ledger financeiro para registrar movimentações com consistência transacional, idempotência e trilha de auditoria — o tipo de problema central em sistemas de pagamento e contas digitais.

## Problema

Em sistemas financeiros, uma requisição repetida (retry de rede, clique duplo, timeout) não pode gerar lançamento duplicado, e o saldo precisa ser sempre explicável a partir do histórico de lançamentos. Este projeto modela esse núcleo: contas, lançamentos imutáveis e conciliação de saldo.

## Arquitetura planejada

- **API REST** com Spring Boot: contas, transferências entre contas e consulta de extrato
- **Ledger append-only**: lançamentos nunca são editados ou apagados; correções são novos lançamentos de estorno
- **Idempotência** por chave enviada pelo cliente (`Idempotency-Key`), com resposta armazenada para replays
- **Consistência**: transação única por transferência (débito + crédito), lock otimista na conta e constraints no banco como última linha de defesa
- **Auditoria**: quem, quando e por qual requisição cada lançamento foi criado

## Stack

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot, Spring Data JPA, Spring Security |
| Banco | PostgreSQL, Flyway (migrações) |
| Testes | JUnit 5, Mockito, Testcontainers |
| Infra local | Docker Compose |
| Documentação | OpenAPI / Swagger |

## Decisões técnicas

- Saldo derivado dos lançamentos, com cache de saldo apenas como otimização validada por conciliação
- Valores monetários em centavos (`long`) / `BigDecimal`, nunca ponto flutuante
- Erros de domínio mapeados para respostas HTTP consistentes (Problem Details, RFC 9457)
- Testes de integração contra PostgreSQL real via Testcontainers, não apenas mocks

## Roadmap

- [ ] Modelo de domínio e migrações iniciais
- [ ] Criação de contas e transferência com idempotência
- [ ] Extrato paginado e conciliação de saldo
- [ ] Autenticação JWT e autorização por dono da conta
- [ ] Métricas e logs estruturados (observabilidade)
- [ ] CI com testes de integração

## Autor

Arthur Henrique — Desenvolvedor Java Pleno · [LinkedIn](https://www.linkedin.com/in/arthur-henrique-lopes/) · [arthurhenrique.tech](https://arthurhenrique.tech/)
