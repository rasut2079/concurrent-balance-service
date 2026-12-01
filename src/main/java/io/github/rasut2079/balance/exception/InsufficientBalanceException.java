package io.github.rasut2079.balance.exception;

public class InsufficientBalanceException
        extends RuntimeException {

    public InsufficientBalanceException(String accountId) {
        super("Insufficient balance for account: " + accountId);
    }
}
