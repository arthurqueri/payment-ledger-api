package tech.arthurhenrique.ledger.service;

import java.util.UUID;

/** Exceções de domínio, traduzidas para Problem Details na camada web. */
public final class LedgerExceptions {

    private LedgerExceptions() {
    }

    public static class AccountNotFoundException extends RuntimeException {
        public AccountNotFoundException(UUID accountId) {
            super("Account not found: " + accountId);
        }
    }

    public static class TransferNotFoundException extends RuntimeException {
        public TransferNotFoundException(UUID transferId) {
            super("Transfer not found: " + transferId);
        }
    }

    public static class InsufficientFundsException extends RuntimeException {
        public InsufficientFundsException(UUID accountId, long balanceCents, long amountCents) {
            super("Insufficient funds on account " + accountId
                    + ": balance=" + balanceCents + " cents, requested=" + amountCents + " cents");
        }
    }

    public static class IdempotencyConflictException extends RuntimeException {
        public IdempotencyConflictException(String idempotencyKey) {
            super("Idempotency-Key '" + idempotencyKey
                    + "' was already used with a different payload");
        }
    }

    public static class BusinessRuleException extends RuntimeException {
        public BusinessRuleException(String message) {
            super(message);
        }
    }
}
