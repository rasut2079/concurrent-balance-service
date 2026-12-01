package io.github.rasut2079.balance.exception;

public class IdempotencyConflictException
        extends RuntimeException {

    public IdempotencyConflictException(String transactionId) {
        super("Transaction ID already used with a different request: "
                + transactionId);
    }
}