package com.vinayak.bank.dto;

import com.vinayak.bank.entity.EntryType;
import com.vinayak.bank.entity.TransactionEntry;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One ledger entry, as shown on an account statement. */
public record TransactionResponse(
        Long id,
        Long accountId,
        EntryType entryType,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String referenceId,
        String description,
        LocalDateTime createdAt
) {

    public static TransactionResponse from(TransactionEntry entry) {
        return new TransactionResponse(
                entry.getId(),
                entry.getAccount().getId(),
                entry.getEntryType(),
                entry.getAmount(),
                entry.getBalanceAfter(),
                entry.getReferenceId(),
                entry.getDescription(),
                entry.getCreatedAt());
    }
}
