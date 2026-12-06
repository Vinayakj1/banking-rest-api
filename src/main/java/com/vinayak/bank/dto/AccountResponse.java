package com.vinayak.bank.dto;

import com.vinayak.bank.entity.Account;
import com.vinayak.bank.entity.AccountStatus;
import com.vinayak.bank.entity.AccountType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** API view of an account. Entities never leave the service layer. */
public record AccountResponse(
        Long id,
        String accountNumber,
        String holderName,
        String email,
        AccountType accountType,
        BigDecimal balance,
        AccountStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getAccountNumber(),
                account.getHolderName(),
                account.getEmail(),
                account.getAccountType(),
                account.getBalance(),
                account.getStatus(),
                account.getCreatedAt(),
                account.getUpdatedAt());
    }
}
