package com.vinayak.bank.entity;

/**
 * Lifecycle of an account.
 *
 * Allowed transitions:
 *   ACTIVE  -> FROZEN, CLOSED
 *   FROZEN  -> ACTIVE, CLOSED
 *   CLOSED  -> (terminal, no outgoing transitions)
 *
 * A transition to the current status is also rejected: a no-op "change"
 * usually means a client bug, and failing loudly is safer in banking code.
 */
public enum AccountStatus {
    ACTIVE,
    FROZEN,
    CLOSED;

    public boolean canTransitionTo(AccountStatus target) {
        if (target == null || target == this) {
            return false;
        }
        return switch (this) {
            case ACTIVE -> target == FROZEN || target == CLOSED;
            case FROZEN -> target == ACTIVE || target == CLOSED;
            case CLOSED -> false;
        };
    }
}
