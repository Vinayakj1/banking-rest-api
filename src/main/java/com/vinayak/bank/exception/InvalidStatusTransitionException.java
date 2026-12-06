package com.vinayak.bank.exception;

import com.vinayak.bank.entity.AccountStatus;

public class InvalidStatusTransitionException extends RuntimeException {

    public InvalidStatusTransitionException(AccountStatus from, AccountStatus to) {
        super("Invalid account status transition: " + from + " -> " + to);
    }

    public InvalidStatusTransitionException(String message) {
        super(message);
    }
}
