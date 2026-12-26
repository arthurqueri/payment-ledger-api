package tech.arthurhenrique.ledger.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arthurhenrique.ledger.domain.Account;
import tech.arthurhenrique.ledger.domain.EntryType;
import tech.arthurhenrique.ledger.domain.LedgerEntry;
import tech.arthurhenrique.ledger.domain.Transfer;
import tech.arthurhenrique.ledger.repository.AccountRepository;
import tech.arthurhenrique.ledger.repository.LedgerEntryRepository;
import tech.arthurhenrique.ledger.repository.TransferRepository;
import tech.arthurhenrique.ledger.service.LedgerExceptions.AccountNotFoundException;
import tech.arthurhenrique.ledger.service.LedgerExceptions.BusinessRuleException;
import tech.arthurhenrique.ledger.service.LedgerExceptions.IdempotencyConflictException;
import tech.arthurhenrique.ledger.service.LedgerExceptions.InsufficientFundsException;
import tech.arthurhenrique.ledger.service.LedgerExceptions.TransferNotFoundException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class TransferService {

    private final AccountRepository accounts;
    private final LedgerEntryRepository entries;
    private final TransferRepository transfers;

    public TransferService(AccountRepository accounts, LedgerEntryRepository entries,
                           TransferRepository transfers) {
        this.accounts = accounts;
        this.entries = entries;
        this.transfers = transfers;
    }

    /** Resultado de uma transferência; {@code replayed} indica replay idempotente. */
    public record TransferResult(Transfer transfer, boolean replayed) {
    }

    /**
     * Executa a transferência em transação única (débito + crédito).
     *
     * <p>Idempotência: se a chave já existir com o mesmo payload, devolve o
     * resultado original sem gravar novos lançamentos; se existir com payload
     * diferente, é conflito. A constraint única em {@code idempotency_key} é a
     * última linha de defesa contra replays concorrentes.
     */
    @Transactional
    public TransferResult transfer(UUID sourceAccountId, UUID destinationAccountId,
                                   long amountCents, String description,
                                   String idempotencyKey) {
        if (amountCents <= 0) {
            throw new BusinessRuleException("amountCents must be positive");
        }
        if (sourceAccountId.equals(destinationAccountId)) {
            throw new BusinessRuleException("source and destination accounts must differ");
        }

        String requestHash = hash(sourceAccountId, destinationAccountId, amountCents, description);

        var existing = transfers.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            Transfer transfer = existing.get();
            if (!transfer.getRequestHash().equals(requestHash)) {
                throw new IdempotencyConflictException(idempotencyKey);
            }
            return new TransferResult(transfer, true);
        }

        // Trava as duas contas em ordem de id: evita deadlock entre
        // transferências cruzadas e serializa o gasto do mesmo saldo.
        Account first = lock(firstId(sourceAccountId, destinationAccountId));
        Account second = lock(secondId(sourceAccountId, destinationAccountId));
        Account source = first.getId().equals(sourceAccountId) ? first : second;
        Account destination = first.getId().equals(destinationAccountId) ? first : second;

        if (!source.getCurrency().equals(destination.getCurrency())) {
            throw new BusinessRuleException("accounts have different currencies: "
                    + source.getCurrency() + " vs " + destination.getCurrency());
        }

        long sourceBalance = entries.balanceOf(sourceAccountId);
        if (sourceBalance < amountCents) {
            throw new InsufficientFundsException(sourceAccountId, sourceBalance, amountCents);
        }
        long destinationBalance = entries.balanceOf(destinationAccountId);

        Transfer transfer = transfers.save(new Transfer(
                source, destination, amountCents, description, idempotencyKey, requestHash,
                sourceBalance - amountCents, destinationBalance + amountCents));
        entries.save(new LedgerEntry(source, transfer, EntryType.DEBIT,
                -amountCents, description));
        entries.save(new LedgerEntry(destination, transfer, EntryType.CREDIT,
                amountCents, description));

        return new TransferResult(transfer, false);
    }

    @Transactional(readOnly = true)
    public Transfer get(UUID transferId) {
        return transfers.findById(transferId)
                .orElseThrow(() -> new TransferNotFoundException(transferId));
    }

    private Account lock(UUID accountId) {
        return accounts.findByIdForUpdate(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    private static UUID firstId(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? a : b;
    }

    private static UUID secondId(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? b : a;
    }

    private static String hash(UUID source, UUID destination, long amountCents, String description) {
        String canonical = source + "|" + destination + "|" + amountCents + "|"
                + (description == null ? "" : description);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
