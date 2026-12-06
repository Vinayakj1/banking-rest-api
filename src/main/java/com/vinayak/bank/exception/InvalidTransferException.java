package com.vinayak.bank.exception;

/** A transfer that is well-formed JSON but breaks a business rule. */
public class InvalidTransferException extends RuntimeException {

    public InvalidTransferException(String message) {
        super(message);
    }
}
