package tech.arthurhenrique.ledger.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arthurhenrique.ledger.domain.Account;
import tech.arthurhenrique.ledger.service.AccountService;
import tech.arthurhenrique.ledger.web.dto.Dtos.AccountResponse;
import tech.arthurhenrique.ledger.web.dto.Dtos.CreateAccountRequest;
import tech.arthurhenrique.ledger.web.dto.Dtos.LedgerEntryResponse;
import tech.arthurhenrique.ledger.web.dto.Dtos.PageResponse;

import java.util.UUID;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "Accounts", description = "Contas e extrato do ledger")
public class AccountController {

    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cria uma conta, opcionalmente com saldo inicial")
    public AccountResponse create(@Valid @RequestBody CreateAccountRequest request) {
        Account account = accounts.create(request.ownerName(), request.currencyOrDefault(),
                request.initialBalanceOrZero());
        return AccountResponse.of(account, accounts.balanceOf(account.getId()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta uma conta e seu saldo derivado dos lançamentos")
    public AccountResponse get(@PathVariable UUID id) {
        return AccountResponse.of(accounts.get(id), accounts.balanceOf(id));
    }

    @GetMapping("/{id}/entries")
    @Operation(summary = "Extrato paginado da conta, do lançamento mais recente ao mais antigo")
    public PageResponse<LedgerEntryResponse> entries(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(accounts.statement(id, page, size).map(LedgerEntryResponse::of));
    }
}
