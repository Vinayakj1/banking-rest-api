package com.vinayak.bank.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransferResponse(
        String referenceId,
        Long fromAccountId,
        Long toAccountId,
        BigDecimal amount,
        BigDecimal fromAccountBalanceAfter,
        BigDecimal toAccountBalanceAfter,
        String status,
        LocalDateTime createdAt
) {
}
