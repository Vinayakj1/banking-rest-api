package com.vinayak.bank.controller;

import com.vinayak.bank.dto.TransactionResponse;
import com.vinayak.bank.dto.TransferRequest;
import com.vinayak.bank.dto.TransferResponse;
import com.vinayak.bank.service.AccountService;
import com.vinayak.bank.service.TransferService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransactionController {

    private final TransferService transferService;
    private final AccountService accountService;

    public TransactionController(TransferService transferService, AccountService accountService) {
        this.transferService = transferService;
        this.accountService = accountService;
    }

    /**
     * Moves money between two accounts. Send an {@code Idempotency-Key}
     * header to make retries safe: the same key + same payload returns the
     * original result instead of transferring twice.
     */
    @PostMapping("/api/transactions/transfer")
    public TransferResponse transfer(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        return transferService.transfer(request, idempotencyKey);
    }

    /** Paged account statement, newest entries first. */
    @GetMapping("/api/accounts/{accountId}/transactions")
    public Page<TransactionResponse> getStatement(@PathVariable Long accountId,
                                                  @PageableDefault(size = 20) Pageable pageable) {
        return accountService.getStatement(accountId, pageable).map(TransactionResponse::from);
    }
}
