package com.example.wallet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;


public record TransferRequest(@NotBlank String from, @NotBlank String to, @NotNull @Positive Long amount) {
}
