package com.example.wallet.exception;

public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(String accountId, long balance, long requested) {
        super("Account " + accountId + " has " + balance + " paise, cannot debit " + requested);
    }
}
