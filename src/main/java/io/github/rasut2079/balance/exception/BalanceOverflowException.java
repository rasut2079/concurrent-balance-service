package io.github.rasut2079.balance.exception;

public class BalanceOverflowException
        extends RuntimeException {

    public BalanceOverflowException(
            String accountId, Throwable cause) {

        super("Balance overflow for account: " + accountId, cause);
    }
}
