package com.example.wallet.dto;


public record TransactionResponse(
        String id,
        String type,
        String fromAccountId,
        String toAccountId,
        long amount,
        Long fromBalance,
        Long toBalance) {
}
