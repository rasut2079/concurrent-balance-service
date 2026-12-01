package io.github.rasut2079.balance.exception;

public class AccountNotFoundException
        extends RuntimeException {

    public AccountNotFoundException(String accountId) {
        super("Account not found: " + accountId);
    }
}
