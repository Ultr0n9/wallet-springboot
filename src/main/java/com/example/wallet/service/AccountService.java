package com.example.wallet.service;

import com.example.wallet.dto.AccountResponse;
import com.example.wallet.dto.TransactionResponse;
import com.example.wallet.entity.Account;
import com.example.wallet.entity.LedgerEntry;
import com.example.wallet.entity.TransactionType;
import com.example.wallet.exception.AccountNotFoundException;
import com.example.wallet.repository.AccountRepository;
import com.example.wallet.repository.LedgerEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository accounts;
    private final LedgerEntryRepository ledger;
    private final IdempotentExecutor idempotency;

    public AccountService(AccountRepository accounts, LedgerEntryRepository ledger, IdempotentExecutor idempotency) {
        this.accounts = accounts;
        this.ledger = ledger;
        this.idempotency = idempotency;
    }

    @Transactional
    public AccountResponse create(String owner) {
        return AccountResponse.from(accounts.save(new Account(owner.trim())));
    }

    @Transactional(readOnly = true)
    public AccountResponse get(String id) {
        return accounts.findById(id).map(AccountResponse::from)
                .orElseThrow(() -> new AccountNotFoundException(id));
    }

    public TransactionResponse deposit(String accountId, long amount, String idempotencyKey) {
        String fingerprint = "deposit:%s:%d".formatted(accountId, amount);
        return idempotency.execute(idempotencyKey, fingerprint, TransactionResponse.class, () -> {
            Account account = accounts.findByIdForUpdate(accountId)
                    .orElseThrow(() -> new AccountNotFoundException(accountId));
            account.credit(amount);
            LedgerEntry entry = ledger.save(LedgerEntry.deposit(accountId, amount));
            return new TransactionResponse(entry.getId(), TransactionType.DEPOSIT.name(),
                    null, accountId, amount, null, account.getBalance());
        });
    }
}
