package tech.arthurhenrique.ledger.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tech.arthurhenrique.ledger.domain.Transfer;

import java.util.Optional;
import java.util.UUID;

public interface TransferRepository extends JpaRepository<Transfer, UUID> {

    Optional<Transfer> findByIdempotencyKey(String idempotencyKey);
}
