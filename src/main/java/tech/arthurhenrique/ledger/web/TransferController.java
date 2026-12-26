package tech.arthurhenrique.ledger.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tech.arthurhenrique.ledger.service.TransferService;
import tech.arthurhenrique.ledger.service.TransferService.TransferResult;
import tech.arthurhenrique.ledger.web.dto.Dtos.CreateTransferRequest;
import tech.arthurhenrique.ledger.web.dto.Dtos.TransferResponse;

import java.util.UUID;

@RestController
@RequestMapping("/api/transfers")
@Tag(name = "Transfers", description = "Transferências idempotentes entre contas")
public class TransferController {

    private final TransferService transfers;

    public TransferController(TransferService transfers) {
        this.transfers = transfers;
    }

    @PostMapping
    @Operation(summary = "Transfere entre contas; exige Idempotency-Key. "
            + "Replay com a mesma chave e payload devolve o resultado original (200, replayed=true); "
            + "mesma chave com payload diferente retorna 409.")
    public ResponseEntity<TransferResponse> create(
            @Parameter(description = "Chave única da operação, gerada pelo cliente")
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateTransferRequest request) {
        TransferResult result = transfers.transfer(
                request.sourceAccountId(), request.destinationAccountId(),
                request.amountCents(), request.description(), idempotencyKey.trim());
        HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status)
                .body(TransferResponse.of(result.transfer(), result.replayed()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta uma transferência pelo id")
    public TransferResponse get(@PathVariable UUID id) {
        return TransferResponse.of(transfers.get(id), false);
    }
}
