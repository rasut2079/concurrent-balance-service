package io.github.rasut2079.balance.service.impl;

public interface BalanceService {

    void credit(
            String accountId,
            long amount,
            String transactionId
    );

    void debit(
            String accountId,
            long amount,
            String transactionId
    );

    void transfer(
            String sourceAccountId,
            String destinationAccountId,
            long amount,
            String transactionId
    );

    long getBalance(String accountId);
}
