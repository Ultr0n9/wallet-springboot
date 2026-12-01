package com.example.wallet.controller;

import com.example.wallet.dto.AccountResponse;
import com.example.wallet.dto.CreateAccountRequest;
import com.example.wallet.dto.DepositRequest;
import com.example.wallet.dto.TransactionResponse;
import com.example.wallet.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(@Valid @RequestBody CreateAccountRequest request) {
        return accountService.create(request.owner());
    }

    @GetMapping("/{id}")
    public AccountResponse get(@PathVariable String id) {
        return accountService.get(id);
    }

    @PostMapping("/{id}/deposits")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse deposit(@PathVariable String id,
                                       @Valid @RequestBody DepositRequest request,
                                       @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return accountService.deposit(id, request.amount(), key);
    }
}
