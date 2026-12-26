package tech.arthurhenrique.ledger.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import tech.arthurhenrique.ledger.domain.Account;
import tech.arthurhenrique.ledger.domain.LedgerEntry;
import tech.arthurhenrique.ledger.domain.Transfer;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** DTOs da API. Valores monetários sempre em centavos ({@code long}). */
public final class Dtos {

    private Dtos() {
    }

    public record CreateAccountRequest(
            @NotBlank @Size(max = 120) String ownerName,
            @Pattern(regexp = "[A-Za-z]{3}", message = "currency must be a 3-letter ISO code")
            String currency,
            @Min(0) Long initialBalanceCents) {

        public String currencyOrDefault() {
            return currency == null || currency.isBlank() ? "BRL" : currency;
        }

        public long initialBalanceOrZero() {
            return initialBalanceCents == null ? 0L : initialBalanceCents;
        }
    }

    public record AccountResponse(UUID id, String ownerName, String currency,
                                  long balanceCents, Instant createdAt) {

        public static AccountResponse of(Account account, long balanceCents) {
            return new AccountResponse(account.getId(), account.getOwnerName(),
                    account.getCurrency(), balanceCents, account.getCreatedAt());
        }
    }

    public record CreateTransferRequest(
            @NotNull UUID sourceAccountId,
            @NotNull UUID destinationAccountId,
            @Positive long amountCents,
            @Size(max = 255) String description) {
    }

    public record TransferResponse(UUID id, UUID sourceAccountId, UUID destinationAccountId,
                                   long amountCents, String description,
                                   long sourceBalanceCents, long destinationBalanceCents,
                                   boolean replayed, Instant createdAt) {

        public static TransferResponse of(Transfer transfer, boolean replayed) {
            return new TransferResponse(
                    transfer.getId(),
                    transfer.getSourceAccount().getId(),
                    transfer.getDestinationAccount().getId(),
                    transfer.getAmountCents(),
                    transfer.getDescription(),
                    transfer.getSourceBalanceAfter(),
                    transfer.getDestinationBalanceAfter(),
                    replayed,
                    transfer.getCreatedAt());
        }
    }

    public record LedgerEntryResponse(UUID id, UUID accountId, UUID transferId, String type,
                                      long amountCents, String description, Instant createdAt) {

        public static LedgerEntryResponse of(LedgerEntry entry) {
            return new LedgerEntryResponse(
                    entry.getId(),
                    entry.getAccount().getId(),
                    entry.getTransfer() == null ? null : entry.getTransfer().getId(),
                    entry.getType().name(),
                    entry.getAmountCents(),
                    entry.getDescription(),
                    entry.getCreatedAt());
        }
    }

    public record PageResponse<T>(List<T> content, int page, int size,
                                  long totalElements, int totalPages) {

        public static <T> PageResponse<T> of(Page<T> page) {
            return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                    page.getTotalElements(), page.getTotalPages());
        }
    }
}
