package tech.arthurhenrique.ledger.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tech.arthurhenrique.ledger.domain.LedgerEntry;

import java.util.UUID;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    /** Saldo derivado: soma assinada de todos os lançamentos da conta. */
    @Query("select coalesce(sum(e.amountCents), 0) from LedgerEntry e where e.account.id = :accountId")
    long balanceOf(@Param("accountId") UUID accountId);

    Page<LedgerEntry> findByAccountIdOrderByCreatedAtDescIdDesc(UUID accountId, Pageable pageable);
}
