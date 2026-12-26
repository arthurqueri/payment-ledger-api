package tech.arthurhenrique.ledger.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arthurhenrique.ledger.domain.Account;
import tech.arthurhenrique.ledger.domain.EntryType;
import tech.arthurhenrique.ledger.domain.LedgerEntry;
import tech.arthurhenrique.ledger.repository.AccountRepository;
import tech.arthurhenrique.ledger.repository.LedgerEntryRepository;
import tech.arthurhenrique.ledger.service.LedgerExceptions.AccountNotFoundException;
import tech.arthurhenrique.ledger.service.LedgerExceptions.BusinessRuleException;

import java.util.UUID;

@Service
public class AccountService {

    private final AccountRepository accounts;
    private final LedgerEntryRepository entries;

    public AccountService(AccountRepository accounts, LedgerEntryRepository entries) {
        this.accounts = accounts;
        this.entries = entries;
    }

    @Transactional
    public Account create(String ownerName, String currency, long initialBalanceCents) {
        if (initialBalanceCents < 0) {
            throw new BusinessRuleException("initialBalanceCents must not be negative");
        }
        Account account = accounts.save(new Account(ownerName, currency.toUpperCase()));
        if (initialBalanceCents > 0) {
            entries.save(new LedgerEntry(account, null, EntryType.OPENING,
                    initialBalanceCents, "Opening balance"));
        }
        return account;
    }

    @Transactional(readOnly = true)
    public Account get(UUID accountId) {
        return accounts.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    @Transactional(readOnly = true)
    public long balanceOf(UUID accountId) {
        get(accountId);
        return entries.balanceOf(accountId);
    }

    @Transactional(readOnly = true)
    public Page<LedgerEntry> statement(UUID accountId, int page, int size) {
        get(accountId);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return entries.findByAccountIdOrderByCreatedAtDescIdDesc(
                accountId, PageRequest.of(Math.max(page, 0), safeSize));
    }
}
