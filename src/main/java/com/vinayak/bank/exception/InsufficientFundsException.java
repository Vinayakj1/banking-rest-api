package com.vinayak.bank.exception;

import java.math.BigDecimal;

public class InsufficientFundsException extends RuntimeException {

    public InsufficientFundsException(Long accountId, BigDecimal balance, BigDecimal amount) {
        super("Insufficient funds on account id=" + accountId
                + ": balance=" + balance + ", requested=" + amount);
    }
}
