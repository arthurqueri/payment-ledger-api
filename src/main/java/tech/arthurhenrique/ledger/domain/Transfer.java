package tech.arthurhenrique.ledger.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Transferência entre contas. Guarda a chave de idempotência, o hash do
 * payload e os saldos resultantes, para que um replay com a mesma chave
 * devolva exatamente o resultado original sem duplicar lançamentos.
 */
@Entity
@Table(name = "transfers")
public class Transfer {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_account_id", nullable = false)
    private Account sourceAccount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destination_account_id", nullable = false)
    private Account destinationAccount;

    @Column(name = "amount_cents", nullable = false)
    private long amountCents;

    @Column(length = 255)
    private String description;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Column(name = "source_balance_after", nullable = false)
    private long sourceBalanceAfter;

    @Column(name = "destination_balance_after", nullable = false)
    private long destinationBalanceAfter;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Transfer() {
    }

    public Transfer(Account sourceAccount, Account destinationAccount, long amountCents,
                    String description, String idempotencyKey, String requestHash,
                    long sourceBalanceAfter, long destinationBalanceAfter) {
        this.id = UUID.randomUUID();
        this.sourceAccount = sourceAccount;
        this.destinationAccount = destinationAccount;
        this.amountCents = amountCents;
        this.description = description;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.sourceBalanceAfter = sourceBalanceAfter;
        this.destinationBalanceAfter = destinationBalanceAfter;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Account getSourceAccount() {
        return sourceAccount;
    }

    public Account getDestinationAccount() {
        return destinationAccount;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public String getDescription() {
        return description;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public long getSourceBalanceAfter() {
        return sourceBalanceAfter;
    }

    public long getDestinationBalanceAfter() {
        return destinationBalanceAfter;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
