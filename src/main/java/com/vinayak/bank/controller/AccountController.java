package com.vinayak.bank.controller;

import com.vinayak.bank.dto.AccountResponse;
import com.vinayak.bank.dto.CreateAccountRequest;
import com.vinayak.bank.dto.UpdateStatusRequest;
import com.vinayak.bank.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        AccountResponse response = AccountResponse.from(accountService.createAccount(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public AccountResponse getAccount(@PathVariable Long id) {
        return AccountResponse.from(accountService.getAccount(id));
    }

    @GetMapping
    public Page<AccountResponse> listAccounts(@PageableDefault(size = 20) Pageable pageable) {
        return accountService.listAccounts(pageable).map(AccountResponse::from);
    }

    @PutMapping("/{id}/status")
    public AccountResponse updateStatus(@PathVariable Long id,
                                        @Valid @RequestBody UpdateStatusRequest request) {
        return AccountResponse.from(accountService.updateStatus(id, request.status()));
    }
}
