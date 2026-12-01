package com.example.wallet.dto;

import com.example.wallet.entity.Account;

public record AccountResponse(String id, String owner, long balance) {
    public static AccountResponse from(Account a) {
        return new AccountResponse(a.getId(), a.getOwner(), a.getBalance());
    }
}
