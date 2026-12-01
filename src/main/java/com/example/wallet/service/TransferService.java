package com.example.wallet.service;

import com.example.wallet.dto.TransactionResponse;
import com.example.wallet.dto.TransferRequest;
import com.example.wallet.entity.Account;
import com.example.wallet.entity.LedgerEntry;
import com.example.wallet.entity.TransactionType;
import com.example.wallet.exception.AccountNotFoundException;
import com.example.wallet.exception.InvalidTransferException;
import com.example.wallet.repository.AccountRepository;
import com.example.wallet.repository.LedgerEntryRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

@Service
public class TransferService {

    private final AccountRepository accounts;
    private final LedgerEntryRepository ledger;
    private final IdempotentExecutor idempotency;

    public TransferService(AccountRepository accounts, LedgerEntryRepository ledger, IdempotentExecutor idempotency) {
        this.accounts = accounts;
        this.ledger = ledger;
        this.idempotency = idempotency;
    }

    public TransactionResponse transfer(TransferRequest request, String idempotencyKey) {
        String fingerprint = "transfer:%s:%s:%d".formatted(request.from(), request.to(), request.amount());
        return idempotency.execute(idempotencyKey, fingerprint, TransactionResponse.class,
                () -> doTransfer(request));
    }

    /** Runs inside the transaction opened by IdempotentExecutor. */
    private TransactionResponse doTransfer(TransferRequest request) {
        if (request.from().equals(request.to())) {
            throw new InvalidTransferException("Cannot transfer to the same account");
        }
        long amount = request.amount();

        // Lock both rows in a fixed (sorted) order so two opposite transfers can never deadlock.
        Map<String, Account> locked = new HashMap<>();
        for (String id : Stream.of(request.from(), request.to()).sorted().toList()) {
            locked.put(id, accounts.findByIdForUpdate(id)
                    .orElseThrow(() -> new AccountNotFoundException(id)));
        }
        Account from = locked.get(request.from());
        Account to = locked.get(request.to());

        from.debit(amount);   // throws InsufficientFundsException -> whole transaction rolls back
        to.credit(amount);

        LedgerEntry entry = ledger.save(LedgerEntry.transfer(from.getId(), to.getId(), amount));
        return new TransactionResponse(entry.getId(), TransactionType.TRANSFER.name(),
                from.getId(), to.getId(), amount, from.getBalance(), to.getBalance());
    }
}
