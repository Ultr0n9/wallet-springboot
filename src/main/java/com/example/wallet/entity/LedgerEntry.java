package com.example.wallet.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;


@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Column(name = "from_account_id")
    private String fromAccountId;

    @Column(name = "to_account_id", nullable = false)
    private String toAccountId;

    @Column(nullable = false)
    private long amount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected LedgerEntry() {
    }

    private LedgerEntry(TransactionType type, String fromAccountId, String toAccountId, long amount) {
        this.type = type;
        this.fromAccountId = fromAccountId;
        this.toAccountId = toAccountId;
        this.amount = amount;
    }

    public static LedgerEntry deposit(String toAccountId, long amount) {
        return new LedgerEntry(TransactionType.DEPOSIT, null, toAccountId, amount);
    }

    public static LedgerEntry transfer(String fromAccountId, String toAccountId, long amount) {
        return new LedgerEntry(TransactionType.TRANSFER, fromAccountId, toAccountId, amount);
    }

    public String getId() { return id; }
    public TransactionType getType() { return type; }
    public String getFromAccountId() { return fromAccountId; }
    public String getToAccountId() { return toAccountId; }
    public long getAmount() { return amount; }
    public Instant getCreatedAt() { return createdAt; }
}
