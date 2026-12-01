package io.github.rasut2079.balance.exception;

public class InvalidAmountException
        extends RuntimeException {

    public InvalidAmountException(long amount) {
        super("Amount must be positive: " + amount);
    }
}