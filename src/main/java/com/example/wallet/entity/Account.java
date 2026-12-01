package com.example.wallet.entity;

import com.example.wallet.exception.InsufficientFundsException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** An account holding a balance in paise. All balance changes go through credit()/debit(). */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String owner;

    @Column(nullable = false)
    private long balance;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Account() {
    }

    public Account(String owner) {
        this.owner = owner;
    }

    public void credit(long amount) {
        requirePositive(amount);
        this.balance = Math.addExact(this.balance, amount);
    }

    public void debit(long amount) {
        requirePositive(amount);
        if (this.balance < amount) {
            throw new InsufficientFundsException(id, balance, amount);
        }
        this.balance -= amount;
    }

    private static void requirePositive(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }

    public String getId() { return id; }
    public String getOwner() { return owner; }
    public long getBalance() { return balance; }
    public Instant getCreatedAt() { return createdAt; }
}
