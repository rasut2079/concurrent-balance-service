package io.github.rasut2079.balance.service.impl;

import io.github.rasut2079.balance.domain.Account;
import io.github.rasut2079.balance.exception.AccountNotFoundException;
import io.github.rasut2079.balance.exception.BalanceOverflowException;
import io.github.rasut2079.balance.exception.InsufficientBalanceException;
import io.github.rasut2079.balance.exception.InvalidAmountException;
import io.github.rasut2079.balance.repository.impl.AccountRepository;
import org.springframework.stereotype.Service;

@Service
public class DefaultBalanceService implements BalanceService {

    private final AccountRepository accountRepository;

    public DefaultBalanceService(
            AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    public void credit(
            String accountId,
            long amount,
            String transactionId) {

        validateAccountId(accountId);
        validateAmount(amount);
        validateTransactionId(transactionId);

        Account account = findAccount(accountId);

        account.lock();

        try {
            long newBalance = calculateCreditBalance(
                    account, amount);

            account.updateBalance(newBalance);

        } finally {
            account.unlock();
        }
    }

    @Override
    public void debit(
            String accountId,
            long amount,
            String transactionId) {

        validateAccountId(accountId);
        validateAmount(amount);
        validateTransactionId(transactionId);

        Account account = findAccount(accountId);

        account.lock();

        try {
            long currentBalance = account.getBalance();

            if (currentBalance < amount) {
                throw new InsufficientBalanceException(accountId);
            }

            account.updateBalance(currentBalance - amount);

        } finally {
            account.unlock();
        }
    }

    @Override
    public void transfer(
            String sourceAccountId,
            String destinationAccountId,
            long amount,
            String transactionId) {

        throw new UnsupportedOperationException(
                "Transfer is not implemented yet");
    }

    @Override
    public long getBalance(String accountId) {

        validateAccountId(accountId);

        return findAccount(accountId).getBalance();
    }

    private Account findAccount(String accountId) {

        return accountRepository.findById(accountId)
                .orElseThrow(() ->
                        new AccountNotFoundException(accountId));
    }

    private long calculateCreditBalance(
            Account account, long amount) {

        try {
            return Math.addExact(
                    account.getBalance(), amount);

        } catch (ArithmeticException exception) {

            throw new BalanceOverflowException(
                    account.getId(), exception);
        }
    }

    private void validateAmount(long amount) {

        if (amount <= 0) {
            throw new InvalidAmountException(amount);
        }
    }

    private void validateAccountId(String accountId) {

        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException(
                    "Account ID must not be blank");
        }
    }

    private void validateTransactionId(String transactionId) {

        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException(
                    "Transaction ID must not be blank");
        }
    }
}
