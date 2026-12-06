package com.vinayak.bank.exception;

/**
 * The client reused an Idempotency-Key with a *different* transfer payload.
 * Reusing a key with the same payload is a safe retry and returns the
 * original result; reusing it with a different payload is a client bug.
 */
public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException(String idempotencyKey) {
        super("Idempotency-Key '" + idempotencyKey + "' was already used with a different transfer");
    }
}
